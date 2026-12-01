package com.motolink.music

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.util.ArrayDeque
import java.util.UUID

interface MusicTransportListener { fun onState(state: String, detail: String? = null); fun onProtocol(json: String) }

class IosMusicBleClient(private val context: Context, private val listener: MusicTransportListener) {
  companion object {
    val SERVICE_UUID: UUID = UUID.fromString("7A6D0001-8E4A-4D89-9EF2-000000000001")
    val STATE_UUID: UUID = UUID.fromString("7A6D0002-8E4A-4D89-9EF2-000000000001")
    val CONTROL_UUID: UUID = UUID.fromString("7A6D0003-8E4A-4D89-9EF2-000000000001")
    val PROTOCOL_UUID: UUID = UUID.fromString("7A6D0005-8E4A-4D89-9EF2-000000000001")
    private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    private const val SCAN_TIMEOUT_MS = 15_000L
    private val BACKOFF_MS = longArrayOf(1_000, 2_000, 5_000, 10_000, 30_000)
  }
  private val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
  private val adapter: BluetoothAdapter? get() = manager.adapter
  private val handler = Handler(Looper.getMainLooper())
  private val decoder = MusicProtocolDecoder()
  private val writes = ArrayDeque<ByteArray>()
  private var gatt: BluetoothGatt? = null
  private var control: BluetoothGattCharacteristic? = null
  private var mtu = 23
  private var scanning = false
  private var writeInFlight = false
  private var reconnectAttempt = 0
  private var selectedDevice: BluetoothDevice? = null
  private var requested = false
  private val callback = IosMusicGattCallback(this)
  private val scanCallback = object : ScanCallback() {
    override fun onScanResult(callbackType: Int, result: ScanResult) { if (!scanning) return; stopScan(); selectedDevice = result.device; connect(result.device) }
    override fun onScanFailed(errorCode: Int) { scanning = false; listener.onState("protocolError", "Scan failed: $errorCode") }
  }

  fun start() {
    requested = true
    if (!bluetoothReady()) { listener.onState(if (hasPermissions()) "bluetoothUnavailable" else "permissionRequired"); return }
    if (gatt != null) return
    selectedDevice?.let { connect(it) } ?: scan()
  }
  fun stop() { requested = false; handler.removeCallbacksAndMessages(null); stopScan(); writes.clear(); writeInFlight = false; gatt?.disconnect(); gatt?.close(); gatt = null; control = null; listener.onState("disconnected") }
  fun sendCommand(name: String) {
    val json = JSONObject().put("v", 1).put("type", "command").put("id", UUID.randomUUID().toString()).put("payload", JSONObject().put("name", name)).toString()
    if (control == null || gatt == null) { listener.onState("disconnected", "No test peripheral connected"); return }
    val messageId = (System.currentTimeMillis() and 0xffff).toInt()
    writes.addAll(MusicProtocolDecoder.frame(json, messageId, mtu)); drainWrites()
  }
  private fun scan() {
    if (scanning || !hasPermissions()) return
    val scanner = adapter?.bluetoothLeScanner ?: run { listener.onState("bluetoothUnavailable"); return }
    scanning = true; listener.onState("scanning")
    scanner.startScan(listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE_UUID)).build()), ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scanCallback)
    handler.postDelayed({ if (scanning) { stopScan(); listener.onState("disconnected", "MotoLink test peripheral not found") } }, SCAN_TIMEOUT_MS)
  }
  private fun stopScan() { if (!scanning) return; adapter?.bluetoothLeScanner?.stopScan(scanCallback); scanning = false }
  private fun connect(device: BluetoothDevice) { if (!hasPermissions()) return; listener.onState("connecting"); gatt?.close(); gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE) }
  internal fun onConnectionStateChange(connection: BluetoothGatt, status: Int, newState: Int) {
    if (newState == android.bluetooth.BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) { reconnectAttempt = 0; connection.requestMtu(185); connection.discoverServices(); return }
    connection.close(); if (gatt === connection) gatt = null; control = null; listener.onState("disconnected", "GATT status $status"); scheduleReconnect()
  }
  internal fun onMtuChanged(newMtu: Int, status: Int) { if (status == BluetoothGatt.GATT_SUCCESS) mtu = newMtu }
  internal fun onServicesDiscovered(connection: BluetoothGatt, status: Int) {
    val service: BluetoothGattService? = connection.getService(SERVICE_UUID)
    val state = service?.getCharacteristic(STATE_UUID); control = service?.getCharacteristic(CONTROL_UUID)
    if (status != BluetoothGatt.GATT_SUCCESS || state == null || control == null) { listener.onState("protocolError", "MotoLink GATT characteristics missing"); connection.disconnect(); return }
    connection.setCharacteristicNotification(state, true)
    val descriptor = state.getDescriptor(CCCD_UUID)
    if (descriptor == null) { listener.onState("protocolError", "State notification descriptor missing"); connection.disconnect(); return }
    descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
    if (!connection.writeDescriptor(descriptor)) { listener.onState("protocolError", "Unable to subscribe to state"); connection.disconnect() }
  }
  internal fun onDescriptorWrite(connection: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
    if (status != BluetoothGatt.GATT_SUCCESS) { listener.onState("protocolError", "Notification subscription failed"); connection.disconnect(); return }
    listener.onState("connected")
    connection.getService(SERVICE_UUID)?.getCharacteristic(PROTOCOL_UUID)?.let { connection.readCharacteristic(it) }
  }
  internal fun onCharacteristicChanged(value: ByteArray) { decoder.accept(value)?.let { listener.onProtocol(it) } }
  internal fun onCharacteristicWrite(status: Int) { writeInFlight = false; if (status != BluetoothGatt.GATT_SUCCESS) listener.onState("protocolError", "Control write failed"); drainWrites() }
  private fun drainWrites() {
    if (writeInFlight || writes.isEmpty()) return
    val characteristic = control ?: return; val connection = gatt ?: return
    val next = writes.removeFirst(); characteristic.value = next; characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
    writeInFlight = connection.writeCharacteristic(characteristic)
    if (!writeInFlight) listener.onState("protocolError", "Control write was rejected")
  }
  private fun scheduleReconnect() { if (!requested || !bluetoothReady()) return; val delay = BACKOFF_MS[reconnectAttempt.coerceAtMost(BACKOFF_MS.lastIndex)]; reconnectAttempt++; listener.onState("reconnecting", "Retrying in ${delay / 1000}s"); handler.postDelayed({ if (requested) selectedDevice?.let { connect(it) } ?: scan() }, delay) }
  private fun hasPermissions(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED && ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED)
  private fun bluetoothReady(): Boolean = adapter?.isEnabled == true
}
