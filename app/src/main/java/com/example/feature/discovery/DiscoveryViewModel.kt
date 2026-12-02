package com.example.feature.discovery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.preferences.UserPreferencesRepository
import com.example.data.repository.YouTubeDiscoveryRepository
import com.example.domain.model.LicensedProviderState
import com.example.domain.model.MusicTrack
import com.example.domain.model.YouTubeCategory
import com.example.domain.model.YouTubeDiscoverySection
import com.example.domain.model.YouTubeError
import com.example.providers.licensed.AppleMusicProvider
import com.example.providers.youtube.YouTubeException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DiscoveryUiState(
  val query: String = "",
  val selectedCategory: YouTubeCategory = YouTubeCategory.SONGS,
  val regionCode: String = "BD",
  val isCredentialsConfigured: Boolean = false,
  val isOAuthClientIdMistakenForApiKey: Boolean = false,
  val isLoading: Boolean = false,
  val isLoadingMore: Boolean = false,
  val results: List<MusicTrack> = emptyList(),
  val nextPageToken: String? = null,
  val discoverySections: List<YouTubeDiscoverySection> = emptyList(),
  val suggestions: List<String> = emptyList(),
  val isLoadingSections: Boolean = false,
  val errorMessage: String? = null,
  val errorKind: YouTubeError? = null,
  val fromCache: Boolean = false,
  val licensedState: LicensedProviderState = LicensedProviderState(),
  val licensedQuery: String = "",
)

