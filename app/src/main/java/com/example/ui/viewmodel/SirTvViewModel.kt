package com.example.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LiveGameDetails
import com.example.data.Match
import com.example.data.MatchDayTab
import com.example.data.NewsArticle
import com.example.data.ParsedSitePage
import com.example.data.SirTvRepository
import com.example.data.StandingLeague
import com.example.data.StandingRow
import com.example.data.StreamServer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class MatchesUiState(
    val selectedDayTab: MatchDayTab = MatchDayTab.TODAY,
    val matchesByDay: Map<MatchDayTab, List<Match>> = emptyMap(),
    val isLoadingMatches: Boolean = false,
    val isRefreshingMatches: Boolean = false,
    val matchesError: String? = null,
    val selectedLeagueFilter: String = "الكل",
    val searchQuery: String = "",
    val isSearchActive: Boolean = false
)

@Immutable
data class StandingsUiState(
    val standingsLeagues: List<StandingLeague> = emptyList(),
    val selectedLeagueId: String? = null,
    val standingsRows: List<StandingRow> = emptyList(),
    val isLoadingStandings: Boolean = false,
    val standingsError: String? = null
)

@Immutable
data class NewsUiState(
    val newsArticles: List<NewsArticle> = emptyList(),
    val isLoadingNews: Boolean = false,
    val newsError: String? = null,
    val selectedArticle: NewsArticle? = null
)

@Immutable
data class SitePageUiState(
    val sitePage: ParsedSitePage? = null,
    val isLoadingSitePage: Boolean = false,
    val sitePageError: String? = null
)

@Immutable
data class MatchDetailUiState(
    val match: Match? = null,
    val isResolvingStream: Boolean = false,
    val servers: List<StreamServer> = emptyList(),
    val selectedServerIndex: Int = 0,
    val streamError: String? = null,
    val isLoadingDetails: Boolean = false,
    val gameDetails: LiveGameDetails? = null,
    val kooraApiBase: String = "https://www.koora-l.live"
)

class SirTvViewModel : ViewModel() {

    private val _isDarkTheme = MutableStateFlow(true)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _matchesState = MutableStateFlow(MatchesUiState())
    val matchesState: StateFlow<MatchesUiState> = _matchesState.asStateFlow()

    private val _standingsState = MutableStateFlow(StandingsUiState())
    val standingsState: StateFlow<StandingsUiState> = _standingsState.asStateFlow()

    private val _newsState = MutableStateFlow(NewsUiState())
    val newsState: StateFlow<NewsUiState> = _newsState.asStateFlow()

    private val _sitePageState = MutableStateFlow(SitePageUiState())
    val sitePageState: StateFlow<SitePageUiState> = _sitePageState.asStateFlow()

    private val _matchDetailState = MutableStateFlow(MatchDetailUiState())
    val matchDetailState: StateFlow<MatchDetailUiState> = _matchDetailState.asStateFlow()

    private var autoSyncJob: Job? = null
    private var matchDetailSyncJob: Job? = null
    private val matchesJobs = mutableMapOf<MatchDayTab, Job>()
    private var standingsJob: Job? = null
    private var newsJob: Job? = null
    private var sitePageJob: Job? = null
    private var resolveStreamJob: Job? = null
    private var resolveDetailsJob: Job? = null

    init {
        // Prioritize Today's matches immediately on cold start; defer secondary tabs by 350ms
        loadMatches(MatchDayTab.TODAY, showLoader = true)
        viewModelScope.launch {
            delay(350L)
            if (_standingsState.value.standingsRows.isEmpty() && standingsJob == null) {
                loadStandings(null)
            }
            if (_newsState.value.newsArticles.isEmpty() && newsJob == null) {
                loadNews()
            }
        }
        startAutoSyncLoop()
    }

