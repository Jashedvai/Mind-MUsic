package com.example.feature.discovery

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.LiquidGlassSurface
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.LocalMindVisualSettings
import com.example.core.designsystem.MusicHeaderActionCluster
import com.example.core.designsystem.SkeuoChipButton
import com.example.domain.model.LicensedProviderStatus
import com.example.domain.model.MusicTrack
import com.example.domain.model.SearchHistoryItem
import com.example.domain.model.YouTubeCategory
import com.example.feature.common.TrackArtwork
import com.example.feature.common.TrackRowCard

@Composable
fun YouTubeDiscoveryScreen(
  uiState: DiscoveryUiState,
  searchHistory: List<SearchHistoryItem>,
  favoriteIds: Set<String>,
  onQueryChange: (String) -> Unit,
  onSubmitSearch: () -> Unit,
  onSelectSuggestion: (String) -> Unit,
  onClearSearch: () -> Unit,
  onSelectCategory: (YouTubeCategory) -> Unit,
  onLoadMore: () -> Unit,
  onRefreshSections: () -> Unit,
  onSelectTrack: (MusicTrack) -> Unit,
  onToggleFavorite: (MusicTrack) -> Unit,
  onAddToPlaylist: (MusicTrack) -> Unit,
  onSearchLicensed: (String) -> Unit,
  onRefreshLicensed: () -> Unit,
  onOpenEqualizer: () -> Unit = {},
  isEqualizerEnabled: Boolean = false,
  onToggleTheme: (() -> Unit)? = null,
  onOpenThreeDotMenu: (() -> Unit)? = null,
) {
  val colors = LocalMindColors.current
  val visual = LocalMindVisualSettings.current
  var activeProviderTab by remember { mutableIntStateOf(0) }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = Modifier.fillMaxSize().background(colors.background),
  ) {
    LazyColumn(
      contentPadding = PaddingValues(horizontal = visual.horizontalMarginDp.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("youtube_discovery_screen"),
    ) {
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Discover", style = MaterialTheme.typography.displaySmall, color = colors.primaryText)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Icon(Icons.Rounded.Public, contentDescription = null, tint = colors.accentCyan, modifier = Modifier.size(14.dp))
              Text(
                text = "YouTube & licensed streaming · ${uiState.regionCode}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
              )
            }
          }
          MusicHeaderActionCluster(
            onOpenEqualizer = onOpenEqualizer,
            isEqualizerEnabled = isEqualizerEnabled,
            onToggleTheme = onToggleTheme,
            onOpenThreeDotMenu = onOpenThreeDotMenu,
          )
        }
      }

      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          SkeuoChipButton(
            label = "YouTube",
            selected = activeProviderTab == 0,
            leadingIcon = Icons.Rounded.MusicNote,
            onClick = { activeProviderTab = 0 },
            modifier = Modifier.weight(1f).testTag("tab_youtube_discovery"),
          )
          SkeuoChipButton(
            label = "Apple MusicKit",
            selected = activeProviderTab == 1,
            leadingIcon = Icons.Rounded.VerifiedUser,
            onClick = { activeProviderTab = 1 },
            modifier = Modifier.weight(1f).testTag("tab_licensed_streaming"),
          )
        }
      }

      if (activeProviderTab == 1) {
        item {
          LicensedStreamingTabContent(
            uiState = uiState,
            onSearchLicensed = onSearchLicensed,
            onRefreshLicensed = onRefreshLicensed,
            onToggleFavorite = onToggleFavorite,
            onAddToPlaylist = onAddToPlaylist,
          )
        }
      } else {
        item {
          OutlinedTextField(
            value = uiState.query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search YouTube") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search)) },
            trailingIcon = {
              if (uiState.query.isNotEmpty()) {
                IconButton(onClick = onClearSearch, modifier = Modifier.testTag("yt_clear_search_btn")) {
                  Icon(Icons.Rounded.Clear, contentDescription = stringResource(R.string.cd_clear_search))
                }
              }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("yt_search_input"),
          )
        }

        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(YouTubeCategory.entries) { category ->
              SkeuoChipButton(
                label = category.label,
                selected = uiState.selectedCategory == category,
                onClick = { onSelectCategory(category) },
                modifier = Modifier.testTag("yt_cat_${category.name}"),
              )
            }
          }
        }

        if (!uiState.isCredentialsConfigured) {
          item {
            LiquidGlassSurface(
              cornerRadius = 16.dp,
              elevated = false,
              modifier = Modifier.fillMaxWidth().testTag("yt_credentials_banner"),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text =
                    if (uiState.isOAuthClientIdMistakenForApiKey) {
                      "OAuth Client ID detected instead of YouTube API key"
                    } else {
                      "YouTube Data API v3 setup required"
                    },
                  style = MaterialTheme.typography.titleSmall,
                  color = colors.warning,
                )
                Text(
                  text =
                    if (uiState.isOAuthClientIdMistakenForApiKey) {
                      "A *.apps.googleusercontent.com OAuth Client ID cannot be used as a YouTube Data API v3 key. Create an API key in Google Cloud Console and save it as YOUTUBE_API_KEY in AI Studio Secrets."
                    } else {
                      "Configure YOUTUBE_API_KEY in AI Studio Secrets (official streaming only — offline downloads apply to local & permitted audio)."
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.secondaryText,
                )
              }
            }
          }
        }

        if (uiState.suggestions.isNotEmpty() && uiState.query.isNotBlank() && uiState.results.isEmpty() && !uiState.isLoading) {
          item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(uiState.suggestions) { suggestion ->
                SkeuoChipButton(
                  label = suggestion,
                  selected = false,
                  leadingIcon = Icons.Rounded.Search,
                  onClick = { onSelectSuggestion(suggestion) },
                )
              }
            }
          }
        }

        if (uiState.errorMessage != null) {
          item {
            LiquidGlassSurface(cornerRadius = 16.dp, elevated = false, modifier = Modifier.fillMaxWidth()) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
              ) {
                Text(
                  text = uiState.errorMessage,
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.danger,
                  modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { if (uiState.query.isNotBlank()) onSubmitSearch() else onRefreshSections() }) {
                  Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = colors.accentCyan)
                }
              }
            }
          }
        }

        if (uiState.query.isNotBlank()) {
          if (uiState.isLoading) {
            item {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(32.dp)) {
                CircularProgressIndicator(color = colors.accentCyan)
              }
            }
          } else if (uiState.results.isEmpty() && uiState.errorMessage == null) {
            item {
              LiquidGlassSurface(cornerRadius = 16.dp, elevated = false, modifier = Modifier.fillMaxWidth()) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  modifier = Modifier.fillMaxWidth().padding(24.dp),
                ) {
                  Text("No results found", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    "Try another keyword or category filter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                  )
                }
              }
            }
          } else {
            if (uiState.fromCache) {
              item {
                Text("Cached response", style = MaterialTheme.typography.labelSmall, color = colors.accentCyan)
              }
            }
            items(uiState.results, key = { it.providerContentId }) { track ->
              val favTrack = track.copy(isFavorite = favoriteIds.contains(track.id))
              TrackRowCard(
                track = favTrack,
                onClick = { onSelectTrack(favTrack) },
                onToggleFavorite = { onToggleFavorite(favTrack) },
                onAddToPlaylist = { onAddToPlaylist(favTrack) },
              )
            }
            if (uiState.nextPageToken != null) {
              item {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                  if (uiState.isLoadingMore) {
                    CircularProgressIndicator(color = colors.accentCyan, modifier = Modifier.size(28.dp))
                  } else {
                    SkeuoChipButton(
                      label = "Load more",
                      selected = false,
                      onClick = onLoadMore,
                      modifier = Modifier.testTag("yt_load_more_btn"),
                    )
                  }
                }
              }
            }
          }
        } else {
          val ytHistory = searchHistory.filter { it.provider == "youtube" }.take(8)
          if (ytHistory.isNotEmpty()) {
            item {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Recent queries", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  items(ytHistory) { item ->
                    SkeuoChipButton(
                      label = item.query,
                      selected = false,
                      leadingIcon = Icons.Rounded.History,
                      onClick = { onSelectSuggestion(item.query) },
                    )
                  }
                }
              }
            }
          }

          if (uiState.isLoadingSections) {
            item {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                CircularProgressIndicator(color = colors.accentCyan)
              }
            }
          }

          items(uiState.discoverySections, key = { it.id }) { section ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Column {
                Text(section.title, style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
                Text(section.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
              }
              LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(section.items, key = { "${section.id}_${it.providerContentId}" }) { track ->
                  LiquidGlassSurface(
                    cornerRadius = 16.dp,
                    elevated = true,
                    onClick = { onSelectTrack(track) },
                    modifier = Modifier.width(164.dp),
                  ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                      TrackArtwork(
                        artworkUri = track.artworkUri,
                        contentDescription = track.title,
                        size = 140.dp,
                        cornerRadius = 12.dp,
                      )
                      Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
}

@Composable
private fun LicensedStreamingTabContent(
  uiState: DiscoveryUiState,
  onSearchLicensed: (String) -> Unit,
  onRefreshLicensed: () -> Unit,
  onToggleFavorite: (MusicTrack) -> Unit,
  onAddToPlaylist: (MusicTrack) -> Unit,
) {
  val colors = LocalMindColors.current
  val licensed = uiState.licensedState

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    LiquidGlassSurface(cornerRadius = 16.dp, elevated = true, modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          val isConnected =
            licensed.status == LicensedProviderStatus.BACKEND_CONNECTED_AWAITING_SUBSCRIBER_AUTH ||
              licensed.status == LicensedProviderStatus.AUTHORIZED
          Text(
            text = licensed.providerName,
            style = MaterialTheme.typography.labelMedium,
            color = if (isConnected) colors.accentCyan else colors.secondaryText,
          )
          IconButton(onClick = onRefreshLicensed) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh provider status", tint = colors.accentCyan)
          }
        }
        Text(licensed.statusHeadline, style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
        Text(licensed.statusDetail, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
      }
    }

    OutlinedTextField(
      value = uiState.licensedQuery,
      onValueChange = onSearchLicensed,
      placeholder = { Text("Search Apple Music") },
      leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth(),
    )

    if (licensed.isSearching) {
      CircularProgressIndicator(color = colors.accentCyan)
    }

    licensed.errorMessage?.let { err ->
      Text(err, style = MaterialTheme.typography.bodySmall, color = colors.warning)
    }

    licensed.catalogResults.forEach { track ->
      TrackRowCard(
        track = track,
        onClick = {},
        onToggleFavorite = { onToggleFavorite(track) },
        onAddToPlaylist = { onAddToPlaylist(track) },
      )
    }
  }
}
