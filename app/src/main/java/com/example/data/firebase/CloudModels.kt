package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudBookmark(
    @DocumentId val id: String = "",
    val userId: String = "",
    val articleKey: String = "",
    val title: String = "",
    val summaryDari: String = "",
    val summaryPashto: String = "",
    val sourceUrl: String = "",
    val publisher: String = "",
    val categoryId: String = "",
    val imageUrl: String? = null,
    val imageAttribution: String? = null,
    val publishedAtEpoch: Long = 0L,
    val reliabilityTag: String = "VERIFIED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NewsSourceConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val feedUrl: String = "",
    val language: String = "en",
    val enabled: Boolean = true,
    val attributionPolicy: String = "",
    val defaultCategoryId: String = "provinces",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CategoryConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val slug: String = "",
    val labelDari: String = "",
    val labelPashto: String = "",
    val labelEnglish: String = "",
    val enabled: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EditorialOverride(
    @DocumentId val id: String = "",
    val userId: String = "",
    val articleKey: String = "",
    val headlineDari: String? = null,
    val headlinePashto: String? = null,
    val summaryDari: String? = null,
    val summaryPashto: String? = null,
    val approvalStatus: String = "APPROVED",
    val translationReviewed: Boolean = false,
    val imageAttributionVerified: Boolean = false,
    val reliabilityTag: String = "VERIFIED",
    val editorialNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IngestionLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val status: String = "SUCCESS",
    val fetchedCount: Long = 0L,
    val newArticlesCount: Long = 0L,
    val duplicatesSkipped: Long = 0L,
    val sourcesChecked: Long = 0L,
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
