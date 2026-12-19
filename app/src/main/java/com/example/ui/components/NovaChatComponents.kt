package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.domain.ChatArtifact
import com.example.domain.ChatArtifactKind
import com.example.domain.ChatMessageDoc
import com.example.domain.GenerationProgressState
import com.example.domain.GenerationTaskKind
import com.example.domain.NovaAiMode
import com.example.domain.SearchSource
import com.example.file_analysis.MarkdownBlock
import com.example.file_analysis.MarkdownTableParser
import com.example.file_analysis.MediaFileProcessor
import com.example.screen_analysis.ScreenShareService
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.LocalNovaAccents
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.VelvetCrimson
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

@Composable
fun EditorialChatMessageItem(
    msg: ChatMessageDoc,
    voiceDisplayName: String,
    isLastModelMessage: Boolean,
    isSpeakingThis: Boolean,
    onSpeak: () -> Unit,
    onRegenerate: () -> Unit,
    onEditPrompt: ((String) -> Unit)? = null,
    onEditAndRegenerate: ((String) -> Unit)? = null,
    onExportMessage: ((ChatArtifactKind) -> Unit)? = null,
    onExportTable: ((MarkdownBlock.Table, ChatArtifactKind) -> Unit)? = null,
    onOpenArtifact: ((ChatArtifact) -> Unit)? = null,
    onShareArtifact: ((ChatArtifact) -> Unit)? = null,
    onSaveArtifact: ((ChatArtifact) -> Unit)? = null,
    onEditImageArtifact: ((ChatArtifact) -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val accents = LocalNovaAccents.current
    val isModel = msg.role == "model"
    var copied by remember(msg.id, msg.text) { mutableStateOf(false) }
    var showEditDialog by remember(msg.id) { mutableStateOf(false) }
    var draftEditedText by remember(msg.id, msg.text) { mutableStateOf(msg.text) }

    if (!isModel) {
        // User message bubble aligned at start (right in RTL) with Apple Liquid Glass rim & sheen
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, liquidGlassBorderBrush()),
                shadowElevation = 0.dp,
                modifier = Modifier.size(34.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(crystalFillBrush())
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                modifier = Modifier.widthIn(max = 304.dp),
                horizontalAlignment = Alignment.Start
            ) {
                val userBubbleShape = RoundedCornerShape(
                    topStart = 8.dp,
                    topEnd = 24.dp,
                    bottomStart = 24.dp,
                    bottomEnd = 24.dp
                )
                Surface(
                    shape = userBubbleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.15.dp, liquidGlassBorderBrush(accents.orbPrimary.copy(alpha = 0.65f))),
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .clip(userBubbleShape)
                            .background(crystalFillBrush(elevated = true, accentTint = accents.orbPrimary))
                            .padding(horizontal = 15.dp, vertical = 11.dp)
                    ) {
                        if (!msg.attachmentSummary.isNullOrBlank()) {
                            Text(
                                text = "مرفق: ${msg.attachmentSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyCyan
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        AnimatedContent(
                            targetState = msg.modality == "VOICE_TRANSCRIBING",
                            transitionSpec = {
                                fadeIn(tween(260)) togetherWith fadeOut(tween(180))
                            },
                            label = "user_voice_to_text"
                        ) { transcribing ->
                            if (transcribing) {
                                VoiceTranscribingBubbleContent()
                            } else if (msg.text.isNotBlank()) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (msg.artifacts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            ChatArtifactsSection(
                                artifacts = msg.artifacts,
                                onOpenArtifact = onOpenArtifact,
                                onShareArtifact = onShareArtifact,
                                onSaveArtifact = onSaveArtifact,
                                onEditImageArtifact = onEditImageArtifact
                            )
                        }
                    }
                }
                if ((onEditAndRegenerate != null || onEditPrompt != null) && msg.text.isNotBlank() && msg.artifacts.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (onEditAndRegenerate != null) {
                                    draftEditedText = msg.text
                                    showEditDialog = true
                                } else {
                                    onEditPrompt?.invoke(msg.text)
                                }
                            },
                            modifier = Modifier.testTag("user_msg_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "تعديل وإعادة التوليد",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(msg.text))
                                copied = true
                            }
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                contentDescription = "نسخ رسالتك",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }

        if (showEditDialog && onEditAndRegenerate != null) {
            AlertDialog(
                onDismissRequest = { showEditDialog = false },
                title = { Text("تعديل السؤال وإعادة التوليد", fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = draftEditedText,
                        onValueChange = { draftEditedText = it },
                        label = { Text("نص السؤال") },
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_question_input")
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val updated = draftEditedText.trim()
                            if (updated.isNotBlank()) {
                                showEditDialog = false
                                onEditAndRegenerate(updated)
                            }
                        },
                        enabled = draftEditedText.isNotBlank(),
                        modifier = Modifier.testTag("confirm_edit_regenerate_button")
                    ) {
                        Text("إعادة التوليد")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEditDialog = false }) { Text("إلغاء") }
                }
            )
        }
    } else {
        // Full-width ChatGPT / Gemini-style NOVA response across the entire chat page
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NovaAvatarBadge(size = 28.dp)
                Text(
                    text = "NOVA",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "• $voiceDisplayName",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (msg.modality == "VOICE" || msg.modality == "PROACTIVE") {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, liquidGlassBorderBrush()),
                        shadowElevation = 0.dp
                    ) {
                        Text(
                            text = if (msg.modality == "VOICE") "صوتي" else "مبادرة",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            MarkdownFormattedText(
                text = msg.text,
                modifier = Modifier.fillMaxWidth(),
                onExportTable = onExportTable
            )

            if (msg.artifacts.isNotEmpty()) {
                ChatArtifactsSection(
                    artifacts = msg.artifacts,
                    onOpenArtifact = onOpenArtifact,
                    onShareArtifact = onShareArtifact,
                    onSaveArtifact = onSaveArtifact,
                    onEditImageArtifact = onEditImageArtifact
                )
            }

            val hasTable = remember(msg.text) {
                MarkdownTableParser.extractAllTables(msg.text).isNotEmpty()
            }
            val isExportable = msg.id != "streaming" &&
                onExportMessage != null &&
                (msg.text.length >= 220 || hasTable)

            // Clean ChatGPT/Gemini action row below response
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(msg.text))
                        copied = true
                    }
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                        contentDescription = "نسخ الرد",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }

                IconButton(onClick = onSpeak) {
                    if (isSpeakingThis) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "استماع بصوت NOVA",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, msg.text)
                        }
                        context.startActivity(Intent.createChooser(intent, "مشاركة رد NOVA"))
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "مشاركة",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (isLastModelMessage) {
                    IconButton(onClick = onRegenerate) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "إعادة التوليد",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                if (isExportable && onExportMessage != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    CompactExportPill(
                        label = "PDF",
                        tint = CoralError,
                        onClick = { onExportMessage(ChatArtifactKind.PDF) }
                    )
                    if (hasTable) {
                        CompactExportPill(
                            label = "Excel",
                            tint = EmeraldLive,
                            onClick = { onExportMessage(ChatArtifactKind.CSV) }
                        )
                    }
                    CompactExportPill(
                        label = "Word",
                        tint = MaterialTheme.colorScheme.tertiary,
                        onClick = { onExportMessage(ChatArtifactKind.DOC) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactExportPill(
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
        modifier = Modifier.minimumInteractiveComponentSize(),
        onClick = onClick
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = tint,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ChatArtifactsSection(
    artifacts: List<ChatArtifact>,
    onOpenArtifact: ((ChatArtifact) -> Unit)?,
    onShareArtifact: ((ChatArtifact) -> Unit)?,
    onSaveArtifact: ((ChatArtifact) -> Unit)?,
    onEditImageArtifact: ((ChatArtifact) -> Unit)?
) {
    val accents = LocalNovaAccents.current
    var previewImageArtifact by remember { mutableStateOf<ChatArtifact?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        artifacts.forEach { artifact ->
            if (artifact.kind == ChatArtifactKind.IMAGE) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    elevated = true,
                    accentBorder = accents.orbPrimary.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        AsyncImage(
                            model = File(artifact.filePath),
                            contentDescription = artifact.fileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { previewImageArtifact = artifact }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (onEditImageArtifact != null) {
                                ArtifactActionChip(
                                    icon = Icons.Filled.AutoFixHigh,
                                    label = "تعديل الصورة",
                                    accent = MaterialTheme.colorScheme.primary,
                                    onClick = { onEditImageArtifact(artifact) }
                                )
                            }
                            if (onSaveArtifact != null) {
                                ArtifactActionChip(
                                    icon = Icons.Filled.Download,
                                    label = "حفظ",
                                    accent = EmeraldLive,
                                    onClick = { onSaveArtifact(artifact) }
                                )
                            }
                            if (onShareArtifact != null) {
                                ArtifactActionChip(
                                    icon = Icons.Filled.Share,
                                    label = "مشاركة",
                                    accent = SkyCyan,
                                    onClick = { onShareArtifact(artifact) }
                                )
                            }
                        }
                    }
                }
            } else if (artifact.kind == ChatArtifactKind.AUDIO) {
                AudioArtifactCard(
                    artifact = artifact,
                    onSaveArtifact = onSaveArtifact,
                    onShareArtifact = onShareArtifact
                )
            } else {
                val (badgeColor, iconVec) = when (artifact.kind) {
                    ChatArtifactKind.PDF -> CoralError to Icons.Filled.PictureAsPdf
                    ChatArtifactKind.CSV -> EmeraldLive to Icons.Filled.TableChart
                    ChatArtifactKind.DOC -> SkyCyan to Icons.Filled.Description
                    else -> MaterialTheme.colorScheme.primary to Icons.Filled.AttachFile
                }
                val sizeLabel = when {
                    artifact.sizeBytes >= 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f MB", artifact.sizeBytes / (1024f * 1024f))
                    artifact.sizeBytes >= 1024 -> "${(artifact.sizeBytes / 1024).coerceAtLeast(1)} KB"
                    else -> "${artifact.sizeBytes} B"
                }

                LiquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    elevated = true,
                    accentBorder = badgeColor.copy(alpha = 0.52f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onOpenArtifact?.invoke(artifact) }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = badgeColor.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = iconVec,
                                        contentDescription = artifact.kind.badgeLabel,
                                        tint = badgeColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = artifact.fileName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${artifact.kind.badgeLabel} • $sizeLabel${if (artifact.previewNote.isNotBlank()) " • ${artifact.previewNote}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (onOpenArtifact != null) {
                                ArtifactActionChip(
                                    icon = Icons.Filled.OpenInNew,
                                    label = "فتح",
                                    accent = MaterialTheme.colorScheme.primary,
                                    onClick = { onOpenArtifact(artifact) }
                                )
                            }
                            if (onSaveArtifact != null) {
                                ArtifactActionChip(
                                    icon = Icons.Filled.Download,
                                    label = "حفظ بالتنزيلات",
                                    accent = EmeraldLive,
                                    onClick = { onSaveArtifact(artifact) }
                                )
                            }
                            if (onShareArtifact != null) {
                                ArtifactActionChip(
                                    icon = Icons.Filled.Share,
                                    label = "إرسال / مشاركة",
                                    accent = SkyCyan,
                                    onClick = { onShareArtifact(artifact) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    previewImageArtifact?.let { imgArt ->
        Dialog(
            onDismissRequest = { previewImageArtifact = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, accents.glassBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = imgArt.fileName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = { previewImageArtifact = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "إغلاق المعاينة")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    AsyncImage(
                        model = File(imgArt.filePath),
                        contentDescription = imgArt.fileName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        if (onEditImageArtifact != null) {
                            ArtifactActionChip(
                                icon = Icons.Filled.AutoFixHigh,
                                label = "تعديل",
                                accent = MaterialTheme.colorScheme.primary,
                                onClick = {
                                    previewImageArtifact = null
                                    onEditImageArtifact(imgArt)
                                }
                            )
                        }
                        if (onSaveArtifact != null) {
                            ArtifactActionChip(
                                icon = Icons.Filled.Download,
                                label = "حفظ",
                                accent = EmeraldLive,
                                onClick = { onSaveArtifact(imgArt) }
                            )
                        }
                        if (onShareArtifact != null) {
                            ArtifactActionChip(
                                icon = Icons.Filled.Share,
                                label = "مشاركة",
                                accent = SkyCyan,
                                onClick = { onShareArtifact(imgArt) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtifactActionChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.minimumInteractiveComponentSize(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun GeneratingMediaIndicatorCard(
    progressState: GenerationProgressState? = null,
    modifier: Modifier = Modifier
) {
    NovaGenerationProgressCard(
        state = progressState ?: GenerationProgressState(kind = GenerationTaskKind.IMAGE),
        modifier = modifier
    )
}

@Composable
private fun AudioArtifactCard(
    artifact: ChatArtifact,
    onSaveArtifact: ((ChatArtifact) -> Unit)?,
    onShareArtifact: ((ChatArtifact) -> Unit)?
) {
    val accents = LocalNovaAccents.current
    var isPlaying by remember(artifact.id) { mutableStateOf(false) }
    var progress by remember(artifact.id) { mutableFloatStateOf(0f) }
    val playerHolder = remember(artifact.id) { arrayOfNulls<MediaPlayer>(1) }

    DisposableEffect(artifact.id) {
        onDispose {
            runCatching {
                playerHolder[0]?.stop()
                playerHolder[0]?.release()
            }
            playerHolder[0] = null
        }
    }

    LaunchedEffect(isPlaying, artifact.id) {
        while (isPlaying) {
            val mp = playerHolder[0]
            if (mp != null && runCatching { mp.isPlaying }.getOrDefault(false)) {
                val dur = runCatching { mp.duration }.getOrDefault(1).coerceAtLeast(1)
                val cur = runCatching { mp.currentPosition }.getOrDefault(0)
                progress = (cur.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            }
            delay(120L)
        }
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        elevated = true,
        accentBorder = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledIconButton(
                    onClick = {
                        val file = File(artifact.filePath)
                        if (!file.exists()) return@FilledIconButton
                        if (isPlaying) {
                            runCatching { playerHolder[0]?.pause() }
                            isPlaying = false
                        } else {
                            val existing = playerHolder[0]
                            if (existing != null) {
                                runCatching { existing.start() }
                                isPlaying = true
                            } else {
                                val mp = MediaPlayer().apply {
                                    setDataSource(file.absolutePath)
                                    setOnCompletionListener {
                                        isPlaying = false
                                        progress = 0f
                                        runCatching { seekTo(0) }
                                    }
                                    prepare()
                                    start()
                                }
                                playerHolder[0] = mp
                                isPlaying = true
                            }
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = SkyCyan.copy(alpha = 0.24f),
                        contentColor = SkyCyan
                    )
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل التسجيل الصوتي"
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تسجيل صوتي",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = artifact.previewNote.ifBlank { "00:01" },
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50)),
                        color = SkyCyan,
                        trackColor = Color.White.copy(alpha = 0.14f)
                    )
                }
            }
            if (onSaveArtifact != null || onShareArtifact != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (onSaveArtifact != null) {
                        ArtifactActionChip(
                            icon = Icons.Filled.Download,
                            label = "حفظ",
                            accent = EmeraldLive,
                            onClick = { onSaveArtifact(artifact) }
                        )
                    }
                    if (onShareArtifact != null) {
                        ArtifactActionChip(
                            icon = Icons.Filled.Share,
                            label = "مشاركة",
                            accent = SkyCyan,
                            onClick = { onShareArtifact(artifact) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SearchSourcesRow(sources: List<SearchSource>) {
    val context = LocalContext.current
    if (sources.isEmpty()) return
    val linkTint = MaterialTheme.colorScheme.tertiary

    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        elevated = true,
        accentBorder = linkTint.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Public,
                    contentDescription = null,
                    tint = linkTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "مصادر البحث المباشر (${sources.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = linkTint
                )
            }

            sources.forEach { src ->
                val itemShape = RoundedCornerShape(14.dp)
                Surface(
                    shape = itemShape,
                    color = Color.Transparent,
                    border = BorderStroke(0.9.dp, liquidGlassBorderBrush(linkTint.copy(alpha = 0.35f))),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(itemShape)
                        .clickable {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(src.url)))
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(itemShape)
                            .background(crystalFillBrush(elevated = false, accentTint = linkTint))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = src.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = src.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = linkTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.OpenInNew,
                            contentDescription = "فتح المصدر",
                            tint = linkTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AiModeSelectorBar(
    selectedMode: NovaAiMode,
    onSelectMode: (NovaAiMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalNovaAccents.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NovaAiMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val (iconVec, tintColor) = when (mode) {
                NovaAiMode.AUTO -> Icons.Filled.Bolt to MaterialTheme.colorScheme.primary
                NovaAiMode.PRO_THINKING -> Icons.Filled.Psychology to accents.orbPrimary
                NovaAiMode.WEB_SEARCH -> Icons.Filled.Public to MaterialTheme.colorScheme.tertiary
                NovaAiMode.CODING -> Icons.Filled.Code to EmeraldLive
                NovaAiMode.STUDY -> Icons.Filled.School to Color(0xFFD97706)
            }
            val pillShape = RoundedCornerShape(50)
            Surface(
                shape = pillShape,
                color = Color.Transparent,
                border = BorderStroke(
                    width = if (selected) 1.35.dp else 1.dp,
                    brush = liquidGlassBorderBrush(if (selected) tintColor else null)
                ),
                shadowElevation = 0.dp,
                onClick = { onSelectMode(mode) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("ai_mode_chip_${mode.apiKey.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(
                            crystalFillBrush(
                                elevated = selected,
                                accentTint = if (selected) tintColor else null
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = iconVec,
                        contentDescription = mode.labelAr,
                        tint = if (selected) tintColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = mode.labelAr,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun FollowUpSuggestionsRow(
    suggestions: List<String>,
    onSelectSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (suggestions.isEmpty()) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = "متابعات مقترحة",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            suggestions.forEach { item ->
                val chipShape = RoundedCornerShape(50)
                Surface(
                    shape = chipShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, liquidGlassBorderBrush(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))),
                    shadowElevation = 0.dp,
                    onClick = { onSelectSuggestion(item) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Row(
                        modifier = Modifier
                            .clip(chipShape)
                            .background(crystalFillBrush(elevated = false, accentTint = MaterialTheme.colorScheme.primary))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = item,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloatingChatComposer(
    inputText: String,
    onInputChange: (String) -> Unit,
    pendingImages: List<Bitmap>,
    pendingAttachmentLabel: String?,
    isLiveActive: Boolean,
    isScreenSharing: Boolean,
    onClearAttachments: () -> Unit,
    onSend: () -> Unit,
    onOpenVoiceMode: () -> Unit,
    onAttachMediaUri: (Uri) -> Unit,
    onAttachScreenFrame: () -> Unit,
    onStopScreenShare: () -> Unit,
    onQuickPromptTemplate: ((String) -> Unit)? = null,
    isRecordingVoice: Boolean = false,
    recordingDurationMs: Long = 0L,
    recordingAmplitude: Float = 0f,
    isTranscribingVoice: Boolean = false,
    onStartVoiceRecording: (() -> Unit)? = null,
    onCancelVoiceRecording: (() -> Unit)? = null,
    onTranscribeVoiceRecording: (() -> Unit)? = null,
    onSendVoiceNoteRecording: (() -> Unit)? = null,
    isGenerating: Boolean = false,
    onStopGeneration: (() -> Unit)? = null,
    applyBottomInsets: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accents = LocalNovaAccents.current
    var showAttachSheet by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) onAttachMediaUri(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = MediaFileProcessor.createTempCameraUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onAttachMediaUri(uri) }

    val docPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onAttachMediaUri(uri) }

    val screenShareLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            ScreenShareService.start(context, result.resultCode, result.data!!)
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onOpenVoiceMode()
    }

    val recordMicLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartVoiceRecording?.invoke()
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val containerMod = if (applyBottomInsets) {
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    } else {
        modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
    }

    Column(modifier = containerMod) {
        if (pendingImages.isNotEmpty() || pendingAttachmentLabel != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pendingImages.forEach { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "صورة مرفقة",
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
                if (pendingAttachmentLabel != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = accents.glassSurface,
                        border = BorderStroke(1.dp, accents.glassBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(pendingAttachmentLabel, style = MaterialTheme.typography.labelLarge)
                            IconButton(
                                onClick = onClearAttachments,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "إزالة المرفق", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // Crystalline Prism Pill Composer with Voice Note Recorder (Zero muddy elevation shadow)
        val composerShape = RoundedCornerShape(30.dp)
        Surface(
            shape = composerShape,
            color = Color.Transparent,
            border = BorderStroke(
                width = 1.25.dp,
                brush = liquidGlassBorderBrush(if (isRecordingVoice) CoralError.copy(alpha = 0.8f) else accents.orbPrimary.copy(alpha = 0.65f))
            ),
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(composerShape)
                    .background(
                        crystalFillBrush(
                            elevated = true,
                            accentTint = if (isRecordingVoice) CoralError else accents.orbPrimary
                        )
                    )
            ) {
                when {
                    isRecordingVoice -> {
                        val totalSec = (recordingDurationMs / 1000L).coerceAtLeast(0L)
                        val timeText = String.format(Locale.US, "%02d:%02d", totalSec / 60L, totalSec % 60L)
                        val smoothAmp by animateFloatAsState(targetValue = recordingAmplitude, label = "voice_amp")

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = { onCancelVoiceRecording?.invoke() },
                                modifier = Modifier.testTag("voice_record_cancel_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "إلغاء التسجيل",
                                    tint = CoralError
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(CoralError)
                            )
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = CoralError
                            )

                            // Animated acoustic level bars
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(26.dp)
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                val multipliers = listOf(0.45f, 0.78f, 1.0f, 0.65f, 0.92f, 0.55f, 0.85f, 0.50f)
                                multipliers.forEach { mult ->
                                    val barHeight = (6f + (smoothAmp * 18f * mult)).dp
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(barHeight)
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                Brush.verticalGradient(listOf(SkyCyan, LavenderGlow))
                                            )
                                    )
                                }
                            }

                            if (onTranscribeVoiceRecording != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = SkyCyan.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.45f)),
                                    onClick = onTranscribeVoiceRecording,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("voice_record_transcribe_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.TextFields,
                                            contentDescription = "تفريغ نصي",
                                            tint = SkyCyan,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "نص",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = SkyCyan
                                        )
                                    }
                                }
                            }

                            if (onSendVoiceNoteRecording != null) {
                                FilledIconButton(
                                    onClick = onSendVoiceNoteRecording,
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = Color.Transparent,
                                        contentColor = Color.White
                                    ),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(accents.buttonGradientStart, accents.buttonGradientEnd)
                                            )
                                        )
                                        .testTag("voice_record_send_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowUpward,
                                        contentDescription = "إرسال التسجيل الصوتي لـ NOVA",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    isTranscribingVoice -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.2.dp,
                                color = SkyCyan
                            )
                            Text(
                                text = "جارٍ تفريغ التسجيل الصوتي إلى نص بدقة...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { showAttachSheet = true },
                                modifier = Modifier.testTag("chat_attach_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "إرفاق صورة أو ملف أو شاشة",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            TextField(
                                value = inputText,
                                onValueChange = onInputChange,
                                placeholder = {
                                    Text(
                                        text = "اسأل NOVA أي شيء أو سجّل صوتك...",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                maxLines = 5,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_input_field")
                            )

                            if (onStartVoiceRecording != null) {
                                IconButton(
                                    onClick = {
                                        val hasMic = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasMic) onStartVoiceRecording()
                                        else recordMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    modifier = Modifier.testTag("composer_mic_record_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Mic,
                                        contentDescription = "تسجيل رسالة صوتية",
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }

                            val hasPayload = inputText.isNotBlank() || pendingImages.isNotEmpty() || pendingAttachmentLabel != null

                            if (isGenerating && onStopGeneration != null) {
                                FilledIconButton(
                                    onClick = onStopGeneration,
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = CoralError,
                                        contentColor = Color.White
                                    ),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("chat_stop_generation_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Stop,
                                        contentDescription = "إيقاف التوليد",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (hasPayload) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                            }

                            if (hasPayload) {
                                FilledIconButton(
                                    onClick = onSend,
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = Color.Transparent,
                                        contentColor = Color.White
                                    ),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(accents.buttonGradientStart, accents.buttonGradientEnd)
                                            )
                                        )
                                        .testTag("chat_send_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowUpward,
                                        contentDescription = "إرسال",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            } else if (!(isGenerating && onStopGeneration != null)) {
                                FilledIconButton(
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(
                                                context, Manifest.permission.POST_NOTIFICATIONS
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        val hasMic = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasMic) onOpenVoiceMode()
                                        else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = Color.Transparent,
                                        contentColor = Color.White
                                    ),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isLiveActive) Brush.horizontalGradient(listOf(EmeraldLive, EmeraldLive))
                                            else Brush.horizontalGradient(listOf(accents.buttonGradientStart, accents.buttonGradientEnd))
                                        )
                                        .testTag("dock_voice_live")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.GraphicEq,
                                        contentDescription = "التحدث بالصوت المباشر مع NOVA",
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAttachSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "إرفاق أو مشاركة مع NOVA",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SheetActionTile(
                        icon = Icons.Filled.CameraAlt,
                        label = "الكاميرا",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showAttachSheet = false
                            val granted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                val uri = MediaFileProcessor.createTempCameraUri(context)
                                pendingCameraUri = uri
                                takePictureLauncher.launch(uri)
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        }
                    )
                    SheetActionTile(
                        icon = Icons.Filled.PhotoLibrary,
                        label = "صور وفيديو",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showAttachSheet = false
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }
                    )
                    SheetActionTile(
                        icon = Icons.Filled.AttachFile,
                        label = "ملفات ومستندات",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showAttachSheet = false
                            docPicker.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                    "text/*",
                                    "*/*"
                                )
                            )
                        }
                    )
                }

                if (onQuickPromptTemplate != null) {
                    Text(
                        text = "أدوات NOVA الإنتاجية السريعة",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SheetActionTile(
                            icon = Icons.Filled.PictureAsPdf,
                            label = "دراسة جدوى PDF",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                showAttachSheet = false
                                onQuickPromptTemplate("اعمل لي دراسة جدوى شاملة مع جداول التكاليف والأرباح وأرسلها كملف PDF لمشروع: ")
                            }
                        )
                        SheetActionTile(
                            icon = Icons.Filled.TableChart,
                            label = "جدول Excel",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                showAttachSheet = false
                                onQuickPromptTemplate("أنشئ جدولاً منسقاً وأرسله كملف Excel CSV يوضح: ")
                            }
                        )
                        SheetActionTile(
                            icon = Icons.Filled.Brush,
                            label = "تصميم / تعديل صورة",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                showAttachSheet = false
                                if (pendingImages.isEmpty()) {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                    onQuickPromptTemplate("عدّل هذه الصورة واجعلها: ")
                                } else {
                                    onQuickPromptTemplate("عدّل الصورة المرفقة واجعلها: ")
                                }
                            }
                        )
                    }
                }

                if (isScreenSharing) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                showAttachSheet = false
                                onAttachScreenFrame()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.ScreenShare, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تحليل الشاشة الآن")
                        }
                        OutlinedButton(
                            onClick = {
                                showAttachSheet = false
                                onStopScreenShare()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.StopScreenShare, contentDescription = null, tint = VelvetCrimson, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إيقاف المشاركة", color = VelvetCrimson)
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            showAttachSheet = false
                            val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                            screenShareLauncher.launch(mpm.createScreenCaptureIntent())
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.ScreenShare, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("بدء مشاركة الشاشة مع NOVA")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun SheetActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    LiquidGlassSurface(
        shape = shape,
        elevated = true,
        accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
