package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Category
import com.example.data.model.Movie
import com.example.data.model.ReportReason
import com.example.data.model.ShareVisibility
import com.example.data.model.UserProfile
import com.example.localization.AppLanguage
import com.example.localization.LocalStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.BrightCobalt
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepRoyalBlue
import com.example.ui.theme.DeepSlateNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedNavy
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

fun formatBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        safe >= gb -> String.format(Locale.US, "%.2f GB", safe / gb)
        safe >= mb -> String.format(Locale.US, "%.1f MB", safe / mb)
        safe >= kb -> String.format(Locale.US, "%.0f KB", safe / kb)
        else -> "$safe B"
    }
}

fun formatSpeed(bytesPerSec: Long): String {
    val mbps = bytesPerSec.coerceAtLeast(0L) / (1024.0 * 1024.0)
    return if (mbps >= 1.0) {
        String.format(Locale.US, "%.1f MB/s", mbps)
    } else {
        val kbps = bytesPerSec.coerceAtLeast(0L) / 1024.0
        String.format(Locale.US, "%.0f KB/s", kbps)
    }
}

fun formatDuration(ms: Long): String {
    val totalSecs = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSecs / 3600L
    val mins = (totalSecs % 3600L) / 60L
    val secs = totalSecs % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

@Composable
fun VaultLogoBadge(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_app_icon),
            contentDescription = "24GB Logo",
            modifier = Modifier
                .size(if (compact) 36.dp else 56.dp)
                .clip(RoundedCornerShape(if (compact) 10.dp else 16.dp))
                .border(1.dp, CobaltBlue.copy(alpha = 0.6f), RoundedCornerShape(if (compact) 10.dp else 16.dp)),
            contentScale = ContentScale.Crop
        )
        Column {
            Text(
                text = "24GB",
                style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            if (!compact) {
                Text(
                    text = LocalStrings.current.tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ElectricCyan
                )
            }
        }
    }
}

@Composable
fun LanguageTogglePill(
    currentLanguage: AppLanguage,
    onToggle: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val next = if (currentLanguage == AppLanguage.ENGLISH) AppLanguage.HINDI else AppLanguage.ENGLISH
    Surface(
        modifier = modifier
            .testTag("language_toggle_pill")
            .clip(RoundedCornerShape(50))
            .clickable { onToggle(next) },
        color = ElevatedNavy,
        border = BorderStroke(1.dp, CobaltBlue.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Language,
                contentDescription = "Switch Language",
                tint = ElectricCyan,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (currentLanguage == AppLanguage.ENGLISH) "EN / हिन्दी" else "हिन्दी / EN",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
        }
    }
}

