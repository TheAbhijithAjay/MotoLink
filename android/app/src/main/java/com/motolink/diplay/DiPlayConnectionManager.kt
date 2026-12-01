package com.motolink.diplay

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.SurfaceControlViewHost

/** One connection per application process. All ownership changes run on the main thread. */
class DiPlayConnectionManager private constructor(context: Context) {
  private val handler = Handler(Looper.getMainLooper())
  private val owners = mutableSetOf<Any>()
  private val observers = mutableSetOf<(DiPlayConnectionState) -> Unit>()
  private val client = DiPlayConnectionClient(context.applicationContext) { state ->
    observers.toList().forEach { it(state) }
  }
  private val delayedStop = Runnable { if (owners.isEmpty()) client.stop() }
  private var mapOwner: Any? = null

  fun acquire(owner: Any) = runMain {
    handler.removeCallbacks(delayedStop)
    if (owners.add(owner) && owners.size == 1) client.start()
  }

  fun release(owner: Any) = runMain {
    detach(owner)
    owners.remove(owner)
    // Activity transitions can pause one host before the next host starts.
    if (owners.isEmpty()) handler.postDelayed(delayedStop, 1000)
  }

  fun observe(observer: (DiPlayConnectionState) -> Unit) = runMain {
    observers.add(observer)
    observer(client.state())
  }

  fun unobserve(observer: (DiPlayConnectionState) -> Unit) = runMain { observers.remove(observer) }
  fun state() = client.state()

  fun attach(owner: Any, token: android.os.IBinder, display: Int, width: Int, height: Int,
             callback: (SurfaceControlViewHost.SurfacePackage) -> Unit): Boolean {
    check(Looper.myLooper() == Looper.getMainLooper())
    if (mapOwner != null || client.state().status != "bound") return false
    mapOwner = owner
    client.onPackage = callback
    android.util.Log.d("MotoLinkDiPlay", "ATTACH ${width}x$height display=$display")
    if (client.sendAttach(token, display, width, height)) return true
    mapOwner = null
    client.onPackage = null
    return false
  }

  fun resize(owner: Any, width: Int, height: Int) {
    if (mapOwner === owner) {
      android.util.Log.d("MotoLinkDiPlay", "RESIZE ${width}x$height")
      client.sendResize(width, height)
    }
  }

  fun detach(owner: Any) {
    if (mapOwner === owner) {
      android.util.Log.d("MotoLinkDiPlay", "DETACH")
      client.sendDetach()
      client.onPackage = null
      mapOwner = null
    }
  }

  private fun runMain(action: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) action() else handler.post(action)
  }

  companion object {
    @Volatile private var instance: DiPlayConnectionManager? = null
    fun get(context: Context): DiPlayConnectionManager = instance ?: synchronized(this) {
      instance ?: DiPlayConnectionManager(context).also { instance = it }
    }
  }
}
