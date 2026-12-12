package org.grimmoir.lunera

import org.grimmoir.lunera.ui.screens.search.*
import com.convx.music.playback.ShuffleOrderPolicy

data class Song(val id:String, val folder:String, val title:String, val artist:String="", val album:String="",
                val duration:Long=0, val file:String="", val added:Long=0, val modified:Long=0)
data class Library(val songs:List<Song>, val selected:Set<String>, val hidden:Set<String>) {
    val folders = songs.groupBy { it.folder }.toSortedMap()
    val scanned = songs.filter { it.folder in selected }
    val all = scanned.filterNot { it.folder in hidden }
    val byId = scanned.associateBy { it.id }
    fun folder(key:String) = if(key in selected) folders[key].orEmpty() else emptyList()
    fun focusFolder(id:String, visible:List<Song>):String? =
        if(visible.any { it.id==id }) null else byId[id]?.folder
}
fun List<Song>.search(query:String):List<Song> {
    val terms = localSongSearchTerms(query)
    if(terms.isEmpty()) return this
    return filter { matchesLocalSongSearch(terms,it.title,listOf(it.artist,it.file),it.album) }
}
fun List<Song>.shuffleFrom(index:Int) =
    ShuffleOrderPolicy.create(index,size,size,false).map { this[it] }
fun newerVersion(tag:String,current:Int):Boolean {
    val v = Regex("""(?:Create-)?v?(\d{1,2})\.(\d{1,2})\.(\d{1,2})""",RegexOption.IGNORE_CASE).matchEntire(tag) ?: return false
    return v.groupValues.drop(1).fold(0){ code, n -> code*100+n.toInt() } > current
}
