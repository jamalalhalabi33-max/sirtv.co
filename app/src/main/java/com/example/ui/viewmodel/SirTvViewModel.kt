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

@Immutable
data class SirTvUiState(
    val selectedDayTab: MatchDayTab = MatchDayTab.TODAY,
    val matchesByDay: Map<MatchDayTab, List<Match>> = emptyMap(),
    val isLoadingMatches: Boolean = false,
    val isRefreshingMatches: Boolean = false,
    val matchesError: String? = null,
    val selectedLeagueFilter: String = "الكل",
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,

    val standingsLeagues: List<StandingLeague> = emptyList(),
    val selectedLeagueId: String? = null,
    val standingsRows: List<StandingRow> = emptyList(),
    val isLoadingStandings: Boolean = false,
    val standingsError: String? = null,

    val newsArticles: List<NewsArticle> = emptyList(),
    val isLoadingNews: Boolean = false,
    val newsError: String? = null,
    val selectedArticle: NewsArticle? = null,

    val sitePage: ParsedSitePage? = null,
    val isLoadingSitePage: Boolean = false,
    val sitePageError: String? = null,

    val matchDetail: MatchDetailUiState = MatchDetailUiState(),
    val isDarkTheme: Boolean = true
)

class SirTvViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(SirTvUiState())
    val uiState: StateFlow<SirTvUiState> = _uiState.asStateFlow()

    private var autoSyncJob: Job? = null
    private var matchDetailSyncJob: Job? = null

    init {
        loadMatches(MatchDayTab.TODAY, showLoader = true)
        loadStandings(null)
        loadNews()
        startAutoSyncLoop()
    }

    private fun startAutoSyncLoop() {
        autoSyncJob?.cancel()
        autoSyncJob = viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                if (_uiState.value.selectedDayTab == MatchDayTab.TODAY) {
                    loadMatches(MatchDayTab.TODAY, showLoader = false)
                }
            }
        }
    }

    fun toggleTheme() {
        _uiState.update { it.copy(isDarkTheme = !it.isDarkTheme) }
    }

    fun selectDayTab(tab: MatchDayTab) {
        val cached = _uiState.value.matchesByDay[tab]
        _uiState.update { it.copy(selectedDayTab = tab, selectedLeagueFilter = "الكل") }
        loadMatches(tab, showLoader = cached.isNullOrEmpty())
    }

    fun setLeagueFilter(filter: String) {
        if (_uiState.value.selectedLeagueFilter == filter) return
        _uiState.update { it.copy(selectedLeagueFilter = filter) }
    }

    fun setSearchActive(active: Boolean) {
        _uiState.update {
            it.copy(
                isSearchActive = active,
                searchQuery = if (!active) "" else it.searchQuery
            )
        }
    }

    fun setSearchQuery(query: String) {
        if (_uiState.value.searchQuery == query) return
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun refreshCurrentMatches() {
        loadMatches(_uiState.value.selectedDayTab, showLoader = false, isPullRefresh = true)
    }

    fun loadMatches(tab: MatchDayTab, showLoader: Boolean = true, isPullRefresh: Boolean = false) {
        viewModelScope.launch {
            if (showLoader || isPullRefresh) {
                _uiState.update {
                    it.copy(
                        isLoadingMatches = if (showLoader) true else it.isLoadingMatches,
                        isRefreshingMatches = isPullRefresh,
                        matchesError = null
                    )
                }
            }
            try {
                val list = SirTvRepository.fetchMatches(tab)
                _uiState.update { state ->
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
                _uiState.update {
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
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedLeagueId = leagueId ?: it.selectedLeagueId,
                    isLoadingStandings = true,
                    standingsError = null
                )
            }
            try {
                val (leagues, rows) = SirTvRepository.fetchStandings(leagueId)
                _uiState.update { state ->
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
                _uiState.update {
                    it.copy(
                        isLoadingStandings = false,
                        standingsError = "تعذر تحميل الترتيب"
                    )
                }
            }
        }
    }

    fun loadNews() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingNews = true, newsError = null) }
            try {
                val articles = SirTvRepository.fetchNews()
                _uiState.update {
                    it.copy(
                        newsArticles = articles,
                        isLoadingNews = false,
                        newsError = null
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingNews = false,
                        newsError = "تعذر تحميل الأخبار"
                    )
                }
            }
        }
    }

    fun openArticle(article: NewsArticle) {
        _uiState.update { it.copy(selectedArticle = article) }
    }

    fun openSitePage(url: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSitePage = true, sitePageError = null, sitePage = null) }
            try {
                val page = SirTvRepository.fetchSitePage(url)
                _uiState.update { it.copy(sitePage = page, isLoadingSitePage = false) }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingSitePage = false,
                        sitePageError = "تعذر تحميل الصفحة"
                    )
                }
            }
        }
    }

    fun openMatch(match: Match) {
        matchDetailSyncJob?.cancel()
        _uiState.update {
            it.copy(
                matchDetail = MatchDetailUiState(
                    match = match,
                    isResolvingStream = true,
                    isLoadingDetails = match.externalMatchId != null
                )
            )
        }
        resolveStreamAndDetails(match)
        startMatchDetailSyncLoop(match)
    }

    fun refreshMatchStream() {
        val currentMatch = _uiState.value.matchDetail.match ?: return
        _uiState.update {
            it.copy(
                matchDetail = it.matchDetail.copy(
                    isResolvingStream = true,
                    streamError = null
                )
            )
        }
        resolveStreamAndDetails(currentMatch)
    }

    fun selectStreamServer(index: Int) {
        if (_uiState.value.matchDetail.selectedServerIndex == index) return
        _uiState.update {
            it.copy(matchDetail = it.matchDetail.copy(selectedServerIndex = index))
        }
    }

    fun closeMatchDetail() {
        matchDetailSyncJob?.cancel()
    }

    private fun resolveStreamAndDetails(match: Match) {
        viewModelScope.launch {
            val resolution = SirTvRepository.resolveStreams(match.watchUrl, match.externalMatchId)
            _uiState.update { state ->
                state.copy(
                    matchDetail = state.matchDetail.copy(
                        isResolvingStream = false,
                        servers = resolution.servers,
                        selectedServerIndex = 0,
                        streamError = resolution.errorMessage,
                        kooraApiBase = resolution.kooraApiBase
                    )
                )
            }
            val extId = resolution.externalMatchId ?: match.externalMatchId
            if (!extId.isNullOrBlank()) {
                val details = SirTvRepository.fetchLiveGameDetails(resolution.kooraApiBase, extId)
                _uiState.update { state ->
                    state.copy(
                        matchDetail = state.matchDetail.copy(
                            isLoadingDetails = false,
                            gameDetails = details
                        )
                    )
                }
            } else {
                _uiState.update { state ->
                    state.copy(matchDetail = state.matchDetail.copy(isLoadingDetails = false))
                }
            }
        }
    }

    private fun startMatchDetailSyncLoop(match: Match) {
        val extId = match.externalMatchId ?: return
        matchDetailSyncJob = viewModelScope.launch {
            while (isActive) {
                delay(15_000L)
                val base = _uiState.value.matchDetail.kooraApiBase
                val details = SirTvRepository.fetchLiveGameDetails(base, extId)
                if (details != null && details != _uiState.value.matchDetail.gameDetails) {
                    _uiState.update { state ->
                        state.copy(
                            matchDetail = state.matchDetail.copy(gameDetails = details)
                        )
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        autoSyncJob?.cancel()
        matchDetailSyncJob?.cancel()
    }
}
