package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.Movie
import com.example.data.model.ShareVisibility
import com.example.data.model.UiState
import com.example.localization.LocalStrings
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
import kotlinx.coroutines.launch

@Composable
fun SharedScreen(
    myMoviesState: UiState<List<Movie>>,
    publicSharedState: UiState<List<Movie>>,
    privateSharedState: UiState<List<Movie>>,
    currentUserId: String,
    onResolveShareLink: suspend (String) -> Result<Movie?>,
    onPlayMovie: (Movie) -> Unit,
    onShareMovie: (Movie) -> Unit,
    onEditMovie: (Movie) -> Unit,
    onDeleteMovie: (Movie) -> Unit,
    onReportMovie: (Movie) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var linkInput by remember { mutableStateOf("") }
    var linkError by remember { mutableStateOf<String?>(null) }

    val myMovies = (myMoviesState as? UiState.Success)?.data.orEmpty()
    val publicMovies = (publicSharedState as? UiState.Success)?.data.orEmpty()
    val privateMovies = (privateSharedState as? UiState.Success)?.data.orEmpty()

    val sharedWithMe = remember(publicMovies, privateMovies, currentUserId) {
        (privateMovies + publicMovies)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    val mySharedLinks = remember(myMovies) {
        myMovies.filter { it.parsedVisibility != ShareVisibility.DISABLED }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MidnightNavy,
            contentColor = ElectricCyan,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = ElectricCyan
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(strings.sharedWithMeTab, maxLines = 1) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(strings.mySharedLinksTab, maxLines = 1) }
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
                    border = BorderStroke(1.dp, BorderNavy),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Link, null, tint = ElectricCyan)
                            Text(strings.openShareLinkLabel, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = linkInput,
                                onValueChange = {
                                    linkInput = it
                                    linkError = null
                                },
                                placeholder = { Text("https://24gb.cloud/watch/...") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_share_link_input")
                            )
                            Button(
                                onClick = {
                                    if (linkInput.isNotBlank()) {
                                        scope.launch {
                                            onResolveShareLink(linkInput)
                                                .onSuccess { movie ->
                                                    if (movie != null) {
                                                        linkError = null
                                                        onPlayMovie(movie)
                                                    } else {
                                                        linkError = "Shared video not found or access disabled."
                                                    }
                                                }
                                                .onFailure { err ->
                                                    linkError = err.localizedMessage ?: "Access denied or link disabled."
                                                }
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue)
                            ) {
                                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.openLinkButton)
                            }
                        }
                        if (!linkError.isNullOrBlank()) {
                            Text(linkError ?: "", color = CrimsonAlert, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            val itemsToShow = if (selectedTab == 0) sharedWithMe else mySharedLinks

            if (itemsToShow.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
                        border = BorderStroke(1.dp, BorderNavy),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Share, null, tint = ElectricCyan, modifier = Modifier.size(44.dp))
                            Text(
                                text = strings.emptySharedTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = strings.emptySharedSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(itemsToShow, key = { it.id }) { movie ->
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
