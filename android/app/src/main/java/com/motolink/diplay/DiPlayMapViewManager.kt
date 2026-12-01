package com.motolink.diplay

import android.view.ViewGroup
import android.widget.FrameLayout
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.LifecycleEventListener
import com.facebook.react.common.MapBuilder
import com.facebook.react.uimanager.SimpleViewManager
import com.facebook.react.uimanager.ThemedReactContext
import com.facebook.react.uimanager.UIManagerHelper
import com.facebook.react.uimanager.annotations.ReactProp
import com.facebook.react.uimanager.events.Event
import com.facebook.react.uimanager.ViewManagerDelegate
import com.facebook.react.viewmanagers.DiPlayMapManagerDelegate
import com.facebook.react.viewmanagers.DiPlayMapManagerInterface

class DiPlayReactMapView(private val reactContext: ThemedReactContext) : FrameLayout(reactContext), LifecycleEventListener {
  private val manager = DiPlayConnectionManager.get(reactContext)
  private val owner = Any()
  private val container = DiPlayMapContainer(reactContext, manager)
  private var enabled = true
  private var hostResumed = true
  private var running = false

  init {
    addView(container, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    container.onState = { emit(it) }
    reactContext.addLifecycleEventListener(this)
  }

  fun setActive(value: Boolean) { enabled = value; update() }
  override fun onAttachedToWindow() { super.onAttachedToWindow(); update() }
  override fun onDetachedFromWindow() { stop(); super.onDetachedFromWindow() }
  override fun onHostResume() { hostResumed = true; update() }
  override fun onHostPause() { hostResumed = false; update() }
  override fun onHostDestroy() { stop() }
  fun dispose() { stop(); container.onState = null; reactContext.removeLifecycleEventListener(this) }

  private fun update() {
    if (enabled && hostResumed && isAttachedToWindow) {
      if (!running) { running = true; manager.acquire(owner); container.start() }
    } else stop()
  }
  private fun stop() {
    if (!running) return
    running = false
    container.stop()
    manager.release(owner)
  }
  private fun emit(state: DiPlayConnectionState) {
    val dispatcher = UIManagerHelper.getEventDispatcherForReactTag(reactContext, id) ?: return
    val data = Arguments.createMap().apply {
      putString("status", state.status)
      putString("detail", state.detail)
      putBoolean("streamActive", state.streamActive)
      putBoolean("surfaceAttached", state.status == "surfacePackageReady" || (container.hasSurfacePackage && state.status == "bound"))
    }
    dispatcher.dispatchEvent(MapStatusEvent(UIManagerHelper.getSurfaceId(this), id, data))
  }
}

private class MapStatusEvent(surfaceId: Int, viewId: Int, private val data: com.facebook.react.bridge.WritableMap) : Event<MapStatusEvent>(surfaceId, viewId) {
  override fun getEventName() = "topMapStatus"
  override fun getEventData() = data
  override fun canCoalesce() = false
}

class DiPlayMapViewManager : SimpleViewManager<DiPlayReactMapView>(), DiPlayMapManagerInterface<DiPlayReactMapView> {
  private val delegate = DiPlayMapManagerDelegate<DiPlayReactMapView, DiPlayMapViewManager>(this)
  override fun getDelegate(): ViewManagerDelegate<DiPlayReactMapView> = delegate
  override fun getName() = "DiPlayMap"
  override fun createViewInstance(context: ThemedReactContext) = DiPlayReactMapView(context)
  @ReactProp(name = "active", defaultBoolean = true)
  override fun setActive(view: DiPlayReactMapView, value: Boolean) = view.setActive(value)
  override fun onDropViewInstance(view: DiPlayReactMapView) { view.dispose(); super.onDropViewInstance(view) }
  override fun getExportedCustomDirectEventTypeConstants(): MutableMap<String, Any> =
    MapBuilder.of("topMapStatus", MapBuilder.of("registrationName", "onMapStatus"))
}
