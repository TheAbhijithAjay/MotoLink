package com.motolink.diplay

import android.content.Context
import android.util.Log
import android.view.SurfaceControlViewHost
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.FrameLayout

/** Owns exactly one surface attachment for the lifetime of this view. */
class DiPlayMapContainer(context: Context, private val manager: DiPlayConnectionManager) : FrameLayout(context) {
  var onState: ((DiPlayConnectionState) -> Unit)? = null
  private val surface = SurfaceView(context)
  private var ready = false
  private var requested = false
  private var active = false
  private var pkg: SurfaceControlViewHost.SurfacePackage? = null
  val hasSurfacePackage: Boolean get() = pkg != null
  private val observer: (DiPlayConnectionState) -> Unit = { state ->
    if (state.status == "bound") tryAttach()
    else if (state.status in setOf("disconnected", "idle", "reconnecting", "bindFailed", "unavailable", "error")) {
      clearAttachment()
    }
    onState?.invoke(state)
  }

  init {
    addView(surface, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    surface.holder.addCallback(object : SurfaceHolder.Callback {
      override fun surfaceCreated(holder: SurfaceHolder) {
        Log.d("MotoLinkDiPlay", "Surface created")
        ready = true
        tryAttach()
      }
      override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        if (requested && width > 0 && height > 0) manager.resize(this@DiPlayMapContainer, width, height)
        else tryAttach()
      }
      override fun surfaceDestroyed(holder: SurfaceHolder) {
        Log.d("MotoLinkDiPlay", "Surface destroyed")
        ready = false
        clearAttachment()
      }
    })
  }

  fun start() {
    active = true
    manager.observe(observer)
    tryAttach()
  }

  fun stop() {
    active = false
    manager.unobserve(observer)
    clearAttachment()
  }

  private fun tryAttach() {
    if (!active || !ready || requested || surface.width <= 0 || surface.height <= 0) return
    val token = surface.hostToken ?: return
    val display = surface.display ?: return
    requested = manager.attach(this, token, display.displayId, surface.width, surface.height) { received ->
      if (!active || !ready || !requested) received.release()
      else {
        pkg?.release()
        pkg = received
        surface.setChildSurfacePackage(received)
      }
    }
  }

  private fun clearAttachment() {
    if (requested) manager.detach(this)
    requested = false
    pkg?.release()
    pkg = null
  }
}
