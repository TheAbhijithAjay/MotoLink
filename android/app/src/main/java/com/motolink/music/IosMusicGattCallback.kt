package com.motolink.music

import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor

class IosMusicGattCallback(private val client: IosMusicBleClient) : BluetoothGattCallback() {
  override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) = client.onConnectionStateChange(gatt, status, newState)
  override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) = client.onServicesDiscovered(gatt, status)
  override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) = client.onDescriptorWrite(gatt, descriptor, status)
  override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) = client.onCharacteristicChanged(characteristic.value ?: byteArrayOf())
  override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) = client.onCharacteristicWrite(status)
  override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) = client.onMtuChanged(mtu, status)
}
