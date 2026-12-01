package com.motolink.diplay

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ServiceInfo
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import android.util.Log
import android.view.SurfaceControlViewHost

/**
 * Owns MotoLink's connection to DiPlay's public map-embedding service.
 *
 * SurfaceView creation and SurfacePackage attachment intentionally belong to a later milestone.
 * The ATTACH/RESIZE/DETACH methods are protocol plumbing only and are not invoked in this phase.
 */
class DiPlayConnectionClient(
  private val context: Context,
  private val onState: (DiPlayConnectionState) -> Unit,
) {
  var onPackage: ((SurfaceControlViewHost.SurfacePackage) -> Unit)? = null
  private var attachmentGeneration = 0
  private val mainHandler = Handler(Looper.getMainLooper())
  private var service: Messenger? = null
  private var bound = false
  private var requested = false
  private var retryAttempt = 0
  private var currentState = DiPlayConnectionState("idle", "Not started", false)

  private val reconnect = Runnable {
    if (requested && !bound) discoverAndBind()
  }

  private fun replies(generation: Int) = Messenger(Handler(Looper.getMainLooper()) { message ->
    if (generation != attachmentGeneration) {
      if (message.what == DiPlayMapProtocol.MSG_ATTACHED) {
        @Suppress("DEPRECATION")
        message.data.getParcelable<SurfaceControlViewHost.SurfacePackage>(DiPlayMapProtocol.KEY_SURFACE_PACKAGE)?.release()
      }
      return@Handler true
    }
    when (message.what) {
      DiPlayMapProtocol.MSG_ATTACHED -> {
        @Suppress("DEPRECATION")
        val pkg = message.data.getParcelable<SurfaceControlViewHost.SurfacePackage>(DiPlayMapProtocol.KEY_SURFACE_PACKAGE)
        if (pkg == null) publish("error", "Missing surface package", false)
        else {
          Log.d(LOG_TAG, "SurfacePackage received")
          val receiver = onPackage
          if (receiver == null) pkg.release() else receiver(pkg)
          publish("surfacePackageReady", "Map surface attached.", message.data.getBoolean(DiPlayMapProtocol.KEY_STREAM_ACTIVE))
        }
      }
      DiPlayMapProtocol.MSG_STREAM_STATE -> publish(
        "bound",
        "DiPlay stream state updated.",
        message.data.getBoolean(DiPlayMapProtocol.KEY_STREAM_ACTIVE),
      )
      DiPlayMapProtocol.MSG_ERROR -> publish(
        "error",
        message.data.getString(DiPlayMapProtocol.KEY_ERROR) ?: "unknown_error",
        false,
      )
      else -> Log.w(LOG_TAG, "Ignoring unknown DiPlay reply what=${message.what}")
    }
    true
  })

  private val connection = object : ServiceConnection {
    override fun onServiceConnected(name: ComponentName, binder: IBinder) {
      service = Messenger(binder)
      retryAttempt = 0
      publish("bound", "Connected to DiPlay service ${name.packageName}.", false)
    }

    override fun onServiceDisconnected(name: ComponentName) {
      service = null
      attachmentGeneration++
      publish("disconnected", "DiPlay service disconnected; waiting for Android to reconnect.", false)
    }

    override fun onBindingDied(name: ComponentName) {
      service = null
      safeUnbind()
      publish("disconnected", "DiPlay binding died; reconnecting.", false)
      scheduleReconnect()
    }

    override fun onNullBinding(name: ComponentName) {
      service = null
      safeUnbind()
      publish("bindFailed", "DiPlay returned a null service binding.", false)
    }
  }

  fun start() {
    mainHandler.post {
      requested = true
      retryAttempt = 0
      mainHandler.removeCallbacks(reconnect)
      if (bound) {
        publish("bound", "DiPlay service is already bound.", currentState.streamActive)
      } else {
        discoverAndBind()
      }
    }
  }

  fun stop() {
    mainHandler.post {
      requested = false
      mainHandler.removeCallbacks(reconnect)
      releaseBinding("Stopped by MotoLink.")
    }
  }

  /** Releases the foreground binding but remembers the requested state for [resume]. */
  fun pause() {
    mainHandler.post {
      if (requested) releaseBinding("MotoLink is not foregrounded.")
    }
  }

  /** Restores a foreground binding after [pause] without creating a map surface. */
  fun resume() {
    mainHandler.post {
      if (requested && !bound) discoverAndBind()
    }
  }

  fun state(): DiPlayConnectionState = currentState

  /** Reserved for the native view milestone; never call without a real SurfaceView host token. */
  fun sendAttach(hostToken: IBinder, displayId: Int, width: Int, height: Int): Boolean = send(
    DiPlayMapProtocol.MSG_ATTACH,
    Bundle().apply {
      putBinder(DiPlayMapProtocol.KEY_HOST_TOKEN, hostToken)
      putInt(DiPlayMapProtocol.KEY_DISPLAY_ID, displayId)
      putInt(DiPlayMapProtocol.KEY_WIDTH, width)
      putInt(DiPlayMapProtocol.KEY_HEIGHT, height)
    },
  )

  /** Reserved for the native view milestone. */
  fun sendResize(width: Int, height: Int): Boolean = send(
    DiPlayMapProtocol.MSG_RESIZE,
    Bundle().apply {
      putInt(DiPlayMapProtocol.KEY_WIDTH, width)
      putInt(DiPlayMapProtocol.KEY_HEIGHT, height)
    },
  )

  /** Reserved for the native view milestone. */
  fun sendDetach(): Boolean {
    val sent = send(DiPlayMapProtocol.MSG_DETACH, Bundle())
    attachmentGeneration++
    return sent
  }

  private fun discoverAndBind() {
    val intent = Intent(DiPlayMapProtocol.ACTION_EMBED_MAP)
    val serviceInfo = findTrustedService(intent)
    if (serviceInfo == null) {
      publish("unavailable", "DiPlay (${DiPlayMapProtocol.TRUSTED_PACKAGE}) is not installed or does not export the map service.", false)
      return
    }

    intent.setClassName(serviceInfo.packageName, serviceInfo.name)
    publish("binding", "Binding to DiPlay service.", false)
    bound = try {
      context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
    } catch (_: SecurityException) {
      false
    }
    if (!bound) {
      publish("bindFailed", "Android refused the DiPlay service binding.", false)
      scheduleReconnect()
    }
  }

  private fun findTrustedService(intent: Intent): ServiceInfo? = context.packageManager
    .queryIntentServices(intent, 0)
    .firstOrNull { it.serviceInfo.packageName == DiPlayMapProtocol.TRUSTED_PACKAGE }
    ?.serviceInfo

  private fun send(what: Int, data: Bundle): Boolean {
    val target = service ?: return false
    return try {
      target.send(Message.obtain(null, what).apply {
        this.data = data
        replyTo = replies(attachmentGeneration)
      })
      true
    } catch (_: RemoteException) {
      service = null
      safeUnbind()
      publish("disconnected", "DiPlay Messenger is unavailable; reconnecting.", false)
      scheduleReconnect()
      false
    }
  }

  private fun safeUnbind() {
    if (!bound) return
    try {
      context.unbindService(connection)
    } catch (_: IllegalArgumentException) {
      // Android already released the connection after a service/process failure.
    }
    bound = false
  }

  private fun releaseBinding(detail: String) {
    // There is no attached surface in Milestone 1, so DETACH is deliberately not sent here.
    safeUnbind()
    service = null
    attachmentGeneration++
    publish("idle", detail, false)
  }

  private fun scheduleReconnect() {
    if (!requested || bound || retryAttempt >= MAX_RECONNECT_ATTEMPTS) return
    val delayMs = RECONNECT_DELAYS_MS[retryAttempt.coerceAtMost(RECONNECT_DELAYS_MS.lastIndex)]
    retryAttempt += 1
    mainHandler.removeCallbacks(reconnect)
    mainHandler.postDelayed(reconnect, delayMs)
    publish("reconnecting", "Retry $retryAttempt of $MAX_RECONNECT_ATTEMPTS in ${delayMs}ms.", false)
  }

  private fun publish(status: String, detail: String, streamActive: Boolean) {
    currentState = DiPlayConnectionState(status, detail, streamActive)
    Log.d(LOG_TAG, "status=$status detail=$detail streamActive=$streamActive")
    onState(currentState)
  }

  companion object {
    private const val LOG_TAG = "MotoLinkDiPlay"
    private const val MAX_RECONNECT_ATTEMPTS = 5
    private val RECONNECT_DELAYS_MS = longArrayOf(1_000L, 2_000L, 4_000L, 8_000L, 15_000L)
  }
}

data class DiPlayConnectionState(
  val status: String,
  val detail: String,
  val streamActive: Boolean,
)
