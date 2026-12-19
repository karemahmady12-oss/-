package com.example.data.network

import android.text.Html
import android.util.Log
import android.util.Xml
import com.example.data.local.SourceEntity
import com.example.domain.NewsCategory
import com.example.domain.ReliabilityTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URI
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

private const val TAG = "RssNewsFetcher"

data class ParsedRssItem(
    val articleKey: String,
    val title: String,
    val excerpt: String,
    val sourceUrl: String,
    val publisher: String,
    val sourceLanguage: String,
    val categoryId: String,
    val imageUrl: String?,
    val imageAttribution: String?,
    val publishedAtEpoch: Long,
    val reliabilityTag: ReliabilityTag
)

data class SourceFetchResult(
    val sourceId: String,
    val sourceName: String,
    val success: Boolean,
    val items: List<ParsedRssItem>,
    val error: String? = null
)

class RssNewsFetcher {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchSource(source: SourceEntity): SourceFetchResult = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(source.feedUrl)
                .header(
                    "User-Agent",
                    "AfghanNewsReader/1.0 (+RSS-Aggregator; respects copyright and attribution)"
                )
                .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext SourceFetchResult(
                        sourceId = source.id,
                        sourceName = source.name,
                        success = false,
                        items = emptyList(),
                        error = "HTTP ${response.code}"
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext SourceFetchResult(
                        sourceId = source.id,
                        sourceName = source.name,
                        success = false,
                        items = emptyList(),
                        error = "Empty feed body"
                    )
                }
                val parsed = parseFeedXml(body, source)
                SourceFetchResult(
                    sourceId = source.id,
                    sourceName = source.name,
                    success = true,
                    items = parsed
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching ${source.name}: ${e.message}")
            SourceFetchResult(
                sourceId = source.id,
                sourceName = source.name,
                success = false,
                items = emptyList(),
                error = e.localizedMessage ?: "Network error"
            )
        }
    }

    internal fun parseFeedXml(xml: String, source: SourceEntity): List<ParsedRssItem> {
        val items = mutableListOf<ParsedRssItem>()
        val sanitizedXml = xml.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(sanitizedXml))

        var eventType = parser.eventType
        var inEntry = false
        var title = ""
        var link = ""
        var description = ""
        var pubDate = ""
        var imageUrl: String? = null
        var mediaCredit: String? = null
        var rawCategory = ""

        while (eventType != XmlPullParser.END_DOCUMENT) {
            val tagName = parser.name?.lowercase(Locale.US).orEmpty()
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    if (tagName == "item" || tagName == "entry") {
                        inEntry = true
                        title = ""
                        link = ""
                        description = ""
                        pubDate = ""
                        imageUrl = null
                        mediaCredit = null
                        rawCategory = ""
                    } else if (inEntry) {
                        when (tagName) {
                            "title" -> title = cleanHtml(safeNextText(parser))
                            "description", "summary", "content:encoded", "content" -> {
                                val text = safeNextText(parser)
                                if (description.isBlank() || tagName == "description" || tagName == "summary") {
                                    if (imageUrl == null) {
                                        imageUrl = extractFirstImageFromHtml(text)
                                    }
                                    description = cleanHtml(text).take(520)
                                }
                            }
                            "link" -> {
                                val href = parser.getAttributeValue(null, "href")
                                val rel = parser.getAttributeValue(null, "rel")
                                if (!href.isNullOrBlank() && (rel.isNullOrBlank() || rel == "alternate")) {
                                    link = href.trim()
                                } else {
                                    val inner = safeNextText(parser).trim()
                                    if (inner.startsWith("http")) link = inner
                                }
                            }
                            "pubdate", "published", "updated", "dc:date" -> {
                                if (pubDate.isBlank()) pubDate = safeNextText(parser).trim()
                            }
                            "category" -> {
                                val term = parser.getAttributeValue(null, "term")
                                val text = if (!term.isNullOrBlank()) term else safeNextText(parser)
                                rawCategory = "$rawCategory $text"
                            }
                            "media:content", "media:thumbnail", "enclosure" -> {
                                val url = parser.getAttributeValue(null, "url")
                                val type = parser.getAttributeValue(null, "type").orEmpty()
                                val isImage = tagName == "media:thumbnail" ||
                                    type.startsWith("image/") ||
                                    (url != null && IMAGE_EXT_REGEX.containsMatchIn(url))
                                if (isImage && !url.isNullOrBlank() && imageUrl == null && url.startsWith("http")) {
                                    imageUrl = url.trim()
                                }
                            }
                            "media:credit" -> {
                                mediaCredit = cleanHtml(safeNextText(parser)).take(120)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if ((tagName == "item" || tagName == "entry") && inEntry) {
                        inEntry = false
                        val normalizedLink = normalizeUrl(link)
                        if (title.isNotBlank() && normalizedLink.startsWith("http")) {
                            // Evaluate Afghanistan relevance for broad international feeds
                            val isBroadFeed = source.id.contains("bbc_persian") || source.id.contains("un_news")
                            val matchesAfghanistan = !isBroadFeed || containsAfghanistanKeyword("$title $description")
                            if (matchesAfghanistan) {
                                val parsedEpoch = parseRssDate(pubDate)
                                val categoryId = inferCategoryId("$title $description $rawCategory", source.defaultCategoryId)
                                val reliability = inferReliability("$title $description")
                                val attribution = if (imageUrl != null) {
                                    val credit = mediaCredit?.takeIf { it.isNotBlank() } ?: source.name
                                    "Photo: $credit"
                                } else {
                                    null
                                }
                                items.add(
                                    ParsedRssItem(
                                        articleKey = computeArticleKey(normalizedLink),
                                        title = title.take(360),
                                        excerpt = description.take(520),
                                        sourceUrl = normalizedLink,
                                        publisher = source.name,
                                        sourceLanguage = source.language,
                                        categoryId = categoryId,
                                        imageUrl = imageUrl,
                                        imageAttribution = attribution,
                                        publishedAtEpoch = parsedEpoch,
                                        reliabilityTag = reliability
                                    )
                                )
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return items.take(25)
    }

    private fun safeNextText(parser: XmlPullParser): String {
        return try {
            parser.nextText().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun cleanHtml(raw: String): String {
        val decoded = Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString()
        return decoded
            .replace('\u00A0', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractFirstImageFromHtml(html: String): String? {
        val match = IMG_SRC_REGEX.find(html) ?: return null
        val url = match.groupValues.getOrNull(1)?.trim() ?: return null
        return if (url.startsWith("https://") || url.startsWith("http://")) url else null
    }

    /**
     * Strict date parser — returns 0L when missing/invalid. Never invents publication dates.
     */
    private fun parseRssDate(rawDate: String): Long {
        if (rawDate.isBlank()) return 0L
        val cleaned = rawDate.trim()
        for (pattern in DATE_PATTERNS) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = true
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = fmt.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return 0L
    }

    companion object {
        private val IMAGE_EXT_REGEX = Regex("\\.(jpg|jpeg|png|webp)(\\?|$)", RegexOption.IGNORE_CASE)
        private val IMG_SRC_REGEX = Regex("<img[^>]+src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)

        private val DATE_PATTERNS = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "dd MMM yyyy HH:mm:ss Z",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd HH:mm:ss"
        )

        private val AFGHAN_KEYWORDS = listOf(
            "afghan", "kabul", "kandahar", "herat", "mazar", "balkh", "nangarhar",
            "jalalabad", "helmand", "taliban", "pajhwok", "afghanistan", "ghazni",
            "kunduz", "bamiyan", "panjshir", "badakhshan", "farah", "khost", "paktiya",
            "افغانستان", "کابل", "قندهار", "کندهار", "هرات", "بلخ", "مزار", "ننګرهار",
            "ننگرهار", "جلال‌آباد", "جلال اباد", "هلمند", "طالبان", "بدخشان", "بامیان",
            "پنجشیر", "خوست", "غزني", "غزنی", "کندز", "پکتیا", "فراه"
        )

        fun containsAfghanistanKeyword(text: String): Boolean {
            val lower = text.lowercase(Locale.US)
            return AFGHAN_KEYWORDS.any { lower.contains(it) }
        }

        fun normalizeUrl(rawUrl: String): String {
            return try {
                val uri = URI(rawUrl.trim())
                val query = uri.rawQuery
                    ?.split("&")
                    ?.filter { param ->
                        val key = param.substringBefore("=").lowercase(Locale.US)
                        !key.startsWith("utm_") && key != "fbclid" && key != "gclid"
                    }
                    ?.joinToString("&")
                    ?.takeIf { it.isNotBlank() }
                URI(
                    uri.scheme?.lowercase(Locale.US) ?: "https",
                    uri.authority?.lowercase(Locale.US),
                    uri.path?.trimEnd('/'),
                    query,
                    null
                ).toString()
            } catch (_: Exception) {
                rawUrl.trim().trimEnd('/')
            }
        }

        fun computeArticleKey(normalizedUrl: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(normalizedUrl.toByteArray())
            return digest.take(16).joinToString("") { "%02x".format(it) }
        }

        fun titleSimilarity(a: String, b: String): Double {
            val tokensA = tokenize(a)
            val tokensB = tokenize(b)
            if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0
            val intersection = tokensA.intersect(tokensB).size.toDouble()
            val union = tokensA.union(tokensB).size.toDouble()
            return if (union == 0.0) 0.0 else intersection / union
        }

        private fun tokenize(text: String): Set<String> =
            text.lowercase(Locale.US)
                .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
                .split(Regex("\\s+"))
                .filter { it.length >= 3 }
                .toSet()

        fun inferCategoryId(text: String, fallback: String): String {
            val t = text.lowercase(Locale.US)
            return when {
                containsAny(t, "cricket", "football", "soccer", "sport", "match", "tournament", "ورزش", "کرکت", "فوتبال", "لوبه", "سپورت") ->
                    NewsCategory.SPORTS.id
                containsAny(t, "tech", "ai", "cyber", "internet", "software", "telecom", "digital", "تکنالوژی", "ټکنالوژي", "انترنت", "دیجیتال") ->
                    NewsCategory.TECHNOLOGY.id
                containsAny(t, "health", "hospital", "polio", "vaccine", "doctor", "medical", "disease", "who", "صحت", "روغتیا", "شفاخانه", "روغتون", "واکسین", "ډاکټر") ->
                    NewsCategory.HEALTH.id
                containsAny(t, "school", "university", "education", "student", "teacher", "literacy", "معارف", "پوهنه", "مکتب", "ښوونځی", "پوهنتون", "دانشگاه", "زده‌کړې", "تحصیلات") ->
                    NewsCategory.EDUCATION.id
                containsAny(t, "economy", "trade", "business", "bank", "afghani", "currency", "export", "import", "mining", "investment", "اقتصاد", "تجارت", "سوداګري", "بانک", "صادرات", "واردات", "بازار") ->
                    NewsCategory.ECONOMY.id
                containsAny(t, "un ", "united nations", "unama", "washington", "beijing", "moscow", "islamabad", "tehran", "eu ", "diplomat", "sanction", "refugee", "سازمان ملل", "ملګري ملتونه", "پاکستان", "ایران", "امریکا", "روسیه", "چین", "مهاجرین", "کډوال") ->
                    NewsCategory.INTERNATIONAL.id
                containsAny(t, "parliament", "minister", "government", "policy", "cabinet", "decree", "politics", "سیاست", "حکومت", "وزارت", "وزیر", "فرمان", "دولت") ->
                    NewsCategory.POLITICS.id
                containsAny(t, "province", "herat", "kandahar", "balkh", "nangarhar", "kunduz", "bamiyan", "flood", "earthquake", "ولایت", "هرات", "کندهار", "بلخ", "ننګرهار", "سیلاب", "زلزله") ->
                    NewsCategory.PROVINCES.id
                else -> fallback
            }
        }

        fun inferReliability(text: String): ReliabilityTag {
            val t = text.lowercase(Locale.US)
            return when {
                containsAny(t, "opinion", "editorial", "commentary", "analysis", "دیدگاه", "تحلیل", "سرمقاله", "نظر", "شننه") ->
                    ReliabilityTag.OPINION
                containsAny(t, "allege", "claim", "accuse", "unconfirmed", "reportedly", "ادعا", "گفته می‌شود", "اتهام", "وايي") ->
                    ReliabilityTag.ALLEGATION
                containsAny(t, "breaking", "developing", "latest", "live", "عاجل", "تازه", "در حال تحول", "بیړنی") ->
                    ReliabilityTag.DEVELOPING
                else -> ReliabilityTag.VERIFIED
            }
        }

        private fun containsAny(haystack: String, vararg needles: String): Boolean =
            needles.any { haystack.contains(it) }
    }
}
