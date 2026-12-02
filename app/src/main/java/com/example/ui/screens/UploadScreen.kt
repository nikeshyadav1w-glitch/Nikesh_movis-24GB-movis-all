package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.Category
import com.example.data.model.UiState
import com.example.data.model.UploadSession
import com.example.data.model.UploadState
import com.example.data.model.UserProfile
import com.example.data.remote.LocalVideoMetadata
import com.example.localization.AppLanguage
import com.example.localization.LocalStrings
import com.example.ui.components.CloudStorageGaugeCard
import com.example.ui.components.formatBytes
import com.example.ui.components.formatSpeed
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepSlateNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.ActiveTransferStats
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UploadScreen(
    profileState: UiState<UserProfile?>,
    categoriesState: UiState<List<Category>>,
    uploadSessionsState: UiState<List<UploadSession>>,
    liveStats: Map<String, ActiveTransferStats>,
    inspectVideoFile: (Uri) -> LocalVideoMetadata,
    onStartUpload: (
        videoUri: Uri,
        posterUri: Uri?,
        subtitleUri: Uri?,
        title: String,
        description: String,
        category: String,
        resolutionLabel: String,
        subtitleLanguage: String?
    ) -> Unit,
    onPauseUpload: (String) -> Unit,
    onResumeOrRetryUpload: (UploadSession, Uri?) -> Unit,
    onCancelUpload: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val profile = (profileState as? UiState.Success)?.data
    val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
    val sessions = (uploadSessionsState as? UiState.Success)?.data.orEmpty()

    var selectedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var selectedVideoMeta by remember { mutableStateOf<LocalVideoMetadata?>(null) }
    var selectedPosterUri by remember { mutableStateOf<Uri?>(null) }
    var selectedSubtitleUri by remember { mutableStateOf<Uri?>(null) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Cinema") }
    var selectedResolution by remember { mutableStateOf("1080p Full HD") }
    var ownershipConfirmed by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var pendingResumeSession by remember { mutableStateOf<UploadSession?>(null) }

    val visualVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val meta = inspectVideoFile(uri)
            selectedVideoUri = uri
            selectedVideoMeta = meta
            if (title.isBlank()) {
                title = meta.fileName.substringBeforeLast(".")
            }
            validationError = null
        }
    }

    val documentVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val resumeTarget = pendingResumeSession
            if (resumeTarget != null) {
                pendingResumeSession = null
                onResumeOrRetryUpload(resumeTarget, uri)
            } else {
                val meta = inspectVideoFile(uri)
                selectedVideoUri = uri
                selectedVideoMeta = meta
                if (title.isBlank()) {
                    title = meta.fileName.substringBeforeLast(".")
                }
                validationError = null
            }
        } else {
            pendingResumeSession = null
        }
    }

    val posterPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedPosterUri = uri
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) selectedSubtitleUri = uri
    }

    val categoryOptions = remember(categories, strings.language) {
        if (categories.isEmpty()) {
            listOf("Cinema", "Action", "Drama", "Sci-Fi", "Documentary", "Personal Vault")
        } else {
            categories.map { if (strings.language == AppLanguage.HINDI) it.nameHi else it.nameEn }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            CloudStorageGaugeCard(profile = profile)
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
                border = BorderStroke(1.dp, BorderNavy),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = strings.uploadHeaderTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = strings.uploadHeaderSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                visualVideoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_video_button")
                        ) {
                            Icon(Icons.Default.VideoFile, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (selectedVideoUri == null) "Gallery Video" else strings.changeVideoFile,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                pendingResumeSession = null
                                documentVideoPicker.launch(
                                    arrayOf("video/mp4", "video/x-matroska", "video/webm", "video/quicktime", "video/*")
                                )
                            },
                            border = BorderStroke(1.dp, CobaltBlue.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_mkv_document_button")
                        ) {
                            Icon(Icons.Default.FolderOpen, null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("MP4 / MKV File", color = TextPrimary, maxLines = 1)
                        }
                    }

                    Text(
                        text = strings.supportedFormatsNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )

                    selectedVideoMeta?.let { meta ->
                        Surface(
                            color = MidnightNavy,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CobaltBlue.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(meta.fileName, style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                                Text(
                                    text = "${formatBytes(meta.sizeBytes)} • ${meta.mimeType}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                posterPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Image, null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (selectedPosterUri != null) "Poster Ready" else strings.selectPosterOptional,
                                color = TextPrimary,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                subtitlePicker.launch(arrayOf("text/vtt", "application/x-subrip", "text/plain", "*/*"))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Subtitles, null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (selectedSubtitleUri != null) "Subtitles Ready" else strings.selectSubtitleOptional,
                                color = TextPrimary,
                                maxLines = 1
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(strings.movieTitleLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upload_title_input")
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(strings.movieDescriptionLabel) },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(strings.categoryLabel, style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categoryOptions.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CobaltBlue,
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }

                    Text(strings.resolutionLabel, style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("720p HD", "1080p Full HD", "4K UHD").forEach { res ->
                            FilterChip(
                                selected = selectedResolution == res,
                                onClick = { selectedResolution = res },
                                label = { Text(res) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                                    selectedLabelColor = ElectricCyan
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { ownershipConfirmed = !ownershipConfirmed },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = ownershipConfirmed,
                            onCheckedChange = { ownershipConfirmed = it },
                            modifier = Modifier.testTag("ownership_checkbox")
                        )
                        Text(
                            text = strings.ownershipCheckboxText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }

                    if (!validationError.isNullOrBlank()) {
                        Text(
                            text = validationError ?: "",
                            color = CrimsonAlert,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    Button(
                        onClick = {
                            val uri = selectedVideoUri
                            val meta = selectedVideoMeta
                            if (uri == null || meta == null) {
                                validationError = strings.selectVideoFile
                                return@Button
                            }
                            if (!ownershipConfirmed) {
                                validationError = strings.ownershipRequiredError
                                return@Button
                            }
                            if (profile?.suspended == true) {
                                validationError = strings.accountSuspendedError
                                return@Button
                            }
                            val remaining = profile?.remainingBytes ?: 25_769_803_776L
                            if (meta.sizeBytes > remaining) {
                                validationError = strings.quotaExceededError
                                return@Button
                            }
                            validationError = null
                            onStartUpload(
                                uri,
                                selectedPosterUri,
                                selectedSubtitleUri,
                                title.ifBlank { meta.fileName.substringBeforeLast(".") },
                                description,
                                selectedCategory,
                                selectedResolution,
                                if (selectedSubtitleUri != null) "EN / HI" else null
                            )
                            selectedVideoUri = null
                            selectedVideoMeta = null
                            selectedPosterUri = null
                            selectedSubtitleUri = null
                            title = ""
                            description = ""
                            ownershipConfirmed = false
                        },
                        enabled = selectedVideoUri != null,
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("start_upload_button")
                    ) {
                        Icon(Icons.Default.CloudUpload, null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.startCloudUpload, style = MaterialTheme.typography.titleMedium)
                    }

                    Surface(
                        color = MidnightNavy,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BorderNavy)
                    ) {
                        Text(
                            text = strings.storageSetupNotice,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = strings.activeAndCrossDeviceSessions,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        }

        if (sessions.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MidnightNavy),
                    border = BorderStroke(1.dp, BorderNavy),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.noUploadSessions,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(sessions, key = { it.id }) { session ->
                val live = liveStats[session.id]
                UploadSessionCard(
                    session = session,
                    liveStats = live,
                    onPause = { onPauseUpload(session.id) },
                    onResumeOrRetry = {
                        // Try in-memory URI first; if null (e.g. another device or restarted), prompt picker
                        onResumeOrRetryUpload(session, null)
                    },
                    onRelinkFile = {
                        pendingResumeSession = session
                        documentVideoPicker.launch(
                            arrayOf("video/mp4", "video/x-matroska", "video/webm", "video/quicktime", "video/*")
                        )
                    },
                    onCancel = { onCancelUpload(session.id) }
                )
            }
        }
    }
}

@Composable
private fun UploadSessionCard(
    session: UploadSession,
    liveStats: ActiveTransferStats?,
    onPause: () -> Unit,
    onResumeOrRetry: () -> Unit,
    onRelinkFile: () -> Unit,
    onCancel: () -> Unit
) {
    val strings = LocalStrings.current
    val state = session.parsedState
    val uploaded = liveStats?.uploadedBytes ?: session.uploadedBytes
    val total = (liveStats?.totalBytes ?: session.totalBytes).coerceAtLeast(1L)
    val fraction = (uploaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    val partsDone = liveStats?.completedParts ?: session.completedParts
    val partsTotal = liveStats?.totalParts ?: session.totalParts
    val speed = liveStats?.speedBytesPerSec ?: 0L

    Card(
        colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
        border = BorderStroke(1.dp, BorderNavy),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(session.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        text = "${session.fileName} • ${session.deviceName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Surface(
                    color = when (state) {
                        UploadState.COMPLETED -> EmeraldSuccess.copy(alpha = 0.2f)
                        UploadState.FAILED -> CrimsonAlert.copy(alpha = 0.2f)
                        UploadState.PAUSED -> AmberWarning.copy(alpha = 0.2f)
                        else -> CobaltBlue.copy(alpha = 0.22f)
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${state.name} ${(fraction * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = when (state) {
                            UploadState.COMPLETED -> EmeraldSuccess
                            UploadState.FAILED -> CrimsonAlert
                            UploadState.PAUSED -> AmberWarning
                            else -> ElectricCyan
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { fraction },
                color = when (state) {
                    UploadState.COMPLETED -> EmeraldSuccess
                    UploadState.FAILED -> CrimsonAlert
                    else -> ElectricCyan
                },
                trackColor = ObsidianBlack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${formatBytes(uploaded)} / ${formatBytes(total)} • Part $partsDone/$partsTotal",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                if (state == UploadState.UPLOADING && speed > 0L) {
                    Text(
                        text = formatSpeed(speed),
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }
            }

            if (!session.errorMessage.isNullOrBlank() && state == UploadState.FAILED) {
                Text(
                    text = session.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CrimsonAlert
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state == UploadState.UPLOADING) {
                    OutlinedButton(onClick = onPause) {
                        Icon(Icons.Default.Pause, null, modifier = Modifier.size(16.dp), tint = AmberWarning)
                        Spacer(Modifier.width(4.dp))
                        Text(strings.pauseUpload, color = TextPrimary)
                    }
                }
                if (state == UploadState.PAUSED || state == UploadState.FAILED) {
                    Button(
                        onClick = onResumeOrRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue)
                    ) {
                        Icon(
                            if (state == UploadState.FAILED) Icons.Default.Refresh else Icons.Default.PlayArrow,
                            null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (state == UploadState.FAILED) strings.retryUpload else strings.resumeUpload)
                    }
                    OutlinedButton(onClick = onRelinkFile) {
                        Text("Pick File", color = ElectricCyan)
                    }
                }
                OutlinedButton(onClick = onCancel) {
                    Icon(Icons.Default.Cancel, null, modifier = Modifier.size(16.dp), tint = CrimsonAlert)
                    Spacer(Modifier.width(4.dp))
                    Text(strings.cancelUpload, color = CrimsonAlert)
                }
            }
        }
    }
}
