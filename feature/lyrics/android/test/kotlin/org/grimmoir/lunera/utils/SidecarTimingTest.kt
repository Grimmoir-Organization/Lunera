package org.grimmoir.lunera.utils

import org.junit.Assert.*
import org.junit.Test

class SidecarTimingTest {
    @Test fun skipTagsSilenceAndEmptyLines() {
        val lines = listOf("[ar:Example]", "[ti:Title]", "", "[00:12.15]", "[00:15.10]Text")
        assertEquals(4, LocalLyricsTiming.nextLine(lines, 0))
        assertNull(LocalLyricsTiming.nextLine(lines, 5))
    }

    @Test fun replaceTimestamps() {
        assertEquals("[01:02.34]Text", LocalLyricsTiming.stamp("[00:01.20][00:02.20] Text", 62340))
    }

    @Test fun titleFallbackRespectsVersion() {
        val files = LyricFileMatcher.Index(listOf("Song.lrc"))
        assertEquals(listOf("Song.lrc"), files.forTrack("001.mp3", "Song"))
        assertTrue(files.forTrack("Song (Live).flac", "Song").isEmpty())
    }

    @Test fun ambiguousNormalizedFilesRequireManualImport() {
        val files = LyricFileMatcher.Index(listOf("Song (Lyrics).lrc", "Song (Audio).lrc"))
        assertTrue(files.forTrack("Song.mp3", "Song").isEmpty())
    }

    @Test fun handleSubtitles() {
        assertEquals("[00:01.20]Text", LocalLyricsTiming.normalize("1\n00:00:01,200 --> 00:00:02,300\nText"))
        assertEquals("[00:01.20]Text", LocalLyricsTiming.normalize("WEBVTT\n\n00:01.200 --> 00:02.300\nText"))
    }
}
