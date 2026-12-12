/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.utils

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Groups on-device audio by the folder it lives in.
 *
 * The song table has no path column (an old migration dropped `localPath`), so
 * folders are read straight from MediaStore instead of the database. Song ids
 * are built exactly the way [LocalAudioScanner] builds them — the content URI —
 * so a folder's ids can be handed to `songsByIds` to get the scanned rows back.
 */
object LocalFolderIndex {

    val pathColumn: String
        get() = if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA

    fun folderPathOf(raw: String): String {
        val dir = if (Build.VERSION.SDK_INT >= 29) raw else raw.substringBeforeLast('/', "")
        return dir.trim('/').ifBlank { "(root)" }
    }

    // One pass per volume. Keep the volume in the folder ID so SD and internal storage never mix.
    suspend fun load(context: Context) = withContext(Dispatchers.IO) {
        val collections = if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.getExternalVolumeNames(context).map { MediaStore.Audio.Media.getContentUri(it) }
        } else listOf(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
        val projection = arrayOf("_id", pathColumn, "title","artist","album","duration","_display_name","date_added","date_modified")
        val songs = ArrayList<org.grimmoir.lunera.Song>()
        collections.forEach { collection ->
            context.contentResolver.query(collection, projection, "duration > 0", null, null)?.use { c ->
                while (c.moveToNext()) {
                    val path = folderPathOf(c.getString(1) ?: continue)
                    val id = ContentUris.withAppendedId(collection, c.getLong(0)).toString()
                    val file = c.getString(6).orEmpty()
                    songs += org.grimmoir.lunera.Song(id, collection.pathSegments.first() + ":" + path,
                        c.getString(2).orEmpty().ifBlank { file.substringBeforeLast('.') },
                        c.getString(3)?.takeUnless { it == "<unknown>" } ?: "Unknown artist",
                        c.getString(4).orEmpty(), c.getLong(5), file, c.getLong(7), c.getLong(8))
                }
            }
        }
        songs.sortedBy { it.title.lowercase() }
    }
}
