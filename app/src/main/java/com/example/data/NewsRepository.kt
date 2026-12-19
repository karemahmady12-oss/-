package com.example.data

import com.example.core.SolarHijriCalendar
import com.example.data.local.ArticleEntity
import com.example.data.local.NewsDao
import com.example.data.local.PreferencesRepository
import com.example.data.local.SourceEntity
import com.example.data.local.UpdateLogEntity
import com.example.data.network.RssNewsFetcher
import com.example.domain.ApprovalStatus
import com.example.domain.NewsArticle
import com.example.domain.NewsCategory
import com.example.domain.NewsSourceRecord
import com.example.domain.ReliabilityTag
import com.example.domain.SyncReport
import com.example.domain.UpdateLogRecord
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NewsRepository(
    private val dao: NewsDao,
    private val preferencesRepository: PreferencesRepository,
    private val fetcher: RssNewsFetcher = RssNewsFetcher()
) {

    val articlesFlow: Flow<List<NewsArticle>> = dao.observeAllArticles().map { list ->
        list.map { it.toDomain() }
    }

    val bookmarkedArticlesFlow: Flow<List<NewsArticle>> = dao.observeBookmarkedArticles().map { list ->
        list.map { it.toDomain() }
    }

    val sourcesFlow: Flow<List<NewsSourceRecord>> = dao.observeSources().map { list ->
        list.map { it.toDomain() }
    }

    val updateLogsFlow: Flow<List<UpdateLogRecord>> = dao.observeUpdateLogs().map { list ->
        list.map {
            UpdateLogRecord(
                id = it.id.toString(),
                status = it.status,
                fetchedCount = it.fetchedCount,
                newArticlesCount = it.newArticlesCount,
                duplicatesSkipped = it.duplicatesSkipped,
                sourcesChecked = it.sourcesChecked,
                message = it.message,
                timestampEpoch = it.timestampEpoch
            )
        }
    }

    suspend fun ensureDefaultSources() {
        dao.insertDefaultSources(defaultAuthorizedSources())
    }

    suspend fun collectFreshNews(): SyncReport {
        ensureDefaultSources()
        val enabledSources = dao.getSourcesSnapshot().filter { it.enabled }
        val now = System.currentTimeMillis()
        if (enabledSources.isEmpty()) {
            val report = SyncReport(
                success = false,
                fetchedCount = 0,
                newArticlesCount = 0,
                duplicatesSkipped = 0,
                sourcesChecked = 0,
                failedSources = emptyList(),
                message = "No RSS sources enabled",
                timestampEpoch = now
            )
            preferencesRepository.recordSyncResult(false, now, report.message)
            return report
        }

        val fetchResults = coroutineScope {
            enabledSources.map { source ->
                async { fetcher.fetchSource(source) }
            }.awaitAll()
        }

        val existing = dao.getAllArticlesSnapshot()
        val existingKeys = existing.map { it.articleKey }.toMutableSet()
        val existingTitles = existing.map { it.titleOriginal to it.articleKey }.toMutableList()

        val newEntities = mutableListOf<ArticleEntity>()
        var fetchedTotal = 0
        var duplicatesSkipped = 0
        val failedSources = mutableListOf<String>()

        for (res in fetchResults) {
            if (!res.success) {
                failedSources.add("${res.sourceName} (${res.error ?: "error"})")
                dao.updateSourceStatus(res.sourceId, "ERR: ${res.error ?: "failed"}", 0)
                continue
            }
            dao.updateSourceStatus(res.sourceId, "OK", res.items.size)
            fetchedTotal += res.items.size
            for (item in res.items) {
                if (item.articleKey in existingKeys) {
                    duplicatesSkipped++
                    continue
                }
                val dupKey = existingTitles.firstOrNull { (otherTitle, _) ->
                    RssNewsFetcher.titleSimilarity(item.title, otherTitle) >= 0.72
                }?.second
                if (dupKey != null) {
                    duplicatesSkipped++
                    continue
                }

                existingKeys.add(item.articleKey)
                existingTitles.add(item.title to item.articleKey)

                val headlineDari = if (item.sourceLanguage == "fa") item.title else ""
                val headlinePashto = if (item.sourceLanguage == "ps") item.title else ""
                val summaryDari = if (item.sourceLanguage == "fa") item.excerpt else ""
                val summaryPashto = if (item.sourceLanguage == "ps") item.excerpt else ""

                newEntities.add(
                    ArticleEntity(
                        articleKey = item.articleKey,
                        titleOriginal = item.title,
                        headlineDari = headlineDari,
                        headlinePashto = headlinePashto,
                        rawExcerpt = item.excerpt,
                        summaryDari = summaryDari,
                        summaryPashto = summaryPashto,
                        sourceUrl = item.sourceUrl,
                        publisher = item.publisher,
                        sourceLanguage = item.sourceLanguage,
                        categoryId = item.categoryId,
                        imageUrl = item.imageUrl,
                        imageAttribution = item.imageAttribution,
                        publishedAtEpoch = item.publishedAtEpoch,
                        fetchedAtEpoch = now,
                        reliabilityTag = item.reliabilityTag.name,
                        approvalStatus = ApprovalStatus.APPROVED.name,
                        aiTranslated = false,
                        translationReviewed = false,
                        imageAttributionVerified = !item.imageAttribution.isNullOrBlank(),
                        duplicateOfKey = null,
                        editorialNote = "",
                        bookmarked = false
                    )
                )
            }
        }

        val insertedIds = if (newEntities.isNotEmpty()) dao.insertNewArticles(newEntities) else emptyList()
        val newlyInsertedCount = insertedIds.count { it != -1L }
        val succeededSources = fetchResults.count { it.success }
        val overallSuccess = succeededSources > 0

        val status = when {
            succeededSources == 0 -> "FAILED"
            failedSources.isNotEmpty() -> "PARTIAL"
            else -> "SUCCESS"
        }

        val message = when (status) {
            "SUCCESS" -> "Checked $succeededSources sources • $newlyInsertedCount new • $duplicatesSkipped duplicates skipped"
            "PARTIAL" -> "$succeededSources/${enabledSources.size} sources OK • $newlyInsertedCount new • Failed: ${failedSources.joinToString(", ")}"
            else -> "All sources failed: ${failedSources.joinToString(", ")}"
        }

        dao.insertLog(
            UpdateLogEntity(
                status = status,
                fetchedCount = fetchedTotal,
                newArticlesCount = newlyInsertedCount,
                duplicatesSkipped = duplicatesSkipped,
                sourcesChecked = enabledSources.size,
                message = message,
                timestampEpoch = now
            )
        )

        preferencesRepository.recordSyncResult(
            success = overallSuccess,
            timestampEpoch = now,
            errorMessage = if (overallSuccess) "" else message
        )

        return SyncReport(
            success = overallSuccess,
            fetchedCount = fetchedTotal,
            newArticlesCount = newlyInsertedCount,
            duplicatesSkipped = duplicatesSkipped,
            sourcesChecked = enabledSources.size,
            failedSources = failedSources,
            message = message,
            timestampEpoch = now
        )
    }

    suspend fun toggleBookmark(articleKey: String, bookmarked: Boolean) {
        dao.setBookmarked(articleKey, bookmarked)
    }

    suspend fun saveAiTranslation(
        articleKey: String,
        headlineDari: String,
        headlinePashto: String,
        summaryDari: String,
        summaryPashto: String,
        categoryId: String,
        reliabilityTag: ReliabilityTag
    ) {
        dao.updateAiTranslation(
            key = articleKey,
            headlineDari = headlineDari,
            headlinePashto = headlinePashto,
            summaryDari = summaryDari,
            summaryPashto = summaryPashto,
            categoryId = categoryId,
            reliabilityTag = reliabilityTag.name
        )
    }

    suspend fun applyEditorialReview(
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
        dao.applyEditorialReview(
            key = articleKey,
            status = status.name,
            translationReviewed = translationReviewed,
            imageVerified = imageVerified,
            reliabilityTag = reliabilityTag.name,
            note = note,
            headlineDari = headlineDari,
            headlinePashto = headlinePashto,
            summaryDari = summaryDari,
            summaryPashto = summaryPashto
        )
    }

    suspend fun upsertSource(source: SourceEntity) = dao.upsertSource(source)
    suspend fun deleteSource(id: String) = dao.deleteSource(id)

    fun countTodayFreshArticles(articles: List<NewsArticle>): Int {
        val now = System.currentTimeMillis()
        return articles.count {
            it.approvalStatus != ApprovalStatus.DUPLICATE_HIDDEN &&
                SolarHijriCalendar.isSameKabulDay(it.publishedAtEpoch, now)
        }
    }

    private fun ArticleEntity.toDomain() = NewsArticle(
        articleKey = articleKey,
        titleOriginal = titleOriginal,
        headlineDari = headlineDari,
        headlinePashto = headlinePashto,
        rawExcerpt = rawExcerpt,
        summaryDari = summaryDari,
        summaryPashto = summaryPashto,
        sourceUrl = sourceUrl,
        publisher = publisher,
        sourceLanguage = sourceLanguage,
        categoryId = categoryId,
        imageUrl = imageUrl,
        imageAttribution = imageAttribution,
        publishedAtEpoch = publishedAtEpoch,
        fetchedAtEpoch = fetchedAtEpoch,
        reliabilityTag = ReliabilityTag.fromRaw(reliabilityTag),
        approvalStatus = ApprovalStatus.fromRaw(approvalStatus),
        aiTranslated = aiTranslated,
        translationReviewed = translationReviewed,
        imageAttributionVerified = imageAttributionVerified,
        duplicateOfKey = duplicateOfKey,
        editorialNote = editorialNote,
        bookmarked = bookmarked
    )

    private fun SourceEntity.toDomain() = NewsSourceRecord(
        id = id,
        name = name,
        feedUrl = feedUrl,
        language = language,
        enabled = enabled,
        attributionPolicy = attributionPolicy,
        defaultCategoryId = defaultCategoryId,
        lastStatus = lastStatus,
        lastItemCount = lastItemCount
    )

    companion object {
        fun defaultAuthorizedSources(): List<SourceEntity> = listOf(
            SourceEntity(
                id = "bbc_persian_afg",
                name = "BBC Persian (دری)",
                feedUrl = "https://feeds.bbci.co.uk/persian/rss.xml",
                language = "fa",
                enabled = true,
                attributionPolicy = "Public RSS headline & short excerpt summary with original publisher link.",
                defaultCategoryId = NewsCategory.INTERNATIONAL.id,
                lastStatus = "",
                lastItemCount = 0
            ),
            SourceEntity(
                id = "bbc_pashto",
                name = "BBC Pashto (پښتو)",
                feedUrl = "https://feeds.bbci.co.uk/pashto/rss.xml",
                language = "ps",
                enabled = true,
                attributionPolicy = "Public RSS headline & short excerpt summary with original publisher link.",
                defaultCategoryId = NewsCategory.POLITICS.id,
                lastStatus = "",
                lastItemCount = 0
            ),
            SourceEntity(
                id = "pajhwok_en",
                name = "Pajhwok Afghan News",
                feedUrl = "https://pajhwok.com/feed/",
                language = "en",
                enabled = true,
                attributionPolicy = "Original summary only — do not reproduce full copyrighted reports.",
                defaultCategoryId = NewsCategory.PROVINCES.id,
                lastStatus = "",
                lastItemCount = 0
            ),
            SourceEntity(
                id = "tolonews_en",
                name = "TOLOnews",
                feedUrl = "https://tolonews.com/rss",
                language = "en",
                enabled = true,
                attributionPolicy = "Public RSS summary with attribution link to tolonews.com.",
                defaultCategoryId = NewsCategory.POLITICS.id,
                lastStatus = "",
                lastItemCount = 0
            ),
            SourceEntity(
                id = "ariana_news",
                name = "Ariana News",
                feedUrl = "https://www.ariananews.af/feed/",
                language = "en",
                enabled = true,
                attributionPolicy = "Original summary with credit and link to ariananews.af.",
                defaultCategoryId = NewsCategory.ECONOMY.id,
                lastStatus = "",
                lastItemCount = 0
            ),
            SourceEntity(
                id = "reliefweb_afg",
                name = "ReliefWeb Afghanistan (UN OCHA)",
                feedUrl = "https://reliefweb.int/updates/rss.xml?primary_country=13",
                language = "en",
                enabled = true,
                attributionPolicy = "UN humanitarian RSS updates; attribute issuing agency and original URL.",
                defaultCategoryId = NewsCategory.HEALTH.id,
                lastStatus = "",
                lastItemCount = 0
            ),
            SourceEntity(
                id = "un_news_afg",
                name = "UN News",
                feedUrl = "https://news.un.org/feed/subscribe/en/news/region/middle-east/feed/rss.xml",
                language = "en",
                enabled = true,
                attributionPolicy = "Public UN RSS feed filtered for Afghanistan coverage.",
                defaultCategoryId = NewsCategory.INTERNATIONAL.id,
                lastStatus = "",
                lastItemCount = 0
            )
        )
    }
}