class DiscoveryViewModel(
  private val youTubeRepository: YouTubeDiscoveryRepository,
  private val appleMusicProvider: AppleMusicProvider,
  private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(DiscoveryUiState())
  val uiState: StateFlow<DiscoveryUiState> = _uiState.asStateFlow()

  private var searchJob: Job? = null

  init {
    viewModelScope.launch {
      preferencesRepository.settingsFlow.collect { settings ->
        val configured = youTubeRepository.isCredentialsConfigured(settings.backendBaseUrl)
        val oauthMistake = youTubeRepository.isOAuthClientIdMistakenForApiKey()
        _uiState.update {
          it.copy(
            regionCode = settings.youTubeRegion,
            isCredentialsConfigured = configured,
            isOAuthClientIdMistakenForApiKey = oauthMistake,
          )
        }
      }
    }
    viewModelScope.launch {
      val initialSuggestions = youTubeRepository.getSearchSuggestions("", limit = 6)
      _uiState.update { it.copy(suggestions = initialSuggestions) }
    }
    refreshDiscoverySections()
    refreshLicensedStatus()
  }

  fun onQueryChange(newQuery: String) {
    _uiState.update { it.copy(query = newQuery, errorMessage = null, errorKind = null) }
    viewModelScope.launch {
      val nextSuggestions = youTubeRepository.getSearchSuggestions(newQuery, limit = 6)
      _uiState.update { it.copy(suggestions = nextSuggestions) }
    }
    searchJob?.cancel()
    if (newQuery.isBlank()) {
      _uiState.update { it.copy(results = emptyList(), nextPageToken = null, isLoading = false) }
      return
    }
    searchJob =
      viewModelScope.launch {
        delay(450L) // Debounce keystrokes to respect API quota
        executeSearch(newQuery, _uiState.value.selectedCategory, pageToken = null, append = false)
      }
  }

  fun submitSearchNow() {
    val q = _uiState.value.query
    if (q.isBlank()) return
    searchJob?.cancel()
    searchJob =
      viewModelScope.launch {
        executeSearch(q, _uiState.value.selectedCategory, pageToken = null, append = false)
      }
  }

  fun selectSuggestion(query: String) {
    _uiState.update { it.copy(query = query) }
    submitSearchNow()
  }

  fun selectCategory(category: YouTubeCategory) {
    _uiState.update { it.copy(selectedCategory = category) }
    val q = _uiState.value.query
    if (q.isNotBlank()) {
      submitSearchNow()
    }
  }

  fun loadNextPage() {
    val state = _uiState.value
    val token = state.nextPageToken ?: return
    if (state.isLoading || state.isLoadingMore || state.query.isBlank()) return
    viewModelScope.launch {
      executeSearch(state.query, state.selectedCategory, pageToken = token, append = true)
    }
  }

  fun clearSearch() {
    searchJob?.cancel()
    _uiState.update {
      it.copy(
        query = "",
        results = emptyList(),
        nextPageToken = null,
        isLoading = false,
        errorMessage = null,
        errorKind = null,
      )
    }
  }

  fun refreshDiscoverySections() {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingSections = true) }
      val settings = preferencesRepository.settingsFlow.first()

      youTubeRepository.refreshDiscoverySections(
        regionCode = settings.youTubeRegion,
        languageCode = settings.preferredLanguage,
      ).fold(
        onSuccess = { sections ->
          _uiState.update {
            it.copy(
              discoverySections = sections,
              isLoadingSections = false,
            )
          }
        },
        onFailure = { err ->
          val ytErr = (err as? YouTubeException)?.error
          _uiState.update {
            it.copy(
              isLoadingSections = false,
              errorKind = if (it.query.isBlank()) ytErr else it.errorKind,
              errorMessage =
                if (it.query.isBlank() &&
                  ytErr != YouTubeError.MissingCredentials &&
                  ytErr != YouTubeError.OAuthClientIdProvidedAsApiKey
                ) {
                  youTubeRepository.mapErrorMessage(ytErr)
                } else {
                  it.errorMessage
                },
            )
          }
        },
      )
    }
  }

  fun refreshLicensedStatus() {
    viewModelScope.launch {
      val status = appleMusicProvider.inspectProviderStatus()
      _uiState.update { it.copy(licensedState = status) }
    }
  }

  fun searchLicensedCatalog(query: String) {
    _uiState.update { it.copy(licensedQuery = query) }
    if (query.isBlank()) {
      _uiState.update { it.copy(licensedState = it.licensedState.copy(catalogResults = emptyList(), errorMessage = null)) }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(licensedState = it.licensedState.copy(isSearching = true, errorMessage = null)) }
      appleMusicProvider.search(query).fold(
        onSuccess = { result ->
          _uiState.update {
            it.copy(
              licensedState = it.licensedState.copy(
                isSearching = false,
                catalogResults = result.items,
              )
            )
          }
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(
              licensedState = it.licensedState.copy(
                isSearching = false,
                errorMessage = err.localizedMessage ?: "Catalog unavailable",
              )
            )
          }
        },
      )
    }
  }

  private suspend fun executeSearch(
    rawQuery: String,
    category: YouTubeCategory,
    pageToken: String?,
    append: Boolean,
  ) {
    val settings = preferencesRepository.settingsFlow.first()
    _uiState.update {
      if (append) it.copy(isLoadingMore = true, errorMessage = null, errorKind = null)
      else it.copy(isLoading = true, errorMessage = null, errorKind = null)
    }

    youTubeRepository.search(
      rawQuery = rawQuery,
      category = category,
      regionCode = settings.youTubeRegion,
      languageCode = settings.preferredLanguage,
      pageToken = pageToken,
      recordHistory = !append && settings.saveSearchHistory,
    ).fold(
      onSuccess = { page ->
        _uiState.update { state ->
          val combined =
            if (append) {
              (state.results + page.items).distinctBy { it.providerContentId }
            } else {
              page.items.distinctBy { it.providerContentId }
            }
          state.copy(
            isLoading = false,
            isLoadingMore = false,
            results = combined,
            nextPageToken = page.nextPageToken,
            fromCache = page.fromCache,
            errorMessage = null,
            errorKind = null,
          )
        }
      },
      onFailure = { err ->
        val ytErr = (err as? YouTubeException)?.error
        _uiState.update {
          it.copy(
            isLoading = false,
            isLoadingMore = false,
            errorKind = ytErr,
            errorMessage = youTubeRepository.mapErrorMessage(ytErr),
          )
        }
      },
    )
  }

  class Factory(
    private val youTubeRepository: YouTubeDiscoveryRepository,
    private val appleMusicProvider: AppleMusicProvider,
    private val preferencesRepository: UserPreferencesRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      DiscoveryViewModel(youTubeRepository, appleMusicProvider, preferencesRepository) as T
  }
}
