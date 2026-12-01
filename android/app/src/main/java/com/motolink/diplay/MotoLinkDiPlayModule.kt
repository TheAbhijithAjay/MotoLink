package com.motolink.diplay

import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.LifecycleEventListener
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import com.facebook.react.modules.core.DeviceEventManagerModule

/** React Native status bridge for DiPlay's separately installed map service. */
class MotoLinkDiPlayModule(private val context: ReactApplicationContext) :
  ReactContextBaseJavaModule(context), LifecycleEventListener {

  private val manager = DiPlayConnectionManager.get(context)
  private val owner = Any()
  private var requested = false
  private val observer: (DiPlayConnectionState) -> Unit = { emitState(it) }

  init {
    context.addLifecycleEventListener(this)
    manager.observe(observer)
  }

  override fun getName(): String = MODULE_NAME

  @ReactMethod
  fun startConnection(promise: Promise) {
    requested = true
    manager.acquire(owner)
    promise.resolve(true)
  }

  @ReactMethod
  fun stopConnection(promise: Promise) {
    requested = false
    manager.release(owner)
    promise.resolve(null)
  }

  @ReactMethod
  fun getStatus(promise: Promise) {
    promise.resolve(stateMap(manager.state()))
  }

  // Required by NativeEventEmitter; JavaScript owns event subscriptions.
  @ReactMethod fun addListener(eventName: String) = Unit
  @ReactMethod fun removeListeners(count: Double) = Unit

  override fun invalidate() {
    manager.release(owner)
    manager.unobserve(observer)
    context.removeLifecycleEventListener(this)
    super.invalidate()
  }

  override fun onHostResume() { if (requested) manager.acquire(owner) }
  override fun onHostPause() = manager.release(owner)
  override fun onHostDestroy() = manager.release(owner)

  private fun emitState(state: DiPlayConnectionState) {
    context.getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
      .emit(EVENT_STATUS, stateMap(state))
  }

  private fun stateMap(state: DiPlayConnectionState) = Arguments.createMap().apply {
    putString("status", state.status)
    putString("detail", state.detail)
    putBoolean("streamActive", state.streamActive)
  }

  private companion object {
    const val MODULE_NAME = "MotoLinkDiPlay"
    const val EVENT_STATUS = "MotoLinkDiPlayStatus"
  }
}