    private fun startAutoSyncLoop() {
        autoSyncJob?.cancel()
        autoSyncJob = viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                if (_matchesState.value.selectedDayTab == MatchDayTab.TODAY) {
                    loadMatches(MatchDayTab.TODAY, showLoader = false)
                }
            }
        }
    }

    fun toggleTheme() {
        _isDarkTheme.update { !it }
    }

    fun selectDayTab(tab: MatchDayTab) {
        val cached = _matchesState.value.matchesByDay[tab]
        _matchesState.update { it.copy(selectedDayTab = tab, selectedLeagueFilter = "الكل") }
        loadMatches(tab, showLoader = cached.isNullOrEmpty())
    }

    fun setLeagueFilter(filter: String) {
        if (_matchesState.value.selectedLeagueFilter == filter) return
        _matchesState.update { it.copy(selectedLeagueFilter = filter) }
    }

    fun setSearchActive(active: Boolean) {
        _matchesState.update {
            it.copy(
                isSearchActive = active,
                searchQuery = if (!active) "" else it.searchQuery
            )
        }
    }

    fun setSearchQuery(query: String) {
        if (_matchesState.value.searchQuery == query) return
        _matchesState.update { it.copy(searchQuery = query) }
    }

    fun refreshCurrentMatches() {
        loadMatches(_matchesState.value.selectedDayTab, showLoader = false, isPullRefresh = true)
    }

    fun refreshStandings() {
        loadStandings(_standingsState.value.selectedLeagueId)
    }

    fun loadMatches(tab: MatchDayTab, showLoader: Boolean = true, isPullRefresh: Boolean = false) {
        matchesJobs[tab]?.cancel()
        matchesJobs[tab] = viewModelScope.launch {
            if (showLoader || isPullRefresh) {
                _matchesState.update {
                    it.copy(
                        isLoadingMatches = if (showLoader) true else it.isLoadingMatches,
                        isRefreshingMatches = isPullRefresh,
                        matchesError = null
                    )
                }
            }
            try {
                val list = SirTvRepository.fetchMatches(tab)
                _matchesState.update { state ->
                    val existing = state.matchesByDay[tab]
                    if (existing == list && !state.isLoadingMatches && !state.isRefreshingMatches && state.matchesError == null) {
                        state
                    } else {
                        val updatedMap = if (existing == list) state.matchesByDay else {
                            state.matchesByDay.toMutableMap().apply { put(tab, list) }
                        }
                        state.copy(
                            matchesByDay = updatedMap,
                            isLoadingMatches = false,
                            isRefreshingMatches = false,
                            matchesError = null
                        )
                    }
                }
            } catch (_: Exception) {
                _matchesState.update {
                    it.copy(
                        isLoadingMatches = false,
                        isRefreshingMatches = false,
                        matchesError = if (it.matchesByDay[tab].isNullOrEmpty()) {
                            "تعذر تحميل المباريات"
                        } else null
                    )
                }
            }
        }
    }

    fun loadStandings(leagueId: String?) {
        standingsJob?.cancel()
        standingsJob = viewModelScope.launch {
            _standingsState.update {
                it.copy(
                    selectedLeagueId = leagueId ?: it.selectedLeagueId,
                    isLoadingStandings = true,
                    standingsError = null
                )
            }
            try {
                val (leagues, rows) = SirTvRepository.fetchStandings(leagueId)
                _standingsState.update { state ->
                    val activeId = leagueId ?: state.selectedLeagueId ?: leagues.firstOrNull()?.id
                    state.copy(
                        standingsLeagues = if (leagues.isNotEmpty()) leagues else state.standingsLeagues,
                        selectedLeagueId = activeId,
                        standingsRows = rows,
                        isLoadingStandings = false,
                        standingsError = null
                    )
                }
            } catch (_: Exception) {
                _standingsState.update {
                    it.copy(
                        isLoadingStandings = false,
                        standingsError = "تعذر تحميل الترتيب"
                    )
                }
            }
        }
    }

    fun loadNews() {
        newsJob?.cancel()
        newsJob = viewModelScope.launch {
            _newsState.update { it.copy(isLoadingNews = true, newsError = null) }
            try {
                val articles = SirTvRepository.fetchNews()
                _newsState.update {
                    it.copy(
                        newsArticles = articles,
                        isLoadingNews = false,
                        newsError = null
                    )
                }
            } catch (_: Exception) {
                _newsState.update {
                    it.copy(
                        isLoadingNews = false,
                        newsError = "تعذر تحميل الأخبار"
                    )
                }
            }
        }
    }

    fun openArticle(article: NewsArticle) {
        _newsState.update { it.copy(selectedArticle = article) }
    }

    fun openSitePage(url: String) {
        sitePageJob?.cancel()
        sitePageJob = viewModelScope.launch {
            _sitePageState.update { SitePageUiState(isLoadingSitePage = true) }
            try {
                val page = SirTvRepository.fetchSitePage(url)
                _sitePageState.update { SitePageUiState(sitePage = page, isLoadingSitePage = false) }
            } catch (_: Exception) {
                _sitePageState.update {
                    SitePageUiState(
                        isLoadingSitePage = false,
                        sitePageError = "تعذر تحميل الصفحة"
                    )
                }
            }
        }
    }

    fun openMatch(match: Match) {
        matchDetailSyncJob?.cancel()
        resolveStreamJob?.cancel()
        resolveDetailsJob?.cancel()
        _matchDetailState.value = MatchDetailUiState(
            match = match,
            isResolvingStream = true,
            isLoadingDetails = match.externalMatchId != null
        )
        resolveStreamAndDetails(match)
        startMatchDetailSyncLoop(match)
    }

    fun refreshMatchStream() {
        val currentMatch = _matchDetailState.value.match ?: return
        resolveStreamJob?.cancel()
        resolveDetailsJob?.cancel()
        _matchDetailState.update {
            it.copy(
                isResolvingStream = true,
                streamError = null
            )
        }
        resolveStreamAndDetails(currentMatch)
    }

    fun selectStreamServer(index: Int) {
        if (_matchDetailState.value.selectedServerIndex == index) return
        _matchDetailState.update { it.copy(selectedServerIndex = index) }
    }

    fun closeMatchDetail() {
        matchDetailSyncJob?.cancel()
        resolveStreamJob?.cancel()
        resolveDetailsJob?.cancel()
    }

    private fun resolveStreamAndDetails(match: Match) {
        val initialExtId = match.externalMatchId
        resolveStreamJob = viewModelScope.launch {
            val resolution = SirTvRepository.resolveStreams(match.watchUrl, initialExtId)
            _matchDetailState.update {
                it.copy(
                    isResolvingStream = false,
                    servers = resolution.servers,
                    selectedServerIndex = 0,
                    streamError = resolution.errorMessage,
                    kooraApiBase = resolution.kooraApiBase
                )
            }
            if (initialExtId.isNullOrBlank() && !resolution.externalMatchId.isNullOrBlank()) {
                val details = SirTvRepository.fetchLiveGameDetails(resolution.kooraApiBase, resolution.externalMatchId)
                _matchDetailState.update {
                    it.copy(isLoadingDetails = false, gameDetails = details)
                }
            }
        }

        if (!initialExtId.isNullOrBlank()) {
            resolveDetailsJob = viewModelScope.launch {
                val details = SirTvRepository.fetchLiveGameDetails(
                    _matchDetailState.value.kooraApiBase,
                    initialExtId
                )
                _matchDetailState.update {
                    it.copy(isLoadingDetails = false, gameDetails = details)
                }
            }
        } else {
            _matchDetailState.update { it.copy(isLoadingDetails = false) }
        }
    }

    private fun startMatchDetailSyncLoop(match: Match) {
        val extId = match.externalMatchId ?: return
        matchDetailSyncJob = viewModelScope.launch {
            while (isActive) {
                delay(15_000L)
                val base = _matchDetailState.value.kooraApiBase
                val details = SirTvRepository.fetchLiveGameDetails(base, extId)
                if (details != null && details != _matchDetailState.value.gameDetails) {
                    _matchDetailState.update { it.copy(gameDetails = details) }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        autoSyncJob?.cancel()
        matchDetailSyncJob?.cancel()
        resolveStreamJob?.cancel()
        resolveDetailsJob?.cancel()
        standingsJob?.cancel()
        newsJob?.cancel()
        sitePageJob?.cancel()
        matchesJobs.values.forEach { it.cancel() }
    }
}
