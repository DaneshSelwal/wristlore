package io.github.daneshselwal.wristlorelite

import android.Manifest
import android.bluetooth.*
import android.content.Context
import android.content.pm.PackageManager
import io.github.daneshselwal.cmfcompanion.ble.Uuids
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout

/** Discover services on an already connected Pro 2. Never subscribe, pair or write. */
suspend fun checkLink(ctx: Context): String {
    check(ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED) {
        "Allow Nearby devices."
    }
    val manager = requireNotNull(ctx.getSystemService(BluetoothManager::class.java))
    val watches = manager.getConnectedDevices(BluetoothProfile.GATT).filter { isPro2(it.name) }
    val device = watches.singleOrNull() ?: error(if(watches.isEmpty())
        "No connected Pro 2 found. Open Nothing X and sync first." else "Multiple Pro 2 watches connected.")
    val connected = CompletableDeferred<Unit>()
    val discovered = CompletableDeferred<Unit>()
    val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, state: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS || state == BluetoothProfile.STATE_DISCONNECTED) {
                val failure = IllegalStateException("Watch link closed ($status).")
                connected.completeExceptionally(failure)
                discovered.completeExceptionally(failure)
            } else if (state == BluetoothProfile.STATE_CONNECTED) connected.complete(Unit)
        }
        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) discovered.complete(Unit)
            else discovered.completeExceptionally(IllegalStateException("Service check failed ($status)."))
        }
    }
    val client = checkNotNull(device.connectGatt(ctx,false,callback,BluetoothDevice.TRANSPORT_LE))
    try {
        withTimeout(12000) {
            connected.await()
            check(client.discoverServices()) { "Service discovery unavailable." }
            discovered.await()
        }
        check(client.getService(Uuids.CMD_SERVICE)!=null && client.getService(Uuids.DATA_SERVICE)!=null) {
            "Bluetooth connected, but required watch services were missing."
        }
        return "Pro 2 reachable. Command and data services found. This check did not sign in or send a face."
    } finally { client.close() }
}