@Composable
fun CloudStorageGaugeCard(
    profile: UserProfile?,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val used = profile?.usedStorageBytes ?: 0L
    val quota = profile?.storageQuotaBytes ?: 25_769_803_776L
    val remaining = (quota - used).coerceAtLeast(0L)
    val fraction by animateFloatAsState(
        targetValue = if (quota <= 0L) 0f else (used.toFloat() / quota.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600),
        label = "storage_gauge"
    )
    val barColor = when {
        fraction >= 0.9f -> CrimsonAlert
        fraction >= 0.75f -> AmberWarning
        else -> ElectricCyan
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(MidnightNavy, DeepRoyalBlue.copy(alpha = 0.55f), ObsidianBlack)
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = strings.cloudStorageTitle,
                            tint = ElectricCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = strings.cloudStorageTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Surface(
                        color = CobaltBlue.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CobaltBlue.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "${(fraction * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(ObsidianBlack.copy(alpha = 0.7f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(CobaltBlue, barColor)
                                )
                            )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = strings.usedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = formatBytes(used),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = strings.remainingLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = formatBytes(remaining),
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldSuccess
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = strings.totalCapacityLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = formatBytes(quota),
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricCyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MovieCard(
    movie: Movie,
    isOwner: Boolean,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("movie_card_${movie.id}")
            .clickable(onClick = onPlay),
        colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(ObsidianBlack)
            ) {
                if (!movie.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = movie.thumbnailUrl,
                        contentDescription = movie.title,
                        placeholder = painterResource(id = R.drawable.img_default_poster),
                        error = painterResource(id = R.drawable.img_default_poster),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_default_poster),
                        contentDescription = movie.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.85f))
                            )
                        )
                )

                // Top badges
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CobaltBlue.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = movie.resolutionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!movie.subtitleUrl.isNullOrBlank()) {
                            Surface(
                                color = ObsidianBlack.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Subtitles,
                                    contentDescription = "Subtitles available",
                                    tint = ElectricCyan,
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(16.dp)
                                )
                            }
                        }
                        Surface(
                            color = ObsidianBlack.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                imageVector = when (movie.parsedVisibility) {
                                    ShareVisibility.PUBLIC -> Icons.Default.Public
                                    ShareVisibility.PRIVATE -> Icons.Default.Lock
                                    ShareVisibility.DISABLED -> Icons.Default.LinkOff
                                },
                                contentDescription = movie.shareVisibility,
                                tint = when (movie.parsedVisibility) {
                                    ShareVisibility.PUBLIC -> EmeraldSuccess
                                    ShareVisibility.PRIVATE -> BrightCobalt
                                    ShareVisibility.DISABLED -> TextMuted
                                },
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                }

                // Play badge center
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(CobaltBlue.copy(alpha = 0.88f))
                        .border(1.5.dp, ElectricCyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = strings.playNow,
                        tint = TextPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }

                // Bottom info strip inside poster
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = movie.category,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    Text(
                        text = formatBytes(movie.fileSizeBytes),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = movie.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (movie.description.isNotBlank()) {
                            Text(
                                text = movie.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("movie_more_${movie.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More options",
                                tint = TextSecondary
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = ElevatedNavy
                        ) {
                            if (isOwner) {
                                DropdownMenuItem(
                                    text = { Text(strings.editMovie, color = TextPrimary) },
                                    leadingIcon = { Icon(Icons.Default.Edit, null, tint = ElectricCyan) },
                                    onClick = {
                                        menuExpanded = false
                                        onEdit()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.shareMovie, color = TextPrimary) },
                                    leadingIcon = { Icon(Icons.Default.Share, null, tint = BrightCobalt) },
                                    onClick = {
                                        menuExpanded = false
                                        onShare()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.deleteMovie, color = CrimsonAlert) },
                                    leadingIcon = { Icon(Icons.Default.Delete, null, tint = CrimsonAlert) },
                                    onClick = {
                                        menuExpanded = false
                                        onDelete()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(strings.reportCopyright, color = AmberWarning) },
                                leadingIcon = { Icon(Icons.Default.Flag, null, tint = AmberWarning) },
                                onClick = {
                                    menuExpanded = false
                                    onReport()
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (movie.lastPositionMs > 5000L) {
                            "${strings.resumeAt} ${formatDuration(movie.lastPositionMs)} • ${movie.viewCount} ${strings.playerViews}"
                        } else {
                            "${movie.viewCount} ${strings.playerViews}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isOwner) {
                            OutlinedButton(
                                onClick = onShare,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                border = BorderStroke(1.dp, BorderNavy)
                            ) {
                                Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp), tint = ElectricCyan)
                                Spacer(Modifier.width(4.dp))
                                Text(strings.shareMovie, color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Button(
                            onClick = onPlay,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue)
                        ) {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (movie.lastPositionMs > 5000L) strings.resumeAt else strings.playNow,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharePermissionsSheet(
    movie: Movie,
    onDismiss: () -> Unit,
    onSave: (ShareVisibility, List<String>, Boolean) -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var selectedVisibility by remember(movie.id) { mutableStateOf(movie.parsedVisibility) }
    var emailsText by remember(movie.id) {
        mutableStateOf(movie.authorizedViewerEmails.joinToString(", "))
    }
    var regenerate by remember { mutableStateOf(false) }
    val shareLink = movie.shareDeepLink()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MidnightNavy
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "${strings.shareMovie}: ${movie.title}",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )

            Surface(
                color = ObsidianBlack,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderNavy)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (selectedVisibility == ShareVisibility.DISABLED) strings.visibilityDisabled else shareLink,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selectedVisibility == ShareVisibility.DISABLED) TextMuted else ElectricCyan,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("24GB Share Link", shareLink))
                            Toast.makeText(context, strings.linkCopied, Toast.LENGTH_SHORT).show()
                        },
                        enabled = selectedVisibility != ShareVisibility.DISABLED
                    ) {
                        Icon(Icons.Default.ContentCopy, strings.copyLink, tint = ElectricCyan)
                    }
                }
            }

            Text(
                text = strings.shareVisibilityTitle,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )

            ShareVisibility.entries.forEach { mode ->
                val label = when (mode) {
                    ShareVisibility.PRIVATE -> strings.visibilityPrivate
                    ShareVisibility.PUBLIC -> strings.visibilityPublic
                    ShareVisibility.DISABLED -> strings.visibilityDisabled
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selectedVisibility = mode }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selectedVisibility == mode,
                        onClick = { selectedVisibility = mode }
                    )
                    Text(text = label, color = TextPrimary, style = MaterialTheme.typography.bodyLarge)
                }
            }

            if (selectedVisibility == ShareVisibility.PRIVATE) {
                OutlinedTextField(
                    value = emailsText,
                    onValueChange = { emailsText = it },
                    label = { Text(strings.authorizedEmailsHint) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    maxLines = 3
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        shareVideoIntent(context, movie.title, shareLink, targetPackage = "com.whatsapp")
                    },
                    modifier = Modifier.weight(1f),
                    enabled = selectedVisibility != ShareVisibility.DISABLED
                ) {
                    Text("WhatsApp", color = EmeraldSuccess)
                }
                OutlinedButton(
                    onClick = {
                        shareVideoIntent(context, movie.title, shareLink, targetPackage = "org.telegram.messenger")
                    },
                    modifier = Modifier.weight(1f),
                    enabled = selectedVisibility != ShareVisibility.DISABLED
                ) {
                    Text("Telegram", color = ElectricCyan)
                }
            }

            OutlinedButton(
                onClick = {
                    shareVideoIntent(context, movie.title, shareLink, targetPackage = null)
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = selectedVisibility != ShareVisibility.DISABLED
            ) {
                Icon(Icons.Default.Share, null, tint = ElectricCyan)
                Spacer(Modifier.width(8.dp))
                Text(strings.shareViaApps, color = TextPrimary)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { regenerate = true }) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp), tint = ElectricCyan)
                    Spacer(Modifier.width(4.dp))
                    Text(strings.regenerateToken, color = ElectricCyan)
                }
                TextButton(
                    onClick = {
                        selectedVisibility = ShareVisibility.DISABLED
                        onSave(ShareVisibility.DISABLED, emptyList(), false)
                        onDismiss()
                    }
                ) {
                    Text(strings.disableLink, color = CrimsonAlert)
                }
            }

            Button(
                onClick = {
                    val parsedEmails = emailsText.split(",", ";", "\n")
                        .map { it.trim().lowercase() }
                        .filter { it.isNotBlank() }
                    onSave(selectedVisibility, parsedEmails, regenerate)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue)
            ) {
                Text(strings.saveSharing)
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

fun shareVideoIntent(context: Context, title: String, link: String, targetPackage: String?) {
    val shareText = "Watch \"$title\" on 24GB Cloud Vault:\n$link"
    val baseIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    if (!targetPackage.isNullOrBlank()) {
        val targeted = Intent(baseIntent).apply { setPackage(targetPackage) }
        try {
            context.startActivity(targeted)
            return
        } catch (_: Exception) {
            // App not installed; fall back to standard Android share chooser
        }
    }
    context.startActivity(Intent.createChooser(baseIntent, "Share 24GB Video"))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditMovieDialog(
    movie: Movie,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    val strings = LocalStrings.current
    var title by remember { mutableStateOf(movie.title) }
    var description by remember { mutableStateOf(movie.description) }
    var category by remember { mutableStateOf(movie.category) }
    val catNames = remember(categories, strings.language) {
        val list = categories.map { if (strings.language == AppLanguage.HINDI) it.nameHi else it.nameEn }
        if (list.isEmpty()) listOf("Cinema", "Action", "Drama", "Sci-Fi", "Documentary", "Personal Vault") else list
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightNavy,
        title = { Text(strings.editMovie, color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.movieTitleLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(strings.movieDescriptionLabel) },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(strings.categoryLabel, style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    catNames.forEach { name ->
                        FilterChip(
                            selected = category == name,
                            onClick = { category = name },
                            label = { Text(name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CobaltBlue,
                                selectedLabelColor = TextPrimary
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title, description, category)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue)
            ) {
                Text(strings.saveBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelBtn, color = TextSecondary)
            }
        }
    )
}

@Composable
fun CopyrightReportDialog(
    movie: Movie,
    onDismiss: () -> Unit,
    onSubmit: (ReportReason, String, String) -> Unit
) {
    val strings = LocalStrings.current
    var reason by remember { mutableStateOf(ReportReason.COPYRIGHT_INFRINGEMENT) }
    var rightsHolder by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightNavy,
        title = { Text("${strings.reportCopyright}: ${movie.title}", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.reportReasonLabel, style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                ReportReason.entries.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { reason = item },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = reason == item, onClick = { reason = item })
                        Text(
                            text = if (strings.language == AppLanguage.HINDI) item.labelHi else item.labelEn,
                            color = TextPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                OutlinedTextField(
                    value = rightsHolder,
                    onValueChange = { rightsHolder = it },
                    label = { Text(strings.rightsHolderLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text(strings.reportDetailsLabel) },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (rightsHolder.trim().length >= 2 && details.trim().length >= 10) {
                        onSubmit(reason, rightsHolder, details)
                        onDismiss()
                    }
                },
                enabled = rightsHolder.trim().length >= 2 && details.trim().length >= 10,
                colors = ButtonDefaults.buttonColors(containerColor = AmberWarning, contentColor = ObsidianBlack)
            ) {
                Text(strings.submitBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelBtn, color = TextSecondary)
            }
        }
    )
}

@Composable
fun LegalPolicyDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightNavy,
        title = { Text(title, color = TextPrimary) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(body, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue)
            ) {
                Text(strings.closeBtn)
            }
        }
    )
}
