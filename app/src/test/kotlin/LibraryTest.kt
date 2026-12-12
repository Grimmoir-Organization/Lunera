package org.grimmoir.lunera

import com.convx.music.history.*
import com.convx.music.lyrics.bitchord.LrcParser
import org.junit.Assert.*
import org.junit.Test

class LibraryTest {
    val a=Song("a","primary:Music","Blue","A")
    val b=Song("b","sd:Music","Sun","B")
    val other=Song("z","private","Else")
    val lib=Library(listOf(a,b,other),setOf(a.folder,b.folder),setOf(b.folder))
    @Test fun hiddenOnlyFromAll(){
        assertEquals(listOf(a),lib.all)
        assertEquals(listOf(b),lib.folder(b.folder))
        assertEquals(b,lib.byId["b"])
        assertTrue(lib.folder(other.folder).isEmpty())
    }
    @Test fun focusEscapesFilter(){
        assertEquals(b.folder,lib.focusFolder("b",lib.all))
        assertNull(lib.focusFolder("b",lib.folder(b.folder)))
    }
    @Test fun allHiddenStillPlayable(){
        val data=lib.copy(hidden=lib.selected)
        assertTrue(data.all.isEmpty())
        assertEquals(a,data.folder(a.folder).single())
    }
    @Test fun shuffleStaysInQueue(){
        val songs=List(1000){a.copy(id=it.toString())}
        val order=songs.shuffleFrom(717)
        assertEquals(songs[717],order.first())
        assertEquals(songs.toSet(),order.toSet())
    }
    @Test fun historyFromBothFolders(){
        val day=HistoryDate(2026,12,12)
        val plays=listOf(b,a,b).mapIndexed { i,s->HistoryRecord(i.toLong(),s.id,day,i) }
        assertEquals(listOf(b,a),groupHistoryRecords(plays,day).single().records.map {lib.byId[it.songId]})
    }
    @Test fun localLyrics(){
        assertEquals(72500L,LrcParser.parse(LocalLyricsTiming.normalize("[01:12.50]Hello")).first { it.text=="Hello" }.timeMs)
    }
    @Test fun updateNeverDowngrades(){
        assertFalse(newerVersion("Create-v1.8.3",20000))
        assertFalse(newerVersion("v2.0.0",20000))
        assertFalse(newerVersion("v2.1.0-beta",20000))
        assertTrue(newerVersion("v2.0.1",20000))
    }
}
