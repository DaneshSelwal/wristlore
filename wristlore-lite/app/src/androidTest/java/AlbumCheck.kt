package io.github.daneshselwal.wristlorelite

import android.app.Instrumentation
import android.app.Activity
import android.graphics.BitmapFactory
import android.os.Bundle

class AlbumCheck: Instrumentation() {
    private var linkOnly=false
    override fun onCreate(arguments:Bundle?) { super.onCreate(arguments);linkOnly=arguments?.getString("check")=="link";start() }
    override fun onStart() {
        val result=Bundle()
        try {
            if(linkOnly) result.putString("link",kotlinx.coroutines.runBlocking { checkLink(targetContext) })
            else for (scene in Album.scenes) {
                val uri=Album.publish(targetContext,scene)
                check(uri==Album.publish(targetContext,scene))
                val data=targetContext.contentResolver.openInputStream(uri)!!.use{it.readBytes()}
                val original=targetContext.assets.open("wallpapers/"+Album.file(scene)).use{it.readBytes()}
                check(data.contentEquals(original))
                val bmp=BitmapFactory.decodeByteArray(data,0,data.size)
                check(bmp.width==466 && bmp.height==466)
                result.putString(scene,"Verified 466x466 original in MediaStore")
            }
            finish(Activity.RESULT_OK,result)
        }catch(e:Exception){result.putString("failure",e.toString());finish(Activity.RESULT_CANCELED,result)}
    }
}
