package io.github.daneshselwal.wristlorelite

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore

/** Publish the original still image for Nothing X's system gallery picker. */
object Album {
    val scenes = listOf("Day", "Night")
    fun file(scene: String): String {
        require(scene in scenes)
        return "Claude$scene.jpg"
    }

    fun publish(ctx: Context, scene: String): Uri {
        val resolver = ctx.contentResolver
        val images = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val folder = Environment.DIRECTORY_PICTURES + "/Wristlore/"
        val name = file(scene)
        val bytes = ctx.assets.open("wallpapers/$name").use { it.readBytes() }
        val id=MediaStore.MediaColumns._ID
        val path=MediaStore.MediaColumns.RELATIVE_PATH
        val title=MediaStore.MediaColumns.DISPLAY_NAME
        val pending=MediaStore.MediaColumns.IS_PENDING
        resolver.query(images, arrayOf(id), "$path=? AND $title=? AND $pending=0",
            arrayOf(folder,name), null)?.use { rows ->
            while(rows.moveToNext()) {
                val uri = ContentUris.withAppendedId(images,rows.getLong(0))
                val same = resolver.openInputStream(uri)?.use { it.readNBytes(bytes.size+1).contentEquals(bytes) }
                if(same==true)return uri
            }
        }
        val values = ContentValues().apply {
            put(title,name)
            put(path,folder)
            put(MediaStore.MediaColumns.MIME_TYPE,"image/jpeg")
            put(pending,1)
        }
        val uri=checkNotNull(resolver.insert(images,values)){"Could not create the wallpaper."}
        try {
            checkNotNull(resolver.openOutputStream(uri)).use { it.write(bytes) }
            check(resolver.update(uri, ContentValues().apply{put(pending,0)},null,null)==1)
            return uri
        } catch(e:Exception) {
            runCatching { resolver.delete(uri,null,null) }
            throw e
        }
    }
}
