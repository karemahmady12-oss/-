package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.domain.ApprovalStatus
import com.example.domain.NewsArticle
import com.example.domain.NewsCategory
import com.example.domain.ReliabilityTag
import com.example.domain.SyncReport
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudAdminRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In is required before accessing cloud data.")

    private fun safeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "doc" }

    private fun <T> observeUserCollection(
        collectionName: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$collectionName"
        emitAll(
            db.collection("users").document(uid).collection(collectionName)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        clazz,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBookmarks(): Flow<List<CloudBookmark>> =
        observeUserCollection("bookmarks", CloudBookmark::class.java)

    fun observeNewsSources(): Flow<List<NewsSourceConfig>> =
        observeUserCollection("newsSources", NewsSourceConfig::class.java)

    fun observeCategories(): Flow<List<CategoryConfig>> =
        observeUserCollection("categories", CategoryConfig::class.java)

    fun observeEditorialOverrides(): Flow<List<EditorialOverride>> =
        observeUserCollection("editorialOverrides", EditorialOverride::class.java)

    fun observeUpdateLogs(): Flow<List<IngestionLogEntry>> =
        observeUserCollection("updateLogs", IngestionLogEntry::class.java)

    suspend fun saveBookmark(article: NewsArticle): Result<Unit> {
        val docId = safeDocId(article.articleKey)
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/bookmarks/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("bookmarks").document(docId)
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "articleKey" to article.articleKey.take(200),
                "title" to article.displayHeadline(com.example.domain.AppLanguage.DARI).ifBlank { article.titleOriginal }.take(500),
                "summaryDari" to article.summaryDari.take(2500),
                "summaryPashto" to article.summaryPashto.take(2500),
                "sourceUrl" to article.sourceUrl.take(1000),
                "publisher" to article.publisher.take(200),
                "categoryId" to article.categoryId.take(80),
                "imageUrl" to article.imageUrl?.take(1000),
                "imageAttribution" to article.imageAttribution?.take(400),
                "publishedAtEpoch" to article.publishedAtEpoch.coerceAtLeast(0L),
                "reliabilityTag" to article.reliabilityTag.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeBookmark(articleKey: String): Result<Unit> {
        val docId = safeDocId(articleKey)
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/bookmarks/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("bookmarks").document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertNewsSource(
        id: String,
        name: String,
        feedUrl: String,
        language: String,
        enabled: Boolean,
        attributionPolicy: String,
        defaultCategoryId: String,
        isUpdate: Boolean
    ): Result<Unit> {
        val docId = safeDocId(id)
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/newsSources/$docId"
        return try {
            val uid = requireUserId()
            require(name.isNotBlank() && name.length <= 120) { "Source name must be 1–120 characters." }
            require(feedUrl.startsWith("http") && feedUrl.length <= 1000) { "Feed URL must start with http(s)." }
            val ref = db.collection("users").document(uid).collection("newsSources").document(docId)
            path = ref.path
            val safeLang = if (language in listOf("en", "fa", "ps")) language else "en"
            if (isUpdate) {
                ref.update(
                    mapOf(
                        "name" to name.trim().take(120),
                        "feedUrl" to feedUrl.trim().take(1000),
                        "language" to safeLang,
                        "enabled" to enabled,
                        "attributionPolicy" to attributionPolicy.trim().take(400),
                        "defaultCategoryId" to defaultCategoryId.take(80),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "name" to name.trim().take(120),
                        "feedUrl" to feedUrl.trim().take(1000),
                        "language" to safeLang,
                        "enabled" to enabled,
                        "attributionPolicy" to attributionPolicy.trim().take(400),
                        "defaultCategoryId" to defaultCategoryId.take(80),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isUpdate) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNewsSource(id: String): Result<Unit> {
        val docId = safeDocId(id)
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/newsSources/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("newsSources").document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultCategoriesIfEmpty(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("categories")
            val existing = colRef.limit(1).get().await()
            if (!existing.isEmpty) return Result.success(Unit)
            NewsCategory.selectableCategories.forEachIndexed { index, cat ->
                colRef.document(safeDocId("cat_${cat.id}")).set(
                    mapOf(
                        "userId" to uid,
                        "slug" to cat.id,
                        "labelDari" to cat.labelDari,
                        "labelPashto" to cat.labelPashto,
                        "labelEnglish" to cat.labelEnglish,
                        "enabled" to true,
                        "sortOrder" to index.toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid ?: "unauth"}/categories")
            Result.failure(e)
        }
    }

    suspend fun updateCategoryEnabled(categoryDocId: String, enabled: Boolean): Result<Unit> {
        val docId = safeDocId(categoryDocId)
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/categories/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("categories").document(docId)
            path = ref.path
            ref.update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveEditorialOverride(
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
    ): Result<Unit> {
        val docId = safeDocId(articleKey)
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/editorialOverrides/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("editorialOverrides").document(docId)
            path = ref.path
            val snapshot = ref.get().await()
            if (snapshot.exists()) {
                val updateMap = mutableMapOf<String, Any?>(
                    "approvalStatus" to approvalStatus.name,
                    "translationReviewed" to translationReviewed,
                    "imageAttributionVerified" to imageAttributionVerified,
                    "reliabilityTag" to reliabilityTag.name,
                    "editorialNote" to editorialNote.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!headlineDari.isNullOrBlank()) updateMap["headlineDari"] = headlineDari.take(500)
                if (!headlinePashto.isNullOrBlank()) updateMap["headlinePashto"] = headlinePashto.take(500)
                if (!summaryDari.isNullOrBlank()) updateMap["summaryDari"] = summaryDari.take(2500)
                if (!summaryPashto.isNullOrBlank()) updateMap["summaryPashto"] = summaryPashto.take(2500)
                ref.update(updateMap.filterValues { it != null }).await()
            } else {
                val createMap = mapOf(
                    "userId" to uid,
                    "articleKey" to articleKey.take(200),
                    "headlineDari" to headlineDari?.takeIf { it.isNotBlank() }?.take(500),
                    "headlinePashto" to headlinePashto?.takeIf { it.isNotBlank() }?.take(500),
                    "summaryDari" to summaryDari?.takeIf { it.isNotBlank() }?.take(2500),
                    "summaryPashto" to summaryPashto?.takeIf { it.isNotBlank() }?.take(2500),
                    "approvalStatus" to approvalStatus.name,
                    "translationReviewed" to translationReviewed,
                    "imageAttributionVerified" to imageAttributionVerified,
                    "reliabilityTag" to reliabilityTag.name,
                    "editorialNote" to editorialNote.take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordCloudUpdateLog(report: SyncReport): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/updateLogs"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("updateLogs").document()
            path = ref.path
            val status = when {
                !report.success -> "FAILED"
                report.failedSources.isNotEmpty() -> "PARTIAL"
                else -> "SUCCESS"
            }
            ref.set(
                mapOf(
                    "userId" to uid,
                    "status" to status,
                    "fetchedCount" to report.fetchedCount.toLong().coerceIn(0L, 10000L),
                    "newArticlesCount" to report.newArticlesCount.toLong().coerceIn(0L, 10000L),
                    "duplicatesSkipped" to report.duplicatesSkipped.toLong().coerceIn(0L, 10000L),
                    "sourcesChecked" to report.sourcesChecked.toLong().coerceIn(0L, 1000L),
                    "message" to report.message.take(1000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
