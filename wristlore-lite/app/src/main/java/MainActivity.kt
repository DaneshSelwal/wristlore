package io.github.daneshselwal.wristlorelite

import android.Manifest
import android.app.*
import android.bluetooth.BluetoothDevice
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.AnimatedImageDrawable
import java.nio.ByteBuffer
import android.os.Bundle
import android.text.InputType
import android.view.*
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.core.content.FileProvider
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.lifecycleScope
import io.github.daneshselwal.cmfcompanion.protocol.*
import kotlinx.coroutines.*
import java.io.File
import java.time.LocalDate

private const val policy="Wristlore Lite reads only the health categories you allow from Nothing X in Health Connect. Previews stay on your phone. Share creates a temporary text file for the app you select. Cached reports over an hour old are cleared at launch. No automatic uploads or location history."
class Privacy:Activity() {
    override fun onCreate(b:Bundle?) {
        super.onCreate(b)
        setContentView(TextView(this).apply { text=policy; textSize=18f; setPadding(70,200,70,80) })
    }
}
class MainActivity:ComponentActivity() {
    private val ink=Color.rgb(246,244,239)
    private val muted=Color.rgb(176,181,185)
    private val accent=Color.rgb(255,161,127)
    private val panel=Color.rgb(33,35,40)
    private val bg=Color.rgb(16,17,20)
    private lateinit var scroll:ScrollView
    private lateinit var root:LinearLayout
    private lateinit var banner:TextView
    private val faces by lazy { Faces(applicationContext) }
    private val cache by lazy { File(cacheDir,"share").apply { mkdirs() } }
    private var reporting=false
    private var preview=""
    private var period=7
    private var busy=false
    private var note=""
    private var selection="ClaudeSun"
    private var useAlbum=false
    private var scene="Day"
    private var custom:ByteArray?=null
    private var pending:(()->Unit)?=null
    private val perms=arrayOf(Manifest.permission.BLUETOOTH_CONNECT,Manifest.permission.BLUETOOTH_SCAN)
    private val bt=registerForActivityResult(RequestMultiplePermissions()) {
        val next=pending; pending=null
        if(perms.all { checkSelfPermission(it)==PackageManager.PERMISSION_GRANTED }) next?.invoke()
        else report("Nearby devices permission is needed for watch access.")
    }
    private val hc=registerForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        if(it.isEmpty()) report("No health access granted.") else load()
    }
    private val pick=registerForActivityResult(OpenDocument()) { uri ->
        if(uri!=null) work {
            val bytes=withContext(Dispatchers.IO) { requireNotNull(contentResolver.openInputStream(uri)).use { it.readNBytes(4194305) } }
            check(bytes.size<=4194304 && Features.checkWatchface(bytes)!=null){"Choose a valid Pro 2 .bin file up to 4 MiB."}
            edited=null;tint=null;custom=bytes;selection="Custom";note="File validated. Review before uploading."
        }
    }
    override fun onCreate(b:Bundle?) {
        super.onCreate(b)
        cache.listFiles()?.filter { System.currentTimeMillis()-it.lastModified()>3600000 }?.forEach { it.delete() }
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE)
        root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        scroll=ScrollView(this).apply {
            setBackgroundColor(bg); addView(root)
            setOnApplyWindowInsetsListener { _,v ->
                val i=v.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                setPadding(i.left,i.top,i.right,i.bottom);v
            }
        }
        root.setPadding(dp(19),dp(22),dp(19),dp(30))
        setContentView(scroll);draw()
    }
    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
    private fun shape(color:Int)=GradientDrawable().apply { setColor(color);cornerRadius=dp(18).toFloat() }
    private fun textView(s:String,size:Int=15,color:Int=ink,bold:Boolean=false)=TextView(this).apply {
        text=s;textSize=size.toFloat();setTextColor(color);setLineSpacing(dp(2).toFloat(),1f)
        if(bold) typeface=Typeface.DEFAULT_BOLD
    }
    private fun LinearLayout.line(s:String,size:Int=15,color:Int=ink,bold:Boolean=false) {
        addView(textView(s,size,color,bold).apply {setPadding(0,dp(4),0,dp(6))})
    }
    private fun LinearLayout.row()=LinearLayout(this@MainActivity).also { addView(it, -1,-2) }
    private fun LinearLayout.button(s:String,primary:Boolean=false,action:()->Unit) {
        val lp=if(orientation==LinearLayout.HORIZONTAL) LinearLayout.LayoutParams(0,-2,1f) else LinearLayout.LayoutParams(-1,-2)
        lp.setMargins(dp(2),dp(5),dp(2),dp(5))
        addView(textView(s,14,if(primary)bg else ink,true).apply {
            background=shape(if(primary)accent else Color.rgb(49,52,59))
            setPadding(dp(7),dp(13),dp(7),dp(13)); gravity=Gravity.CENTER; minHeight=dp(48)
            setOnClickListener { if(!busy) action() }
        },lp)
    }
    private fun card()=LinearLayout(this).apply {
        orientation=LinearLayout.VERTICAL; background=shape(panel)
        setPadding(dp(16),dp(13),dp(16),dp(13))
        root.addView(this,LinearLayout.LayoutParams(-1,-2).apply {topMargin=dp(12)})
    }
    private var weather = "Clear"
    private var tint: String? = null
    private var edited: ByteArray? = null
    private var editing = false
    private var exporting: ByteArray? = null
    private val saveFace = registerForActivityResult(CreateDocument("application/octet-stream")) { uri ->
        val data = exporting
        exporting = null
        if (uri != null && data != null) work {
            withContext(Dispatchers.IO) {
                requireNotNull(contentResolver.openOutputStream(uri)).use { it.write(data) }
            }
            note = "Saved your face locally. No upload started."
        }
    }

    private fun LinearLayout.strip(options: List<String>, active: String?, choose: (String)->Unit) {
        val rail = HorizontalScrollView(this@MainActivity)
        val items = LinearLayout(this@MainActivity)
        rail.addView(items)
        addView(rail, -1, -2)
        for (label in options) {
            val selected = label == active
            val pill = textView(label,14,if (selected) bg else ink,true).apply {
                gravity = Gravity.CENTER
                background = shape(if (selected) accent else Color.rgb(49,52,59))
                setPadding(dp(15),0,dp(15),0)
                isSelected = selected
                setOnClickListener { if (!busy) choose(label) }
            }
            items.addView(pill,LinearLayout.LayoutParams(-2,dp(48)).apply { marginEnd=dp(6) })
            if (selected) rail.post { rail.scrollTo(pill.left-(rail.width-pill.width)/2,0) }
        }
    }

    private var nightPreview = false
    private var previewJob: Job? = null
    private var faceAnimation: AnimatedImageDrawable? = null

    override fun onStart() {
        super.onStart()
        faceAnimation?.start()
    }
    override fun onStop() {
        faceAnimation?.stop()
        super.onStop()
    }

    private fun LinearLayout.showFace(name: String) {
        val animated = name in Gallery.animated
        val night = animated && name != "Pulse" && nightPreview
        val view = image(name, if (animated) 198 else 158)
        view.contentDescription = Gallery.title(name) + if (night) " night" else " preview"
        val frame = FrameLayout(this@MainActivity)
        addView(frame,view.layoutParams)
        frame.addView(view, -1, -1)
        if (!animated) return
        val suffix = (if (night) "-night" else "") +
            (if (name=="Nimbus" && weather!="Clear") "-$weather" else "")
        tint?.takeIf { name in Gallery.templates }?.let { key ->
            val clock = ImageView(this@MainActivity)
            assets.open(if(night) "clock-night.png" else "clock.png").use {
                clock.setImageBitmap(BitmapFactory.decodeStream(it))
            }
            clock.setColorFilter(Gallery.colors.getValue(key) or Color.BLACK)
            frame.addView(clock,-1,-1)
        }
        previewJob = lifecycleScope.launch {
            val drawable = withContext(Dispatchers.IO) {
                val bytes = assets.open("previews/$name$suffix.gif").use { it.readBytes() }
                ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) as AnimatedImageDrawable
            }
            drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
            view.setImageDrawable(drawable)
            faceAnimation = drawable
            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) drawable.start()
        }
        if (name != "Pulse") row().apply {
            button("Day", !night) { nightPreview = false; draw() }
            button("Night", night) { nightPreview = true; draw() }
        }
        if (name=="Nimbus") {
            line("Preview weather · Swipe for more",13,muted)
            strip(Gallery.weather,weather) { weather=it; draw() }
        }
    }

    private fun draw() {
        previewJob?.cancel()
        faceAnimation?.stop()
        faceAnimation = null
        root.removeAllViews()
        root.line("Wristlore Lite",29,ink,true)
        root.row().apply {
            button("Watch faces",!reporting){ reporting=false;preview="";note="";draw() }
            button("Health report",reporting){ reporting=true;note="";draw() }
        }
        banner=textView("",14,accent).apply { setPadding(0,dp(12),0,dp(4)) }
        root.addView(banner); report(note)
        if(reporting) reports() else gallery()
        scroll.scrollTo(0,0)
    }
    private fun report(s:String) {
        note=s; banner.text=s; banner.visibility=if(s.isBlank())View.GONE else View.VISIBLE
    }
    private fun work(block:suspend ()->Unit) {
        if(busy)return
        busy=true;scroll.scrollTo(0,0);window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lifecycleScope.launch {
            try { block() }
            catch(e:TimeoutCancellationException){note="Watch timed out. Check its screen before retrying."}
            catch(e:CancellationException){throw e}
            catch(e:Exception){note=e.message?:"Operation failed."}
            finally { busy=false;window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);if(!isDestroyed)draw() }
        }
    }
    private fun bluetooth(action:()->Unit) {
        if(perms.all { checkSelfPermission(it)==PackageManager.PERMISSION_GRANTED })action()
        else {pending=action;bt.launch(perms)}
    }
    private fun confirm(title:String,detail:String,yes:String,action:()->Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(detail).setNegativeButton("Cancel",null)
            .setPositiveButton(yes){_,_->action()}.show()
    }
    private fun image(name:String,size:Int):ImageView {
        val v=ImageView(this)
        assets.open("faces/$name.png").use { v.setImageBitmap(BitmapFactory.decodeStream(it)) }
        v.background=android.graphics.drawable.GradientDrawable().apply {shape=GradientDrawable.OVAL;setColor(bg)}
        v.clipToOutline=true
        v.layoutParams=LinearLayout.LayoutParams(dp(size),dp(size)).apply {gravity=Gravity.CENTER_HORIZONTAL}
        return v
    }
    private fun albumPanel() {
        card().apply {
            line("CLAUDE SUN 6   /   STILL ARTWORK",12,accent,true)
            val image=ImageView(this@MainActivity)
            assets.open("wallpapers/"+Album.file(scene)).use { image.setImageBitmap(BitmapFactory.decodeStream(it)) }
            image.background=GradientDrawable().apply { shape=GradientDrawable.OVAL;setColor(bg) }
            image.clipToOutline=true
            image.contentDescription="Claude $scene wallpaper"
            addView(image,LinearLayout.LayoutParams(dp(194),dp(194)).apply { gravity=Gravity.CENTER_HORIZONTAL;topMargin=dp(12);bottomMargin=dp(16) })
            row().apply {
                for(name in Album.scenes) button(name,scene==name){scene=name;note="";draw()}
            }
            line("Use your current Nothing X connection. The app supplies the clock. Animation and live widgets stay in the full face.",14,muted)
            button("Save photo & open Nothing X",true) {
                work {
                    report("Saving artwork…")
                    withContext(Dispatchers.IO) { Album.publish(applicationContext,scene) }
                    note="Saved to Pictures/Wristlore/"+Album.file(scene)
                    Toast.makeText(this@MainActivity,"Dial gallery → Album dial → "+Album.file(scene),Toast.LENGTH_LONG).show()
                    openNothing()
                }
            }
        }
        card().apply {
            line("In Nothing X",18,ink,true)
            line("1   Select your watch and open Dial gallery.",14)
            line("2   Open Album dial and add the saved photo from Pictures/Wristlore.",14)
            line("3   Set the clock near the top, then sync.",14)
            line("Nothing X may sync album photos to your account. Lite never connects to Bluetooth in this mode.",13,muted)
        }
    }

    private fun gallery() {
        root.row().apply {
            button("Watch faces",!useAlbum){useAlbum=false;note="";draw()}
            button("Still photos",useAlbum){useAlbum=true;note="";draw()}
        }
        if(useAlbum) { albumPanel();return }

        val names = assets.list("faces").orEmpty().filter { it.endsWith(".bin") }.map { it.removeSuffix(".bin") }
        root.line("Collection   ·   ${names.size} faces",14,muted,true)
        val rail = HorizontalScrollView(this)
        val items = LinearLayout(this)
        rail.addView(items)
        root.addView(rail,-1,-2)
        for (name in Gallery.ordered(names)) {
            val active = name == selection
            val tile = LinearLayout(this).apply {
                orientation=LinearLayout.VERTICAL
                setPadding(0,dp(9),0,dp(6))
                if(active) background=shape(Color.rgb(65,49,45))
                addView(image(name,62))
                addView(textView(Gallery.title(name),12,if(active)accent else ink,true).apply {gravity=Gravity.CENTER})
                isSelected=active
                setOnClickListener {
                    if(!busy) {
                        custom=null; edited=null; tint=null; editing=false
                        weather="Clear"; nightPreview=false; selection=name; note=""; draw()
                    }
                }
            }
            items.addView(tile,LinearLayout.LayoutParams(dp(100),-2))
            if (active) rail.post { rail.scrollTo(tile.left-(rail.width-tile.width)/2,0) }
        }
        val bytes=custom ?: edited ?: assets.open("faces/$selection.bin").use { it.readBytes() }
        val face=Features.checkWatchface(bytes) ?: return report("Face file failed validation.")
        val warning = Gallery.warning(face.name)
        card().apply {
            line(if (custom == null) Gallery.title(selection) else face.name,23,ink,true)
            if (custom == null) showFace(selection)
            if (custom == null && selection in Gallery.animated) {
                line(Gallery.detail(selection),14,ink)
                line("1 frame/s · Sample readings · Preview only",13,muted)
            }
            if (selection in Gallery.templates && custom==null) {
                button(if (editing) "Close editor" else "Make your own") { editing=!editing; draw() }
                if (editing) {
                    line("Clock color · Original picker thumbnail",13,muted)
                    strip(listOf("Original")+Gallery.colors.keys,tint?:"Original") { key ->
                        if (key=="Original") { tint=null; edited=null; draw() }
                        else work {
                            val name=selection
                            edited=withContext(Dispatchers.Default) {
                                val base=assets.open("faces/$name.bin").use { it.readBytes() }
                                ClockTemplate.paint(base,name,Gallery.colors.getValue(key))
                            }
                            tint=key
                        }
                    }
                    if (edited!=null) button("Save a copy…") {
                        exporting=bytes
                        saveFace.launch("${face.name}.bin")
                    }
                }
            }
            line("${face.name} · ${bytes.size/1024} KiB · Free slot needed",13,muted)
            if (selection in Gallery.minimal && custom == null)
                line("Live time, weekday, date, weather, temperature and steps",13,muted)
            if (selection in Gallery.templates || selection=="ClaudeSun")
                line("Live time, date, weather, sleep, steps and distance",13,muted)
            warning?.let { line(it,14,accent) }
            button(if(faces.saved==null)"Set up watch" else "Install face",true) {
                if(faces.saved==null) setup() else confirm("Install ${face.name}?",
                    (warning?.plus("\n\n") ?: "")+
                    "Keep the watch nearby. If Nothing X is connected, the upload will stop. No faces will be removed.","Install") {
                    bluetooth { send(bytes) }
                }
            }
        }
        root.button("Import .bin file"){pick.launch(arrayOf("*/*"))}
        card().apply {
            line("Connection",18,ink,true)
            line(if(faces.saved==null) "No key saved. Keep Nothing X connected. A Bluetooth check can confirm reachability, but installing a face requires your current pairing key." else "Sync in Nothing X first. Pause it only when no sync or transfer is in progress. Reopen it after the watch check or upload.",14,muted)
            button("Check shared Bluetooth link") {
                bluetooth { work { note=checkLink(applicationContext) } }
            }
            button(if(faces.saved==null) "I have the current key…" else "Pause Nothing X…"){pauseGuide()}
            if(faces.saved!=null) {
                button("Check saved watch"){bluetooth{send(null)}}
                button("Forget local key"){confirm("Remove local key?","Only this app’s saved key will be removed. The watch stays bound.","Remove"){faces.forget();draw()}}
            }
            button("Open Nothing X"){openNothing()}
        }
    }
    private fun pauseGuide() {
        val next=if(faces.saved==null) "Choose Set up watch → Existing key and verify your current key." else "Tap Check saved watch."
        confirm("Temporarily pause Nothing X?", "Only continue if you have the current pairing key. Finish syncing first, then tap Force stop in App info. Leave Bluetooth on. Never tap Unbind, Forget or Clear storage. Return to Lite. $next Reopen Nothing X when finished, even if verification fails.", "App info") {
            startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:$NOTHING")))
        }
    }
    private fun openNothing() {
        val launch=packageManager.getLaunchIntentForPackage(NOTHING)
        if(launch!=null) startActivity(launch) else report("Nothing X is unavailable.")
    }
    private fun setup()=bluetooth {
        work {
            report("Looking for nearby Pro 2 watches…")
            val devices=faces.nearby();note=""
            if(checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED) error("Allow Nearby devices.")
            AlertDialog.Builder(this).setTitle("Select your watch").setItems(devices.map { "${it.name?:"Pro 2"} · ${it.address.takeLast(5)}" }.toTypedArray()){_,n->
                val watch=devices[n]
                AlertDialog.Builder(this).setTitle("Watch access").setMessage("For a watch bound to Nothing X, use your own saved pairing key. Do not reset or unbind it. Only pair a new watch already showing its setup QR code.")
                    .setPositiveButton("Existing key"){_,_->enterKey(watch)}
                    .apply {
                        if(watch.bondState==BluetoothDevice.BOND_NONE && !faces.busy(watch))
                            setNeutralButton("New watch"){_,_->confirm("Already showing a QR code?","Use only on an unbound watch. Pairing could replace an existing connection.","Pair"){send(null,watch,pairing=true)}}
                    }
                    .setNegativeButton("Cancel",null).show()
            }.show()
        }
    }
    private fun enterKey(watch:BluetoothDevice) {
        val input=EditText(this).apply {
            hint="32 hexadecimal characters"
            inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO
        }
        AlertDialog.Builder(this).setTitle("Verify existing watch key").setView(input).setNegativeButton("Cancel",null)
            .setPositiveButton("Verify"){_,_->
                val k=runCatching{Auth.parseKey(input.text.toString())}.getOrNull()
                input.text.clear()
                if(k==null)report("Invalid key format.") else send(null,watch,k)
            }.show()
    }
    private fun send(bytes:ByteArray?,d:BluetoothDevice?=null,k:ByteArray?=null,pairing:Boolean=false)=work {
        note=withContext(Dispatchers.IO) { faces.transfer(bytes,d,k,pairing) { msg ->runOnUiThread{report(msg)} } }
    }
    private fun reports() {
        card().apply {
            line("Nothing X",22,ink,true)
            line("Read synced records through Health Connect. No Bluetooth needed.",14,muted)
            row().apply {for(n in listOf(1,0,7,30))button(when(n){0->"Yesterday";1->"Today";else->"$n days"},period==n){period=n;preview="";note="";draw()}}
            button("Preview report",true){load()}
            button("Choose health permissions"){
                if(HealthConnectClient.getSdkStatus(this@MainActivity)==HealthConnectClient.SDK_AVAILABLE) hc.launch(Reports.permissions)
                else report("Health Connect is unavailable.")
            }
            button("Open Nothing X"){openNothing()}
        }
        if(preview.isNotEmpty()) card().apply {
            line("Report preview",18,accent,true)
            line(preview,14)
            button("Share text file…",true){share()}
            button("Save a copy…"){save.launch("Wristlore-${LocalDate.now()}.txt")}
        }
        root.line(policy,13,muted)
    }
    private val save=registerForActivityResult(CreateDocument("text/plain")) { uri ->
        if(uri!=null && preview.isNotEmpty()) work {
            withContext(Dispatchers.IO){requireNotNull(contentResolver.openOutputStream(uri,"wt")).bufferedWriter().use{it.write(preview)}}
            note="Report saved."
        }
    }
    private fun load()=work {
        preview="";report("Reading Nothing X records…")
        check(HealthConnectClient.getSdkStatus(this@MainActivity)==HealthConnectClient.SDK_AVAILABLE){"Health Connect is unavailable."}
        val end=LocalDate.now().minusDays(if(period==0)1L else 0L)
        preview=Reports.read(this,end.minusDays((maxOf(1,period)-1).toLong()),end)
        note=""
    }
    private fun share() {
        val file=File(cache,"Wristlore-${System.currentTimeMillis()}.txt").apply{writeText(preview)}
        val uri=FileProvider.getUriForFile(this,"$packageName.reports",file)
        val intent=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM,uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.clipData=ClipData.newUri(contentResolver,"Health report",uri)
        startActivity(Intent.createChooser(intent,"Share health report"))
    }
}
