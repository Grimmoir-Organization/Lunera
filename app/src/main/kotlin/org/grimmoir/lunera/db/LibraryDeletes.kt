/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package org.grimmoir.lunera.db
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.room.Delete
import androidx.room.Query
import org.grimmoir.lunera.db.entities.AlbumArtistMap
import org.grimmoir.lunera.db.entities.AlbumEntity
import org.grimmoir.lunera.db.entities.ArtistEntity
import org.grimmoir.lunera.db.entities.Event
import org.grimmoir.lunera.db.entities.LyricsEntity
import org.grimmoir.lunera.db.entities.PlaylistEntity
import org.grimmoir.lunera.db.entities.PlaylistSongMap
import org.grimmoir.lunera.db.entities.SearchHistory
import org.grimmoir.lunera.db.entities.SongArtistMap
import org.grimmoir.lunera.db.entities.SongEntity

interface LibraryDeletes {
    @Delete
    fun delete(song: SongEntity)

    @Delete
    fun delete(songArtistMap: SongArtistMap)

    @Delete
    fun delete(artist: ArtistEntity)

    @Delete
    fun delete(album: AlbumEntity)

    @Delete
    fun delete(albumArtistMap: AlbumArtistMap)

    @Delete
    fun delete(playlist: PlaylistEntity)

    @Delete
    fun delete(playlistSongMap: PlaylistSongMap)

    @Query("DELETE FROM playlist WHERE browseId = :browseId")
    fun deletePlaylistById(browseId: String)

    @Delete
    fun delete(lyrics: LyricsEntity)

    @Delete
    fun delete(searchHistory: SearchHistory)

    @Delete
    fun delete(event: Event)
}
