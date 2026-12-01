package com.motolink

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.app.ActivityCompat
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.LifecycleEventListener
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import com.facebook.react.bridge.ReadableMap
import com.facebook.react.modules.core.DeviceEventManagerModule
import com.facebook.react.modules.core.PermissionAwareActivity
import com.facebook.react.modules.core.PermissionListener

/** Foreground-only GPS source. It never creates or synthesises a speed value. */
class MotoLinkGpsModule(private val context: ReactApplicationContext) :
  ReactContextBaseJavaModule(context), LocationListener, LifecycleEventListener {

  companion object {
    private const val MODULE_NAME = "MotoLinkGps"
    private const val EVENT_UPDATE = "MotoLinkGpsUpdate"
    private const val REQUEST_LOCATION = 4812
    private const val MAX_ACCURACY_METRES = 50f
    private const val MAX_AGE_MILLIS = 10_000L
    private const val LOG_TAG = "MotoLinkGps"
  }

  private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
  private var isSubscribed = false
  private var shouldResume = false
  private var permissionListener: PermissionListener? = null
  private var lastLocationReceivedAt = 0L
  private var lastAcceptedFixAt = 0L
  private var subscriptionStartedAt = 0L
  private val mainHandler = Handler(Looper.getMainLooper())
  private val staleWatchdog = object : Runnable {
    override fun run() {
      if (!isSubscribed) return
      val now = System.currentTimeMillis()
      val referenceTime = if (lastAcceptedFixAt > 0L) lastAcceptedFixAt else subscriptionStartedAt
      val acceptedFixAge = now - referenceTime
      if (referenceTime > 0L && acceptedFixAge >= MAX_AGE_MILLIS) {
        Log.w(LOG_TAG, "Watchdog triggered: lastAcceptedFixAt=$lastAcceptedFixAt ageMs=$acceptedFixAge triggerAt=$now")
        emitStatus("stale", "No accepted GPS fix for ${acceptedFixAge}ms")
        return
      }
      val delay = (MAX_AGE_MILLIS - acceptedFixAge).coerceAtLeast(1L)
      Log.d(LOG_TAG, "Watchdog rescheduled: lastAcceptedFixAt=$lastAcceptedFixAt ageMs=$acceptedFixAge delayMs=$delay")
      mainHandler.postDelayed(this, delay)
    }
  }

  init { context.addLifecycleEventListener(this) }

  override fun getName(): String = MODULE_NAME

  @ReactMethod
  fun requestPermission(promise: Promise) {
    if (hasFineLocationPermission()) {
      // Keep the promise contract stable across the first grant and later launches.
      promise.resolve("granted")
      return
    }
    val activity = context.currentActivity as? PermissionAwareActivity
    if (activity == null) {
      promise.reject("NO_ACTIVITY", "A foreground activity is required to request location permission.")
      return
    }
    permissionListener = PermissionListener { requestCode, _, grantResults ->
      if (requestCode != REQUEST_LOCATION) return@PermissionListener false
      // GPS_PROVIDER requires precise location; approximate-only permission is not sufficient.
      val granted = hasFineLocationPermission()
      emitStatus(if (granted) "permissionGranted" else permissionState(), "Permission request completed")
      promise.resolve(if (granted) "granted" else permissionState())
      permissionListener = null
      true
    }
    activity.requestPermissions(
      arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
      REQUEST_LOCATION,
      permissionListener,
    )
  }

  @ReactMethod
  fun getStatus(promise: Promise) { promise.resolve(permissionState()) }

  @ReactMethod
  fun startUpdates(options: ReadableMap?, promise: Promise) {
    shouldResume = true
    Log.d(LOG_TAG, "startUpdates requested: subscribed=$isSubscribed")
    if (!hasFineLocationPermission()) {
      emitStatus(permissionState(), "Fine location permission unavailable")
      promise.resolve(false)
      return
    }
    if (!isLocationEnabled()) {
      emitStatus("locationDisabled", "GPS provider disabled")
      promise.resolve(false)
      return
    }
    if (!isSubscribed) {
      try {
        locationManager.requestLocationUpdates(
          LocationManager.GPS_PROVIDER,
          1_000L,
          0f,
          this,
          Looper.getMainLooper(),
        )
        isSubscribed = true
        subscriptionStartedAt = System.currentTimeMillis()
        Log.d(LOG_TAG, "Location listener registered: provider=${LocationManager.GPS_PROVIDER} intervalMs=1000")
        beginStaleWatchdog()
      } catch (securityException: SecurityException) {
        emitStatus(permissionState(), "Location listener registration denied")
        promise.resolve(false)
        return
      }
    }
    emitStatus("searching", "Waiting for an accepted GPS fix")
    promise.resolve(true)
  }

  @ReactMethod
  fun stopUpdates(promise: Promise) {
    shouldResume = false
    Log.d(LOG_TAG, "stopUpdates requested")
    stopLocationUpdates()
    promise.resolve(null)
  }

  // Required by NativeEventEmitter; JavaScript owns its subscriptions.
  @ReactMethod fun addListener(eventName: String) = Unit
  @ReactMethod fun removeListeners(count: Double) = Unit

  override fun onLocationChanged(location: Location) {
    val receivedAt = System.currentTimeMillis()
    lastLocationReceivedAt = receivedAt
    val ageMillis = receivedAt - location.time
    val accurate = location.hasAccuracy() && location.accuracy <= MAX_ACCURACY_METRES
    val fresh = ageMillis in 0..MAX_AGE_MILLIS
    Log.d(
      LOG_TAG,
      "Location callback: receivedAt=$receivedAt provider=${location.provider} timestamp=${location.time} ageMs=$ageMillis accuracy=${if (location.hasAccuracy()) location.accuracy else "none"} hasSpeed=${location.hasSpeed()}",
    )
    if (!accurate || !fresh) {
      val reason = when {
        !accurate && !fresh -> "accuracy>${MAX_ACCURACY_METRES}m or missing; timestamp is stale/future"
        !accurate -> "accuracy>${MAX_ACCURACY_METRES}m or missing"
        else -> "timestamp is stale/future"
      }
      Log.w(LOG_TAG, "Fix rejected: $reason; lastAcceptedFixAt=$lastAcceptedFixAt")
      return
    }

    lastAcceptedFixAt = receivedAt
    Log.d(LOG_TAG, "Fix accepted: timestamp=${location.time} accuracy=${location.accuracy} lastAcceptedFixAt=$lastAcceptedFixAt")
    beginStaleWatchdog()
    val speedAvailable = location.hasSpeed() && location.speed >= 0f
    val status = if (speedAvailable) "ready" else "searching"
    Log.d(LOG_TAG, "Status transition: status=$status reason=Accepted GPS fix; speedAvailable=$speedAvailable lastAcceptedFixAt=$lastAcceptedFixAt")
    val payload = Arguments.createMap().apply {
      putString("status", status)
      putDouble("latitude", location.latitude)
      putDouble("longitude", location.longitude)
      putDouble("speedMps", location.speed.toDouble())
      putDouble("accuracy", if (location.hasAccuracy()) location.accuracy.toDouble() else -1.0)
      putDouble("timestamp", location.time.toDouble())
      putBoolean("speedAvailable", speedAvailable)
    }
    emit(EVENT_UPDATE, payload)
  }

  override fun onProviderDisabled(provider: String) {
    if (provider == LocationManager.GPS_PROVIDER) {
      Log.d(LOG_TAG, "Provider disabled: $provider")
      emitStatus("locationDisabled", "GPS provider disabled")
    }
  }
  override fun onProviderEnabled(provider: String) {
    if (provider == LocationManager.GPS_PROVIDER && hasFineLocationPermission()) {
      Log.d(LOG_TAG, "Provider enabled: $provider")
      emitStatus("searching", "GPS provider enabled")
    }
  }
  override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

  override fun onHostResume() {
    Log.d(LOG_TAG, "Lifecycle: host resumed; shouldResume=$shouldResume subscribed=$isSubscribed")
    if (shouldResume && hasFineLocationPermission() && isLocationEnabled() && !isSubscribed) {
      try {
        locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 0f, this, Looper.getMainLooper())
        isSubscribed = true
        subscriptionStartedAt = System.currentTimeMillis()
        Log.d(LOG_TAG, "Location listener registered after resume: provider=${LocationManager.GPS_PROVIDER} intervalMs=1000")
        beginStaleWatchdog()
        emitStatus("searching", "Resumed; waiting for an accepted GPS fix")
      } catch (_: SecurityException) { emitStatus(permissionState(), "Location listener registration denied after resume") }
    }
  }
  override fun onHostPause() { Log.d(LOG_TAG, "Lifecycle: host paused"); stopLocationUpdates() }
  override fun onHostDestroy() { Log.d(LOG_TAG, "Lifecycle: host destroyed"); stopLocationUpdates() }

  override fun invalidate() {
    stopLocationUpdates()
    context.removeLifecycleEventListener(this)
    super.invalidate()
  }

  private fun stopLocationUpdates() {
    if (!isSubscribed) return
    Log.d(LOG_TAG, "Location listener removed: lastLocationReceivedAt=$lastLocationReceivedAt lastAcceptedFixAt=$lastAcceptedFixAt")
    locationManager.removeUpdates(this)
    isSubscribed = false
    mainHandler.removeCallbacks(staleWatchdog)
    lastLocationReceivedAt = 0L
    lastAcceptedFixAt = 0L
    subscriptionStartedAt = 0L
  }
  private fun beginStaleWatchdog() {
    mainHandler.removeCallbacks(staleWatchdog)
    Log.d(LOG_TAG, "Watchdog scheduled/reset: lastAcceptedFixAt=$lastAcceptedFixAt triggerInMs=$MAX_AGE_MILLIS")
    mainHandler.postDelayed(staleWatchdog, MAX_AGE_MILLIS)
  }
  private fun hasFineLocationPermission() = ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
  private fun isLocationEnabled() = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
  private fun permissionState(): String {
    if (hasFineLocationPermission()) return if (isLocationEnabled()) "permissionGranted" else "locationDisabled"
    val activity = context.currentActivity
    val blocked = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION)
    return if (blocked) "permissionBlocked" else "permissionDenied"
  }
  private fun emitStatus(status: String, reason: String) {
    Log.d(LOG_TAG, "Status transition: status=$status reason=$reason lastAcceptedFixAt=$lastAcceptedFixAt")
    val payload = Arguments.createMap().apply {
      putString("status", status)
      putNull("latitude"); putNull("longitude"); putNull("speedMps"); putNull("accuracy"); putDouble("timestamp", System.currentTimeMillis().toDouble()); putBoolean("speedAvailable", false)
    }
    emit(EVENT_UPDATE, payload)
  }
  private fun emit(event: String, payload: com.facebook.react.bridge.WritableMap) {
    context.getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java).emit(event, payload)
  }
}
