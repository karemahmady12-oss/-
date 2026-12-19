package com.example.domain

enum class AppLanguage(val code: String, val nativeLabel: String) {
    DARI("fa", "دری"),
    PASHTO("ps", "پښتو")
}

enum class ReliabilityTag {
    VERIFIED,
    DEVELOPING,
    ALLEGATION,
    OPINION;

    companion object {
        fun fromRaw(raw: String?): ReliabilityTag =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: DEVELOPING
    }
}

enum class ApprovalStatus {
    PENDING,
    APPROVED,
    NEEDS_CORRECTION,
    DUPLICATE_HIDDEN;

    companion object {
        fun fromRaw(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: APPROVED
    }
}

enum class NewsCategory(
    val id: String,
    val labelDari: String,
    val labelPashto: String,
    val labelEnglish: String
) {
    ALL("all", "همه اخبار", "ټول خبرونه", "All News"),
    POLITICS("politics", "سیاست افغانستان", "د افغانستان سیاست", "Afghanistan Politics"),
    ECONOMY("economy", "اقتصاد و تجارت", "اقتصاد او سوداګري", "Economy and Business"),
    EDUCATION("education", "معارف و تحصیلات", "پوهنه او لوړې زده‌کړې", "Education"),
    HEALTH("health", "صحت و تندرستی", "روغتیا", "Health"),
    PROVINCES("provinces", "ولایات و اخبار محلی", "ولایتونه او سیمه‌ییز خبرونه", "Provinces and Local News"),
    TECHNOLOGY("technology", "تکنالوژی", "ټکنالوژي", "Technology"),
    SPORTS("sports", "ورزش", "سپورت", "Sports"),
    INTERNATIONAL("international", "جهان و افغانستان", "نړیوال خبرونه (افغانستان)", "International News Related to Afghanistan");

    fun label(language: AppLanguage): String =
        if (language == AppLanguage.DARI) labelDari else labelPashto

    companion object {
        val selectableCategories: List<NewsCategory> = entries.filter { it != ALL }

        fun fromId(id: String?): NewsCategory =
            entries.firstOrNull { it.id == id?.lowercase() } ?: PROVINCES
    }
}

data class NewsArticle(
    val articleKey: String,
    val titleOriginal: String,
    val headlineDari: String,
    val headlinePashto: String,
    val rawExcerpt: String,
    val summaryDari: String,
    val summaryPashto: String,
    val sourceUrl: String,
    val publisher: String,
    val sourceLanguage: String,
    val categoryId: String,
    val imageUrl: String?,
    val imageAttribution: String?,
    val publishedAtEpoch: Long,
    val fetchedAtEpoch: Long,
    val reliabilityTag: ReliabilityTag,
    val approvalStatus: ApprovalStatus,
    val aiTranslated: Boolean,
    val translationReviewed: Boolean,
    val imageAttributionVerified: Boolean,
    val duplicateOfKey: String?,
    val editorialNote: String,
    val bookmarked: Boolean
) {
    fun displayHeadline(language: AppLanguage): String {
        val localized = if (language == AppLanguage.DARI) headlineDari else headlinePashto
        return localized.ifBlank { titleOriginal }
    }

    fun displaySummary(language: AppLanguage): String {
        val localized = if (language == AppLanguage.DARI) summaryDari else summaryPashto
        return localized.ifBlank { rawExcerpt }
    }

    val category: NewsCategory get() = NewsCategory.fromId(categoryId)
}

data class NewsSourceRecord(
    val id: String,
    val name: String,
    val feedUrl: String,
    val language: String,
    val enabled: Boolean,
    val attributionPolicy: String,
    val defaultCategoryId: String,
    val lastStatus: String = "",
    val lastItemCount: Int = 0
)

data class UpdateLogRecord(
    val id: String,
    val status: String,
    val fetchedCount: Int,
    val newArticlesCount: Int,
    val duplicatesSkipped: Int,
    val sourcesChecked: Int,
    val message: String,
    val timestampEpoch: Long
)

data class SyncReport(
    val success: Boolean,
    val fetchedCount: Int,
    val newArticlesCount: Int,
    val duplicatesSkipped: Int,
    val sourcesChecked: Int,
    val failedSources: List<String>,
    val message: String,
    val timestampEpoch: Long
)
