package com.celllock.app

import com.celllock.app.alarms.AlarmSound
import com.celllock.app.alarms.AlarmSounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmSoundTest {

    @Test
    fun `built-in songs keep their short names`() {
        assertEquals("Wind", AlarmSounds.WIND.displayTitle)
        assertEquals("The Raising Fighting Spirit", AlarmSounds.FIGHTING_SPIRIT.displayTitle)
        assertEquals("Alarma del teléfono", AlarmSound().displayTitle)
        assertTrue(AlarmSound().isDefault)
    }

    @Test
    fun `spotify input becomes a search or a link`() {
        val search = AlarmSounds.spotify("  Wind Akeboshi ")!!
        assertTrue(search.isSpotify)
        assertEquals("spotify-search:Wind Akeboshi", search.uri)
        assertEquals("Spotify · Wind Akeboshi", search.displayTitle)

        val link = AlarmSounds.spotify("https://open.spotify.com/track/abc123")!!
        assertTrue(link.isSpotify)
        assertTrue(link.uri.startsWith(AlarmSounds.SPOTIFY_LINK))

        assertNull(AlarmSounds.spotify("   "))
        assertFalse(AlarmSounds.WIND.isSpotify)
    }

    @Test
    fun `picked files show their stored title`() {
        assertEquals("Mi canción", AlarmSound("content://media/1", "Mi canción").displayTitle)
        assertEquals("Sonido personalizado", AlarmSound("content://media/1", "").displayTitle)
    }
}
