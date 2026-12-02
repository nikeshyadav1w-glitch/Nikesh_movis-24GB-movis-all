package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.Category
import com.example.data.model.Movie
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.localization.AppLanguage
import com.example.localization.LocalStrings
import com.example.ui.components.CloudStorageGaugeCard
import com.example.ui.components.MovieCard
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepSlateNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class LibrarySort {
    NEWEST, SIZE, VIEWS
}

@Composable
fun LibraryScreen(
    profileState: UiState<UserProfile?>,
    moviesState: UiState<List<Movie>>,
    categoriesState: UiState<List<Category>>,
    currentUserId: String,
    onNavigateToUpload: () -> Unit,
    onPlayMovie: (Movie) -> Unit,
    onShareMovie: (Movie) -> Unit,
    onEditMovie: (Movie) -> Unit,
    onDeleteMovie: (Movie) -> Unit,
    onReportMovie: (Movie) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var sortBy by remember { mutableStateOf(LibrarySort.NEWEST) }

    val profile = (profileState as? UiState.Success)?.data
    val categories = (categoriesState as? UiState.Success)?.data.orEmpty()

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
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchMoviesHint, color = TextSecondary) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = ElectricCyan) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = DeepSlateNavy,
                    unfocusedContainerColor = MidnightNavy,
                    focusedBorderColor = CobaltBlue,
                    unfocusedBorderColor = BorderNavy,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input")
            )
        }

        item {
            val categoryOptions = remember(categories, strings.language) {
                if (categories.isEmpty()) {
                    listOf("Cinema", "Action", "Drama", "Sci-Fi", "Documentary", "Personal Vault")
                } else {
                    categories.map { if (strings.language == AppLanguage.HINDI) it.nameHi else it.nameEn }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == "ALL",
                    onClick = { selectedCategory = "ALL" },
                    label = { Text(strings.allCategories) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CobaltBlue,
                        selectedLabelColor = TextPrimary
                    )
                )
                categoryOptions.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory.equals(cat, ignoreCase = true),
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltBlue,
                            selectedLabelColor = TextPrimary
                        )
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibrarySort.entries.forEach { sortOption ->
                    val label = when (sortOption) {
                        LibrarySort.NEWEST -> strings.sortNewest
                        LibrarySort.SIZE -> strings.sortSize
                        LibrarySort.VIEWS -> strings.sortViews
                    }
                    FilterChip(
                        selected = sortBy == sortOption,
                        onClick = { sortBy = sortOption },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                            selectedLabelColor = ElectricCyan
                        )
                    )
                }
            }
        }

        when (moviesState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CrimsonAlert.copy(alpha = 0.14f)),
                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = moviesState.message,
                            color = CrimsonAlert,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            is UiState.Success -> {
                val filtered = moviesState.data
                    .filter { movie ->
                        val matchesCategory = selectedCategory == "ALL" ||
                            movie.category.equals(selectedCategory, ignoreCase = true)
                        val q = searchQuery.trim()
                        val matchesQuery = q.isBlank() ||
                            movie.title.contains(q, ignoreCase = true) ||
                            movie.description.contains(q, ignoreCase = true) ||
                            movie.category.contains(q, ignoreCase = true) ||
                            movie.fileName.contains(q, ignoreCase = true)
                        matchesCategory && matchesQuery
                    }
                    .let { list ->
                        when (sortBy) {
                            LibrarySort.NEWEST -> list.sortedByDescending { it.createdAt?.seconds ?: 0L }
                            LibrarySort.SIZE -> list.sortedByDescending { it.fileSizeBytes }
                            LibrarySort.VIEWS -> list.sortedByDescending { it.viewCount }
                        }
                    }

                if (filtered.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
                            border = BorderStroke(1.dp, BorderNavy),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VideoLibrary,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = strings.emptyLibraryTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = strings.emptyLibrarySubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = onNavigateToUpload,
                                    colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                                    modifier = Modifier.testTag("empty_upload_cta")
                                ) {
                                    Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(8.dp))
                                    Text(strings.uploadFirstMovie)
                                }
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { movie ->
                        MovieCard(
                            movie = movie,
                            isOwner = movie.ownerId == currentUserId,
                            onPlay = { onPlayMovie(movie) },
                            onShare = { onShareMovie(movie) },
                            onEdit = { onEditMovie(movie) },
                            onDelete = { onDeleteMovie(movie) },
                            onReport = { onReportMovie(movie) }
                        )
                    }
                }
            }
        }
    }
}
