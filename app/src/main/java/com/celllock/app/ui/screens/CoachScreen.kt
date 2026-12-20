package com.celllock.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.celllock.app.ui.components.CellLockMascot
import com.celllock.app.ui.components.SpeechText
import com.celllock.app.ui.components.rememberMascotSpeech
import com.celllock.app.ui.components.HairlineDivider
import com.celllock.app.ui.components.SlashTag
import com.celllock.app.ui.theme.BrandVermilion
import com.celllock.app.ui.theme.HairlineStrong
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.StatusErrorRed
import com.celllock.app.ui.theme.StatusLiveGreen
import com.celllock.app.ui.viewmodel.CoachViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoachScreen(
    viewModel: CoachViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var inputText by remember { mutableStateOf("") }
    var apiKeyDraft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    // The newest coach reply is "spoken" live (typewriter + babble voice + moving mouth).
    val latestBotMessage = uiState.messages.lastOrNull { !it.isUser }
    val speech = rememberMascotSpeech(latestBotMessage?.text.orEmpty())

    val quickPrompts = listOf(
        "¿Cómo vengo hoy?",
        "Analizá mi peso y masa muscular",
        "¿Qué app me está robando más tiempo?",
        "Dame un plan simple para mañana"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite)
            .imePadding()
    ) {
        // Mascot header strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CellLockMascot(
                mood = uiState.currentMood,
                size = 92.dp,
                talking = speech.isTalking,
                modifier = Modifier.clickable { speech.skip() }
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = uiState.config.mascotName.ifBlank { "Meek" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = InkPrimary
                    )
                    SlashTag(
                        text = if (uiState.hasApiKey) "/MISTRAL" else "/OFFLINE",
                        color = if (uiState.hasApiKey) StatusLiveGreen else InkMuted
                    )
                }
                Text(
                    text = uiState.config.modelId,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = InkMuted
                )
            }

            if (uiState.messages.isNotEmpty()) {
                IconButton(
                    onClick = viewModel::clearChat,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = "Limpiar chat",
                        tint = InkMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(PaperSubtle)
                    .clickable(enabled = !uiState.isThinking) { viewModel.requestFreshAnalysis() }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = BrandVermilion,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Analizar",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkPrimary
                )
            }
        }

        HairlineDivider()

        // Inline Mistral API Key quick setup if not configured yet
        if (!uiState.hasApiKey) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PaperSubtle)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Conectá tu API key de Mistral (usa ${uiState.config.modelId})",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        placeholder = { Text("Pegá tu Mistral API key") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = InkPrimary,
                            unfocusedBorderColor = HairlineStrong,
                            focusedContainerColor = PaperWhite,
                            unfocusedContainerColor = PaperWhite
                        )
                    )
                    Button(
                        onClick = {
                            viewModel.saveQuickApiKey(apiKeyDraft)
                            apiKeyDraft = ""
                        },
                        enabled = apiKeyDraft.trim().length >= 8,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = InkPrimary,
                            contentColor = PaperWhite
                        )
                    ) {
                        Text("Guardar")
                    }
                }
            }
            HairlineDivider()
        }

        uiState.errorMessage?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = StatusErrorRed,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            )
            HairlineDivider()
        }

        // Chat feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (uiState.messages.isEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Preguntame sobre tu peso, masa muscular, tiempo en apps o tareas de hoy. Tengo acceso a todos tus registros locales.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            quickPrompts.forEach { prompt ->
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = InkPrimary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(PaperSubtle)
                                        .clickable(enabled = !uiState.isThinking) {
                                            viewModel.sendQuestion(prompt)
                                        }
                                        .padding(horizontal = 11.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                items(uiState.messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (msg.isUser) InkPrimary else PaperSubtle)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            if (!msg.isUser && msg.id == latestBotMessage?.id) {
                                SpeechText(
                                    speech = speech,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkPrimary,
                                    modifier = Modifier.clickable { speech.skip() }
                                )
                            } else {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (msg.isUser) PaperWhite else InkPrimary
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.isThinking) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = InkPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Analizando tus datos con ${uiState.config.modelId}...",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted
                        )
                    }
                }
            }
        }

        HairlineDivider()

        // Clean bottom prompt bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PaperSubtle)
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                if (inputText.isEmpty()) {
                    Text(
                        text = "Preguntale a ${uiState.config.mascotName.ifBlank { "Meek" }}...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted
                    )
                }
                BasicTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    maxLines = 3,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                    cursorBrush = SolidColor(InkPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val toSend = inputText
                    inputText = ""
                    viewModel.sendQuestion(toSend)
                },
                enabled = inputText.trim().isNotEmpty() && !uiState.isThinking,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (inputText.trim().isNotEmpty() && !uiState.isThinking) InkPrimary else PaperSubtle)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Enviar",
                    tint = if (inputText.trim().isNotEmpty() && !uiState.isThinking) PaperWhite else InkMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
