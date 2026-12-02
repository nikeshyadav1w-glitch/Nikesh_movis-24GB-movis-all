package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.BOOTSTRAP_ADMIN_EMAIL
import com.example.data.model.Category
import com.example.data.model.CopyrightReport
import com.example.data.model.Movie
import com.example.data.model.ReportStatus
import com.example.data.model.ShareVisibility
import com.example.data.model.SystemConfig
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.localization.LocalStrings
import com.example.ui.components.formatBytes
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

@Composable
fun AdminDashboardScreen(
    isAdmin: Boolean,
    allUsersState: UiState<List<UserProfile>>,
    allMoviesState: UiState<List<Movie>>,
    categoriesState: UiState<List<Category>>,
    reportsState: UiState<List<CopyrightReport>>,
    systemConfigState: UiState<SystemConfig?>,
    onNavigateToUpload: () -> Unit,
    onPlayMovie: (Movie) -> Unit,
    onIncreaseUserQuota24Gb: (UserProfile) -> Unit,
    onToggleSuspendUser: (UserProfile) -> Unit,
    onToggleAdminRole: (UserProfile, Boolean) -> Unit,
    onAdminDeleteMovie: (Movie) -> Unit,
    onAdminSetMovieSharing: (Movie, ShareVisibility) -> Unit,
    onCreateCategory: (String, String, Long) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onResolveReport: (CopyrightReport, Boolean, String) -> Unit,
    onSaveCloudConfig: (String, String, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current

    if (!isAdmin) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianBlack)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
                border = BorderStroke(1.dp, BorderNavy),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Security, null, tint = ElectricCyan, modifier = Modifier.size(48.dp))
                    Text(
                        text = strings.adminAccessRequiredTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = strings.adminAccessRequiredDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Primary Admin: $BOOTSTRAP_ADMIN_EMAIL",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                }
            }
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val users = (allUsersState as? UiState.Success)?.data.orEmpty()
    val movies = (allMoviesState as? UiState.Success)?.data.orEmpty()
    val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()
    val sysConfig = (systemConfigState as? UiState.Success)?.data

    val tabs = listOf(
        strings.adminTabOverview,
        strings.adminTabUsers,
        strings.adminTabVideos,
        strings.adminTabCategories,
        strings.adminTabReports
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        Surface(
            color = MidnightNavy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.AdminPanelSettings, null, tint = ElectricCyan)
                    Text(strings.adminTitle, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }
                Surface(
                    color = CobaltBlue.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = strings.adminBadge,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MidnightNavy,
            contentColor = ElectricCyan,
            edgePadding = 12.dp,
            indicator = { positions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(positions[selectedTab]),
                    color = ElectricCyan
                )
            }
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label) },
                    modifier = Modifier.testTag("admin_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> AdminOverviewTab(
                users = users,
                movies = movies,
                reports = reports,
                sysConfig = sysConfig,
                onSaveCloudConfig = onSaveCloudConfig
            )
            1 -> AdminUsersTab(
                usersState = allUsersState,
                onIncreaseQuota = onIncreaseUserQuota24Gb,
                onToggleSuspend = onToggleSuspendUser,
                onToggleAdminRole = onToggleAdminRole
            )
            2 -> AdminVideosTab(
                moviesState = allMoviesState,
                onNavigateToUpload = onNavigateToUpload,
                onPlayMovie = onPlayMovie,
                onDeleteMovie = onAdminDeleteMovie,
                onSetSharing = onAdminSetMovieSharing
            )
            3 -> AdminCategoriesTab(
                categories = categories,
                onCreateCategory = onCreateCategory,
                onDeleteCategory = onDeleteCategory
            )
            4 -> AdminReportsTab(
                reportsState = reportsState,
                onResolveReport = onResolveReport
            )
        }
    }
}

