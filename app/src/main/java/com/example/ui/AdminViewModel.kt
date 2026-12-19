package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.CategoryConfig
import com.example.data.firebase.CloudAdminRepository
import com.example.data.firebase.CloudBookmark
import com.example.data.firebase.EditorialOverride
import com.example.data.firebase.IngestionLogEntry
import com.example.data.firebase.NewsSourceConfig
import com.example.domain.ApprovalStatus
import com.example.domain.ReliabilityTag
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

class AdminViewModel(
    private val repository: CloudAdminRepository
) : ViewModel() {

    private fun <T> Flow<List<T>>.toCloudState(fallbackMessage: String): StateFlow<CloudUiState<List<T>>> =
        map<List<T>, CloudUiState<List<T>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(CloudUiState.Error(root.message ?: fallbackMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Loading
            )

    val sourcesState: StateFlow<CloudUiState<List<NewsSourceConfig>>> =
        repository.observeNewsSources().toCloudState("Failed to load cloud news sources.")

    val categoriesState: StateFlow<CloudUiState<List<CategoryConfig>>> =
        repository.observeCategories().toCloudState("Failed to load cloud categories.")

    val overridesState: StateFlow<CloudUiState<List<EditorialOverride>>> =
        repository.observeEditorialOverrides().toCloudState("Failed to load editorial reviews.")

    val logsState: StateFlow<CloudUiState<List<IngestionLogEntry>>> =
        repository.observeUpdateLogs().toCloudState("Failed to load update logs.")

    val bookmarksState: StateFlow<CloudUiState<List<CloudBookmark>>> =
        repository.observeBookmarks().toCloudState("Failed to load cloud bookmarks.")

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.seedDefaultCategoriesIfEmpty()
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun saveSource(
        id: String,
        name: String,
        feedUrl: String,
        language: String,
        enabled: Boolean,
        attributionPolicy: String,
        defaultCategoryId: String,
        isUpdate: Boolean
    ) {
        viewModelScope.launch {
            val result = repository.upsertNewsSource(
                id = id,
                name = name,
                feedUrl = feedUrl,
                language = language,
                enabled = enabled,
                attributionPolicy = attributionPolicy,
                defaultCategoryId = defaultCategoryId,
                isUpdate = isUpdate
            )
            _statusMessage.value = result.fold(
                onSuccess = { "Source saved to cloud." },
                onFailure = { it.localizedMessage ?: "Failed to save source." }
            )
        }
    }

    fun deleteSource(id: String) {
        viewModelScope.launch {
            val result = repository.deleteNewsSource(id)
            _statusMessage.value = result.fold(
                onSuccess = { "Source deleted." },
                onFailure = { it.localizedMessage ?: "Failed to delete source." }
            )
        }
    }

    fun toggleCategory(docId: String, enabled: Boolean) {
        viewModelScope.launch {
            val result = repository.updateCategoryEnabled(docId, enabled)
            result.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to update category."
            }
        }
    }

    fun saveEditorialReview(
        articleKey: String,
        approvalStatus: ApprovalStatus,
        translationReviewed: Boolean,
        imageAttributionVerified: Boolean,
        reliabilityTag: ReliabilityTag,
        editorialNote: String,
        headlineDari: String? = null,
        headlinePashto: String? = null,
        summaryDari: String? = null,
        summaryPashto: String? = null
    ) {
        viewModelScope.launch {
            val result = repository.saveEditorialOverride(
                articleKey = articleKey,
                approvalStatus = approvalStatus,
                translationReviewed = translationReviewed,
                imageAttributionVerified = imageAttributionVerified,
                reliabilityTag = reliabilityTag,
                editorialNote = editorialNote,
                headlineDari = headlineDari,
                headlinePashto = headlinePashto,
                summaryDari = summaryDari,
                summaryPashto = summaryPashto
            )
            _statusMessage.value = result.fold(
                onSuccess = { "Editorial review saved." },
                onFailure = { it.localizedMessage ?: "Failed to save review." }
            )
        }
    }
}
