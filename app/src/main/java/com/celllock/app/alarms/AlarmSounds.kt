package com.celllock.app.alarms

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.SearchManager
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.view.KeyEvent
import com.celllock.app.R

/**
 * What an alarm plays. Stored on each alarm as a short string:
 *  - ""                      → the phone's alarm tone
 *  - "builtin:wind"          → bundled songs (res/raw, Opus 128 kbps)
 *  - "content://…"           → a system ringtone or a song picked from the phone
 *  - "spotify-search:<text>" → asks Spotify to play a search (e.g. "Wind Akeboshi")
 *  - "spotify-link:<url>"    → opens a Spotify track/playlist link
 */
val com.celllock.app.domain.model.TaskAlarm.sound: AlarmSound
    get() = AlarmSound(soundUri, soundTitle)

data class AlarmSound(val uri: String = "", val title: String = "") {
    val isDefault: Boolean get() = uri.isBlank()
    val isSpotify: Boolean get() = uri.startsWith(AlarmSounds.SPOTIFY_SEARCH) || uri.startsWith(AlarmSounds.SPOTIFY_LINK)

    val displayTitle: String
        get() = AlarmSounds.builtins.find { it.uri == uri }?.title
            ?: title.ifBlank { if (isDefault) "Alarma del teléfono" else "Sonido personalizado" }
}

object AlarmSounds {
    const val SPOTIFY_SEARCH = "spotify-search:"
    const val SPOTIFY_LINK = "spotify-link:"
    private const val BUILTIN = "builtin:"
    private const val SPOTIFY_PACKAGE = "com.spotify.music"

    val DEFAULT = AlarmSound("", "Alarma del teléfono")
    val WIND = AlarmSound("${BUILTIN}wind", "Wind")
    val FIGHTING_SPIRIT = AlarmSound("${BUILTIN}fighting_spirit", "The Raising Fighting Spirit")
    val builtins = listOf(WIND, FIGHTING_SPIRIT)

    private fun builtinRes(uri: String): Int? = when (uri) {
        WIND.uri -> R.raw.alarm_wind
        FIGHTING_SPIRIT.uri -> R.raw.alarm_fighting_spirit
        else -> null
    }

    /** Spotify from what the user typed: a link stays a link, anything else is a search. */
    fun spotify(input: String): AlarmSound? {
        val text = input.trim()
        if (text.isEmpty()) return null
        val isLink = text.startsWith("spotify:") || text.contains("open.spotify.com")
        return if (isLink) {
            AlarmSound("$SPOTIFY_LINK$text", "Spotify · link")
        } else {
            AlarmSound("$SPOTIFY_SEARCH$text", "Spotify · $text")
        }
    }

    /** A Uri MediaPlayer / notification channels can play; null for Spotify. */
    fun playableUri(context: Context, sound: AlarmSound): Uri? {
        if (sound.isSpotify) return null
        builtinRes(sound.uri)?.let { res ->
            return Uri.Builder()
                .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
                .authority(context.packageName)
                .appendPath(res.toString())
                .build()
        }
        if (sound.uri.isNotBlank()) return Uri.parse(sound.uri)
        return phoneAlarmUri(context)
    }

    fun phoneAlarmUri(context: Context): Uri? =
        RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

    /** Name of a picked file / ringtone, without the extension. */
    fun titleOf(context: Context, uri: Uri): String {
        val fromRingtone = runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull()
        val fromFile = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        return (fromFile ?: fromRingtone ?: "Canción").substringBeforeLast('.').trim()
    }

    /**
     * Notification channel for the fallback (no full-screen permission) path. A channel's sound
     * is fixed once created, so every sound gets its own channel.
     */
    fun channelFor(context: Context, sound: AlarmSound): String {
        if (sound.isDefault || sound.isSpotify) {
            TaskAlarmNotifier.ensureChannel(context)
            return TaskAlarmNotifier.CHANNEL_ID
        }
        val id = "live_now_alarm_" + Integer.toHexString(sound.uri.hashCode())
        val manager = context.getSystemService(NotificationManager::class.java) ?: return TaskAlarmNotifier.CHANNEL_ID
        if (manager.getNotificationChannel(id) != null) return id
        val uri = playableUri(context, sound) ?: return TaskAlarmNotifier.CHANNEL_ID
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
            // The system UI plays channel sounds; let it read files picked with the document picker.
            runCatching { context.grantUriPermission("com.android.systemui", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        manager.createNotificationChannel(
            NotificationChannel(id, "Alarma · ${sound.displayTitle}", NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.notification_channel_alarms_desc)
                setSound(
                    uri,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 600L, 400L, 600L, 400L, 600L)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        return id
    }

    /** Loops [sound] with alarm (or media, for previews) volume. Null if it can't be played. */
    fun createPlayer(context: Context, sound: AlarmSound, asAlarm: Boolean, loop: Boolean): MediaPlayer? {
        val candidates = listOfNotNull(playableUri(context, sound), phoneAlarmUri(context)).distinct()
        for (uri in candidates) {
            val player = runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(if (asAlarm) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(context, uri)
                    isLooping = loop
                    prepare()
                    start()
                }
            }.getOrNull()
            if (player != null) return player
        }
        return null
    }

    // ---------------------------------------------------------------- Spotify (experimental)

    fun isSpotifyInstalled(context: Context): Boolean =
        runCatching { context.packageManager.getPackageInfo(SPOTIFY_PACKAGE, 0); true }.getOrDefault(false)

    /**
     * Asks the Spotify app to start playing. Uses the standard "play from search" intent (what
     * voice assistants use) or opens a link. Returns false if Spotify isn't there.
     */
    fun launchSpotify(context: Context, sound: AlarmSound): Boolean {
        if (!isSpotifyInstalled(context)) return false
        val intent = when {
            sound.uri.startsWith(SPOTIFY_SEARCH) -> Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                putExtra(SearchManager.QUERY, sound.uri.removePrefix(SPOTIFY_SEARCH))
                putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            }
            sound.uri.startsWith(SPOTIFY_LINK) -> Intent(Intent.ACTION_VIEW, Uri.parse(sound.uri.removePrefix(SPOTIFY_LINK)))
            else -> return false
        }.apply {
            setPackage(SPOTIFY_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun isMusicPlaying(context: Context): Boolean =
        context.getSystemService(AudioManager::class.java)?.isMusicActive == true

    /** Pauses whatever is playing (the Spotify song) with a media key. */
    fun pauseMedia(context: Context) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE))
    }
}
