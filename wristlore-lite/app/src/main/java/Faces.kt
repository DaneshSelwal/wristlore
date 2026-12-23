package io.github.daneshselwal.wristlorelite

import android.Manifest
import android.content.pm.PackageManager
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.util.Base64
import io.github.daneshselwal.cmfcompanion.ble.WatchConnection
import io.github.daneshselwal.cmfcompanion.protocol.*
import kotlinx.coroutines.*

fun isPro2(name:String?) = name!=null && Regex("^CMF Watch Pro 2(?:[- _].*)?$", RegexOption.IGNORE_CASE).matches(name.trim())
fun resultText(code:Int) = when(code) {
    1 -> "Watch confirmed installation."
    10 -> "Face not activated. Check for a duplicate or free up a slot on the watch. No other face was deleted."
    else -> "Installation unconfirmed (watch response $code)."
}
class Faces(private val ctx:Context) {
    private val prefs=ctx.getSharedPreferences("watch",Context.MODE_PRIVATE)
    private val manager get()=requireNotNull(ctx.getSystemService(BluetoothManager::class.java))
    private val adapter get()=requireNotNull(manager.adapter).also { check(it.isEnabled){"Turn on Bluetooth."} }
    val saved get()=prefs.getString("address",null)
    fun forget() { prefs.edit().clear().apply() }
    private fun save(d:BluetoothDevice,key:ByteArray) {
        val value=Base64.encodeToString(KeyVault.encrypt(key),Base64.NO_WRAP)
        check(prefs.edit().putString("key",value).putString("address",d.address).commit())
    }
    private fun connected():List<BluetoothDevice> {
        if(ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED) error("Allow Nearby devices.")
        return manager.getConnectedDevices(BluetoothProfile.GATT)
    }
    fun busy(device:BluetoothDevice)=connected().any {it.address==device.address}
    suspend fun nearby():List<BluetoothDevice> {
        if(ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED) error("Allow Nearby devices.")
        if(ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)!=PackageManager.PERMISSION_GRANTED) error("Allow Nearby devices.")
        val devices=java.util.concurrent.ConcurrentHashMap<String,BluetoothDevice>()
        for(d in adapter.bondedDevices+connected()) if(isPro2(d.name)) devices[d.address]=d
        val scanner=requireNotNull(adapter.bluetoothLeScanner)
        var failure:Int?=null
        val cb=object:ScanCallback() {
            override fun onScanResult(type:Int,result:ScanResult) {
                if(ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED) return
                if(isPro2(result.scanRecord?.deviceName ?: result.device.name)) devices[result.device.address]=result.device
            }
            override fun onScanFailed(code:Int) { failure=code }
        }
        try { scanner.startScan(cb); delay(6500) } finally { scanner.stopScan(cb) }
        check(devices.isNotEmpty()) { failure?.let{"Bluetooth scan error $it"} ?: "No Pro 2 found. Wake your watch and check Nearby devices permission." }
        return devices.values.sortedBy { it.address }
    }

    suspend fun transfer(bytes:ByteArray?, selected:BluetoothDevice?=null, imported:ByteArray?=null,
                         pairing:Boolean=false, status:(String)->Unit):String {
        if(ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED) error("Allow Nearby devices.")
        val face=bytes?.let { Features.checkWatchface(it) ?: error("Invalid watch face.") }
        val device=selected ?: adapter.getRemoteDevice(saved ?: error("Choose a watch first."))
        require(!pairing || (selected!=null && imported==null && face==null))
        if(pairing) check(device.bondState==BluetoothDevice.BOND_NONE) { "This watch already has a Bluetooth bond. Use its existing key. Do not unbind it." }
        val key=if(pairing) null else imported ?: KeyVault.decrypt(Base64.decode(prefs.getString("key",null),Base64.NO_WRAP))
        status("Waiting for the watch to be free…")
        withTimeoutOrNull(15000) { while(busy(device)) delay(750) }
        check(!busy(device)) { "Watch is busy. Nothing X may be connected. Retry after the connection is released. Do not unbind." }
        val link=WatchConnection(ctx) {}
        try {
            status("Connecting to Pro 2…")
            link.connect(device,pairing)
            val active=if(pairing) {
                status("Confirm on your watch if prompted.")
                link.pair().also { save(device,it) }
            } else requireNotNull(key)
            status("Checking watch access…")
            try { link.authenticate(active,"Wristlore Lite") }
            catch(e:Auth.AuthException) { error("Watch rejected the key. Nothing was uploaded.") }
            if(imported!=null) save(device,imported)
            if(face==null) return "Watch verified. Connection released."
            status("Checking free slots…")
            delay(1300)
            val list=link.seen["FACE_LIST"]?.let(FaceList::parse)
            if(list!=null) {
                check(face.id.toLong() !in list.ids) { "That face is already on the watch. Select it on your wrist." }
                check(list.capacity==0 || list.count<list.capacity) { "Gallery full. Free a slot before uploading." }
            }
            var last=-1
            val code=link.installWatchface(bytes,face.id) { pct ->
                if(last!=pct) { status("Sending ${face.name}   $pct%"); last=pct }
            }
            return resultText(code)
        } finally { link.close() }
    }
}
