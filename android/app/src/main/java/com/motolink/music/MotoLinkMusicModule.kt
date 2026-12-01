package com.motolink.music

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.LifecycleEventListener
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import com.facebook.react.modules.core.DeviceEventManagerModule
import com.facebook.react.modules.core.PermissionAwareActivity
import com.facebook.react.modules.core.PermissionListener

class MotoLinkMusicModule(private val context: ReactApplicationContext) : ReactContextBaseJavaModule(context), LifecycleEventListener, MusicTransportListener {
  companion object { private const val REQUEST_BLUETOOTH = 4813; private const val EVENT = "MotoLinkMusicTransport" }
  private val client = IosMusicBleClient(context, this)
  private var permissionListener: PermissionListener? = null
  init { context.addLifecycleEventListener(this) }
  override fun getName(): String = "MotoLinkMusic"
  @ReactMethod fun requestPermissions(promise: Promise) {
    if (hasPermissions()) { promise.resolve("granted"); return }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) { promise.resolve("granted"); return }
    val activity = context.currentActivity as? PermissionAwareActivity ?: run { promise.reject("NO_ACTIVITY", "A foreground activity is required."); return }
    permissionListener = PermissionListener { requestCode, _, _ ->
      if (requestCode != REQUEST_BLUETOOTH) return@PermissionListener false
      promise.resolve(if (hasPermissions()) "granted" else "denied"); permissionListener = null; true
    }
    activity.requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT), REQUEST_BLUETOOTH, permissionListener)
  }
  @ReactMethod fun start(promise: Promise) { if (!hasPermissions()) { onState("permissionRequired"); promise.resolve(false); return }; client.start(); promise.resolve(true) }
  @ReactMethod fun stop(promise: Promise) { client.stop(); promise.resolve(null) }
  @ReactMethod fun sendTestCommand(command: String, promise: Promise) { client.sendCommand(command); promise.resolve(null) }
  @ReactMethod fun addListener(eventName: String) = Unit
  @ReactMethod fun removeListeners(count: Double) = Unit
  override fun onState(state: String, detail: String?) { emit(Arguments.createMap().apply { putString("kind", "connection"); putString("state", state); putString("detail", detail) }) }
  override fun onProtocol(json: String) { emit(Arguments.createMap().apply { putString("kind", "protocol"); putString("json", json) }) }
  override fun onHostResume() = Unit
  override fun onHostPause() { client.stop() }
  override fun onHostDestroy() { client.stop() }
  override fun invalidate() { client.stop(); context.removeLifecycleEventListener(this); super.invalidate() }
  private fun hasPermissions() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED && ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED)
  private fun emit(payload: com.facebook.react.bridge.WritableMap) { context.getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java).emit(EVENT, payload) }
}
