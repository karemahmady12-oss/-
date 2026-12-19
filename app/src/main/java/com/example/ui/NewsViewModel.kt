package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.NewsRepository
import com.example.data.ai.BilingualAiTranslator
import com.example.data.firebase.CloudAdminRepository
import com.example.data.local.AfghanNewsDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.SourceEntity
import com.example.data.local.UserPreferences
import com.example.domain.AppLanguage
import com.example.domain.ApprovalStatus
import com.example.domain.NewsArticle
import com.example.domain.NewsCategory
import com.example.domain.NewsSourceRecord
import com.example.domain.ReliabilityTag
import com.example.domain.SyncReport
import com.example.domain.UpdateLogRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface AiSummaryState {
    data object Idle : AiSummaryState
    data class Loading(val articleKey: String) : AiSummaryState
    data class Success(val articleKey: String) : AiSummaryState
    data class Error(val articleKey: String, val message: String) : AiSummaryState
}

data class NewsFeedUiState(
    val articles: List<NewsArticle> = emptyList(),
    val filteredArticles: List<NewsArticle> = emptyList(),
    val bookmarkedArticles: List<NewsArticle> = emptyList(),
    val featuredArticle: NewsArticle? = null,
    val sources: List<NewsSourceRecord> = emptyList(),
    val logs: List<UpdateLogRecord> = emptyList(),
    val selectedCategory: NewsCategory = NewsCategory.ALL,
    val searchQuery: String = "",
    val language: AppLanguage = AppLanguage.DARI,
    val lowDataMode: Boolean = false,
    val autoRefreshMinutes: Int = 30,
    val lastSuccessfulSyncEpoch: Long = 0L,
    val lastSyncFailed: Boolean = false,
    val lastSyncError: String = "",
    val dailyFreshCount: Int = 0,
    val isSyncing: Boolean = false,
    val lastSyncReport: SyncReport? = null,
    val aiSummaryState: AiSummaryState = AiSummaryState.Idle
)

class NewsViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val db = AfghanNewsDatabase.getInstance(application)
    private val preferencesRepository = PreferencesRepository(application)
    val newsRepository = NewsRepository(db.newsDao(), preferencesRepository)
    private val aiTranslator = BilingualAiTranslator()
    private val cloudAdminRepository by lazy { CloudAdminRepository(application) }

    private val _selectedCategory = MutableStateFlow(NewsCategory.ALL)
    private val _searchQuery = MutableStateFlow("")
    private val _isSyncing = MutableStateFlow(false)
    private val _lastSyncReport = MutableStateFlow<SyncReport?>(null)
    private val _aiSummaryState = MutableStateFlow<AiSummaryState>(AiSummaryState.Idle)

    private var schedulerJob: Job? = null

    private data class BaseInputs(
        val articles: List<NewsArticle>,
        val sources: List<NewsSourceRecord>,
        val logs: List<UpdateLogRecord>,
        val prefs: UserPreferences
    )

    private data class UiInputs(
        val category: NewsCategory,
        val query: String,
        val syncing: Boolean,
        val report: SyncReport?,
        val aiState: AiSummaryState
    )

    val uiState: StateFlow<NewsFeedUiState> = combine(
        combine(
            newsRepository.articlesFlow,
            newsRepository.sourcesFlow,
            newsRepository.updateLogsFlow,
            preferencesRepository.preferences
        ) { articles, sources, logs, prefs -> BaseInputs(articles, sources, logs, prefs) },
        combine(
            _selectedCategory,
            _searchQuery,
            _isSyncing,
            _lastSyncReport,
            _aiSummaryState
        ) { cat, q, syncing, report, aiState -> UiInputs(cat, q, syncing, report, aiState) }
    ) { base, ui ->
        val visible = base.articles.filter { it.approvalStatus != ApprovalStatus.DUPLICATE_HIDDEN }
        val filtered = visible.filter { article ->
            val catMatch = ui.category == NewsCategory.ALL || article.categoryId == ui.category.id
            val q = ui.query.trim().lowercase()
            val queryMatch = q.isEmpty() ||
                article.titleOriginal.lowercase().contains(q) ||
                article.headlineDari.lowercase().contains(q) ||
                article.headlinePashto.lowercase().contains(q) ||
                article.rawExcerpt.lowercase().contains(q) ||
                article.summaryDari.lowercase().contains(q) ||
                article.summaryPashto.lowercase().contains(q) ||
                article.publisher.lowercase().contains(q)
            catMatch && queryMatch
        }
        val dailyFresh = newsRepository.countTodayFreshArticles(visible)
        val featured = if (ui.category == NewsCategory.ALL && ui.query.isBlank()) {
            visible.firstOrNull { !it.imageUrl.isNullOrBlank() } ?: visible.firstOrNull()
        } else {
            null
        }
        NewsFeedUiState(
            articles = visible,
            filteredArticles = filtered,
            bookmarkedArticles = base.articles.filter { it.bookmarked },
            featuredArticle = featured,
            sources = base.sources,
            logs = base.logs,
            selectedCategory = ui.category,
            searchQuery = ui.query,
            language = base.prefs.language,
            lowDataMode = base.prefs.lowDataMode,
            autoRefreshMinutes = base.prefs.autoRefreshMinutes,
            lastSuccessfulSyncEpoch = base.prefs.lastSuccessfulSyncEpoch,
            lastSyncFailed = base.prefs.lastSyncFailed,
            lastSyncError = base.prefs.lastSyncError,
            dailyFreshCount = dailyFresh,
            isSyncing = ui.syncing,
            lastSyncReport = ui.report,
            aiSummaryState = ui.aiState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = NewsFeedUiState()
    )

    init {
        viewModelScope.launch {
            newsRepository.ensureDefaultSources()
            refreshNews()
        }
        startPeriodicScheduler(30)
    }

    private fun startPeriodicScheduler(intervalMinutes: Int) {
        schedulerJob?.cancel()
        schedulerJob = viewModelScope.launch {
            val intervalMs = intervalMinutes.coerceIn(10, 180) * 60_000L
            while (isActive) {
                delay(intervalMs)
                if (!_isSyncing.value) {
                    refreshNews()
                }
            }
        }
    }

    fun selectCategory(category: NewsCategory) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesRepository.setLanguage(language) }
    }

    fun setLowDataMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setLowDataMode(enabled) }
    }

    fun setAutoRefreshMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setAutoRefreshMinutes(minutes)
            startPeriodicScheduler(minutes)
        }
    }

    fun refreshNews() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val report = newsRepository.collectFreshNews()
                _lastSyncReport.value = report
                if (Firebase.auth.currentUser != null) {
                    cloudAdminRepository.recordCloudUpdateLog(report)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("NewsViewModel", "Refresh failed", e)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun toggleBookmark(article: NewsArticle) {
        viewModelScope.launch {
            val newState = !article.bookmarked
            newsRepository.toggleBookmark(article.articleKey, newState)
            if (Firebase.auth.currentUser != null) {
                if (newState) {
                    cloudAdminRepository.saveBookmark(article.copy(bookmarked = true))
                } else {
                    cloudAdminRepository.removeBookmark(article.articleKey)
                }
            }
        }
    }

    fun generateBilingualSummary(article: NewsArticle) {
        if (_aiSummaryState.value is AiSummaryState.Loading) return
        viewModelScope.launch {
            _aiSummaryState.value = AiSummaryState.Loading(article.articleKey)
            val result = aiTranslator.generateBilingualSummary(article)
            result.fold(
                onSuccess = { summary ->
                    newsRepository.saveAiTranslation(
                        articleKey = article.articleKey,
                        headlineDari = summary.headlineDari,
                        headlinePashto = summary.headlinePashto,
                        summaryDari = summary.summaryDari,
                        summaryPashto = summary.summaryPashto,
                        categoryId = summary.categoryId,
                        reliabilityTag = summary.reliabilityTag
                    )
                    _aiSummaryState.value = AiSummaryState.Success(article.articleKey)
                },
                onFailure = { error ->
                    _aiSummaryState.value = AiSummaryState.Error(
                        articleKey = article.articleKey,
                        message = error.localizedMessage ?: "Failed to generate bilingual summary."
                    )
                }
            )
        }
    }

    fun clearAiError() {
        _aiSummaryState.value = AiSummaryState.Idle
    }

    fun applyLocalEditorialReview(
        articleKey: String,
        status: ApprovalStatus,
        translationReviewed: Boolean,
        imageVerified: Boolean,
        reliabilityTag: ReliabilityTag,
        note: String,
        headlineDari: String? = null,
        headlinePashto: String? = null,
        summaryDari: String? = null,
        summaryPashto: String? = null
    ) {
        viewModelScope.launch {
            newsRepository.applyEditorialReview(
                articleKey = articleKey,
                status = status,
                translationReviewed = translationReviewed,
                imageVerified = imageVerified,
                reliabilityTag = reliabilityTag,
                note = note,
                headlineDari = headlineDari,
                headlinePashto = headlinePashto,
                summaryDari = summaryDari,
                summaryPashto = summaryPashto
            )
        }
    }

    fun upsertLocalSource(source: SourceEntity) {
        viewModelScope.launch { newsRepository.upsertSource(source) }
    }

    fun deleteLocalSource(id: String) {
        viewModelScope.launch { newsRepository.deleteSource(id) }
    }
}
