package com.celllock.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.celllock.app.alarms.AlarmSound
import com.celllock.app.alarms.AlarmSounds
import com.celllock.app.ui.theme.Hairline
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.PaperWhite

private val SpotifyGreen = Color(0xFF1DB954)

/** "Sonido: Wind · Cambiar" row used in the alarm editors. */
@Composable
fun AlarmSoundRow(sound: AlarmSound, onChange: (AlarmSound) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(PaperSubtle)
            .clickable { picking = true }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (sound.isSpotify) Icons.Rounded.LibraryMusic else Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = if (sound.isSpotify) SpotifyGreen else InkPrimary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Sonido", style = MaterialTheme.typography.labelSmall, color = InkMuted)
            Text(
                text = sound.displayTitle,
                style = MaterialTheme.typography.titleSmall,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text("Cambiar", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
    }
    if (picking) {
        AlarmSoundPickerDialog(
            current = sound,
            onDismiss = { picking = false },
            onPick = {
                onChange(it)
                picking = false
            }
        )
    }
}

@Composable
fun AlarmSoundPickerDialog(
    current: AlarmSound,
    onDismiss: () -> Unit,
    onPick: (AlarmSound) -> Unit
) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(current) }
    var previewing by remember { mutableStateOf<String?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var spotifyText by remember {
        mutableStateOf(
            current.uri.removePrefix(AlarmSounds.SPOTIFY_SEARCH).removePrefix(AlarmSounds.SPOTIFY_LINK)
                .takeIf { current.isSpotify }.orEmpty()
        )
    }
    val spotifyInstalled = remember { AlarmSounds.isSpotifyInstalled(context) }

    fun stopPreview() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        previewing = null
    }

    fun togglePreview(sound: AlarmSound) {
        if (previewing == sound.uri) {
            stopPreview()
            return
        }
        stopPreview()
        player = AlarmSounds.createPlayer(context, sound, asAlarm = false, loop = false)
        previewing = if (player != null) sound.uri else null
        player?.setOnCompletionListener { stopPreview() }
    }

    DisposableEffect(Unit) { onDispose { stopPreview() } }

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
        if (uri != null) selected = AlarmSound(uri.toString(), AlarmSounds.titleOf(context, uri))
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            // Keep access after a reboot, the alarm plays it days from now.
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            selected = AlarmSound(uri.toString(), AlarmSounds.titleOf(context, uri))
        }
    }

    val fixed = listOf(AlarmSounds.DEFAULT) + AlarmSounds.builtins
    val custom = selected.takeIf { s -> !s.isSpotify && fixed.none { it.uri == s.uri } }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperWhite,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Sonido de la alarma", style = MaterialTheme.typography.titleLarge, color = InkPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                fixed.forEach { sound ->
                    SoundOption(
                        title = sound.displayTitle,
                        subtitle = if (sound.isDefault) "El tono de alarma de tu teléfono" else "Incluida en Live NOW",
                        icon = if (sound.isDefault) Icons.Rounded.Alarm else Icons.Rounded.MusicNote,
                        selected = selected.uri == sound.uri,
                        playing = previewing == sound.uri,
                        onSelect = { selected = sound },
                        onPreview = { togglePreview(sound) }
                    )
                }
                if (custom != null) {
                    SoundOption(
                        title = custom.displayTitle,
                        subtitle = "Elegida del teléfono",
                        icon = Icons.Rounded.LibraryMusic,
                        selected = true,
                        playing = previewing == custom.uri,
                        onSelect = {},
                        onPreview = { togglePreview(custom) }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PickerButton("Tono del sistema", Icons.Rounded.NotificationsActive, Modifier.weight(1f)) {
                        stopPreview()
                        ringtonePicker.launch(
                            Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Sonido de la alarma")
                        )
                    }
                    PickerButton("Canción del teléfono", Icons.Rounded.LibraryMusic, Modifier.weight(1f)) {
                        stopPreview()
                        filePicker.launch(arrayOf("audio/*"))
                    }
                }

                // Spotify
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SpotifyGreen.copy(alpha = 0.08f))
                        .border(
                            1.dp,
                            if (selected.isSpotify) SpotifyGreen else Color.Transparent,
                            RoundedCornerShape(16.dp)
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(SpotifyGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Spotify",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text("BETA", style = MaterialTheme.typography.labelSmall, color = SpotifyGreen)
                    }
                    OutlinedTextField(
                        value = spotifyText,
                        onValueChange = { spotifyText = it },
                        placeholder = { Text("Canción y artista, o link de Spotify") },
                        singleLine = true,
                        enabled = spotifyInstalled,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(
                        onClick = { AlarmSounds.spotify(spotifyText)?.let { selected = it } },
                        enabled = spotifyInstalled && spotifyText.isNotBlank()
                    ) {
                        Text(
                            text = if (selected.isSpotify) "✓ Usando Spotify" else "Usar esta canción",
                            color = if (spotifyInstalled) SpotifyGreen else InkMuted
                        )
                    }
                    Text(
                        text = if (spotifyInstalled) {
                            "Cuando suena, Spotify reproduce la canción con el volumen multimedia " +
                                "(la canción exacta necesita Premium). Si no arranca, suena la alarma normal."
                        } else {
                            "Instalá Spotify para usar tus canciones."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                stopPreview()
                onPick(selected)
            }) { Text("Listo", color = InkPrimary, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = {
                stopPreview()
                onDismiss()
            }) { Text("Cancelar", color = InkSecondary) }
        }
    )
}

@Composable
private fun SoundOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    playing: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) InkPrimary else PaperSubtle)
            .clickable(onClick = onSelect)
            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (selected) PaperWhite else InkSecondary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) PaperWhite else InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) PaperWhite.copy(alpha = 0.7f) else InkMuted
            )
        }
        if (selected) {
            Icon(Icons.Rounded.Check, null, tint = PaperWhite, modifier = Modifier.size(18.dp))
        }
        Box(
            modifier = Modifier
                .padding(start = 6.dp)
                .size(36.dp)
                .clip(CircleShape)
                .background(if (selected) PaperWhite.copy(alpha = 0.15f) else PaperWhite)
                .clickable(onClick = onPreview),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (playing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = if (playing) "Detener" else "Escuchar",
                tint = if (selected) PaperWhite else InkPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun PickerButton(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, Hairline, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = InkPrimary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = InkPrimary, maxLines = 2)
    }
}