@Composable
private fun AdminOverviewTab(
    users: List<UserProfile>,
    movies: List<Movie>,
    reports: List<CopyrightReport>,
    sysConfig: SystemConfig?,
    onSaveCloudConfig: (String, String, Long) -> Unit
) {
    val strings = LocalStrings.current
    val totalUsed = users.sumOf { it.usedStorageBytes }
    val totalUploads = maxOf(sysConfig?.totalUploadsCount ?: 0L, movies.size.toLong())
    val totalDownloads = maxOf(
        sysConfig?.totalDownloadsCount ?: 0L,
        movies.sumOf { it.viewCount + it.downloadCount }
    )
    val openReports = reports.count { it.parsedStatus == ReportStatus.OPEN }

    var cdnUrl by remember { mutableStateOf("") }
    var endpointUrl by remember { mutableStateOf("") }
    var quotaGbText by remember { mutableStateOf("24") }

    LaunchedEffect(sysConfig) {
        if (sysConfig != null) {
            cdnUrl = sysConfig.cdnBaseUrl
            endpointUrl = sysConfig.customUploadEndpoint
            quotaGbText = (sysConfig.defaultQuotaBytes / 1_073_741_824L).coerceAtLeast(1L).toString()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminStatCard(strings.totalUsersLabel, users.size.toString(), Modifier.weight(1f))
                AdminStatCard(strings.totalMoviesLabel, movies.size.toString(), Modifier.weight(1f))
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminStatCard(strings.totalStorageUsedLabel, formatBytes(totalUsed), Modifier.weight(1f))
                AdminStatCard(strings.openReportsStat, openReports.toString(), Modifier.weight(1f))
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminStatCard(strings.totalUploadsStat, totalUploads.toString(), Modifier.weight(1f))
                AdminStatCard(strings.totalDownloadsStat, totalDownloads.toString(), Modifier.weight(1f))
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
                border = BorderStroke(1.dp, BorderNavy),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(strings.cdnAndEndpointTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    OutlinedTextField(
                        value = cdnUrl,
                        onValueChange = { cdnUrl = it },
                        label = { Text(strings.cdnBaseUrlLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = endpointUrl,
                        onValueChange = { endpointUrl = it },
                        label = { Text(strings.customEndpointLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = quotaGbText,
                        onValueChange = { quotaGbText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(strings.defaultQuotaGbLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val gb = quotaGbText.toLongOrNull() ?: 24L
                            onSaveCloudConfig(cdnUrl, endpointUrl, gb)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_save_cloud_config")
                    ) {
                        Text(strings.saveCloudConfig)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
        border = BorderStroke(1.dp, BorderNavy),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(value, style = MaterialTheme.typography.headlineMedium, color = ElectricCyan)
        }
    }
}

@Composable
private fun AdminUsersTab(
    usersState: UiState<List<UserProfile>>,
    onIncreaseQuota: (UserProfile) -> Unit,
    onToggleSuspend: (UserProfile) -> Unit,
    onToggleAdminRole: (UserProfile, Boolean) -> Unit
) {
    val strings = LocalStrings.current
    when (usersState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ElectricCyan)
        }
        is UiState.Error -> Box(Modifier.fillMaxSize().padding(16.dp)) {
            Text(usersState.message, color = CrimsonAlert)
        }
        is UiState.Success -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(usersState.data, key = { it.userId }) { user ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
                        border = BorderStroke(1.dp, BorderNavy),
                        shape = RoundedCornerShape(14.dp),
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
                                    Text(user.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(user.email, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                }
                                Surface(
                                    color = if (user.parsedRole == UserRole.ADMIN) CobaltBlue.copy(alpha = 0.25f) else MidnightNavy,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = user.role,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (user.parsedRole == UserRole.ADMIN) ElectricCyan else TextSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${formatBytes(user.usedStorageBytes)} / ${formatBytes(user.storageQuotaBytes)} • ${user.uploadCount} uploads",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onIncreaseQuota(user) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue)
                                ) {
                                    Text(strings.increaseQuotaBtn)
                                }
                                OutlinedButton(onClick = { onToggleSuspend(user) }) {
                                    Text(
                                        text = if (user.suspended) strings.unsuspendBtn else strings.suspendBtn,
                                        color = if (user.suspended) EmeraldSuccess else AmberWarning
                                    )
                                }
                                if (!user.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)) {
                                    val makeAdmin = user.parsedRole != UserRole.ADMIN
                                    OutlinedButton(onClick = { onToggleAdminRole(user, makeAdmin) }) {
                                        Text(
                                            text = if (makeAdmin) strings.makeAdminBtn else strings.revokeAdminBtn,
                                            color = ElectricCyan
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminVideosTab(
    moviesState: UiState<List<Movie>>,
    onNavigateToUpload: () -> Unit,
    onPlayMovie: (Movie) -> Unit,
    onDeleteMovie: (Movie) -> Unit,
    onSetSharing: (Movie, ShareVisibility) -> Unit
) {
    val strings = LocalStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(
                onClick = onNavigateToUpload,
                colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.uploadFirstMovie)
            }
        }
        when (moviesState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ElectricCyan)
                }
            }
            is UiState.Error -> item {
                Text(moviesState.message, color = CrimsonAlert)
            }
            is UiState.Success -> {
                items(moviesState.data, key = { it.id }) { movie ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
                        border = BorderStroke(1.dp, BorderNavy),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(movie.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "${movie.ownerName} • ${movie.category} • ${formatBytes(movie.fileSizeBytes)} • ${movie.shareVisibility} • ${movie.status}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onPlayMovie(movie) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue)
                                ) {
                                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.playNow)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val next = if (movie.parsedVisibility == ShareVisibility.DISABLED) {
                                            ShareVisibility.PRIVATE
                                        } else {
                                            ShareVisibility.DISABLED
                                        }
                                        onSetSharing(movie, next)
                                    }
                                ) {
                                    Text(
                                        text = if (movie.parsedVisibility == ShareVisibility.DISABLED) "Enable Share" else strings.disableLink,
                                        color = AmberWarning
                                    )
                                }
                                IconButton(onClick = { onDeleteMovie(movie) }) {
                                    Icon(Icons.Default.Delete, strings.deleteMovie, tint = CrimsonAlert)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminCategoriesTab(
    categories: List<Category>,
    onCreateCategory: (String, String, Long) -> Unit,
    onDeleteCategory: (String) -> Unit
) {
    val strings = LocalStrings.current
    var nameEn by remember { mutableStateOf("") }
    var nameHi by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
                border = BorderStroke(1.dp, BorderNavy),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(strings.addCategoryTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    OutlinedTextField(
                        value = nameEn,
                        onValueChange = { nameEn = it },
                        label = { Text(strings.categoryEnLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nameHi,
                        onValueChange = { nameHi = it },
                        label = { Text(strings.categoryHiLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (nameEn.isNotBlank() && nameHi.isNotBlank()) {
                                onCreateCategory(nameEn, nameHi, (categories.size + 1).toLong())
                                nameEn = ""
                                nameHi = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.addCategoryBtn)
                    }
                }
            }
        }

        items(categories, key = { it.id }) { cat ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MidnightNavy),
                border = BorderStroke(1.dp, BorderNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(cat.nameEn, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(cat.nameHi, style = MaterialTheme.typography.bodyMedium, color = ElectricCyan)
                    }
                    IconButton(onClick = { onDeleteCategory(cat.id) }) {
                        Icon(Icons.Default.Delete, "Delete Category", tint = CrimsonAlert)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminReportsTab(
    reportsState: UiState<List<CopyrightReport>>,
    onResolveReport: (CopyrightReport, Boolean, String) -> Unit
) {
    val strings = LocalStrings.current
    when (reportsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ElectricCyan)
        }
        is UiState.Error -> Box(Modifier.fillMaxSize().padding(16.dp)) {
            Text(reportsState.message, color = CrimsonAlert)
        }
        is UiState.Success -> {
            if (reportsState.data.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("No copyright or takedown reports.", color = TextSecondary)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(reportsState.data, key = { it.id }) { report ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
                            border = BorderStroke(1.dp, BorderNavy),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(report.movieTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        text = report.status,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when (report.parsedStatus) {
                                            ReportStatus.OPEN -> AmberWarning
                                            ReportStatus.REMOVED -> CrimsonAlert
                                            else -> EmeraldSuccess
                                        }
                                    )
                                }
                                Text(
                                    text = "${report.rightsHolderName} (${report.reporterEmail}) • ${report.reason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                                Text(report.details, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                if (report.parsedStatus == ReportStatus.OPEN) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onResolveReport(report, true, "Removed for copyright compliance.") },
                                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                                        ) {
                                            Text(strings.removeContentBtn)
                                        }
                                        OutlinedButton(
                                            onClick = { onResolveReport(report, false, "Reviewed and dismissed.") }
                                        ) {
                                            Text(strings.dismissReportBtn, color = TextPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
