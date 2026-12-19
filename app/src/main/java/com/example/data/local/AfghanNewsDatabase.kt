package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "articles")
data class ArticleEntity(
    @PrimaryKey val articleKey: String,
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
    val reliabilityTag: String,
    val approvalStatus: String,
    val aiTranslated: Boolean,
    val translationReviewed: Boolean,
    val imageAttributionVerified: Boolean,
    val duplicateOfKey: String?,
    val editorialNote: String,
    val bookmarked: Boolean
)

@Entity(tableName = "sources")
data class SourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val feedUrl: String,
    val language: String,
    val enabled: Boolean,
    val attributionPolicy: String,
    val defaultCategoryId: String,
    val lastStatus: String,
    val lastItemCount: Int
)

@Entity(tableName = "update_logs")
data class UpdateLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val status: String,
    val fetchedCount: Int,
    val newArticlesCount: Int,
    val duplicatesSkipped: Int,
    val sourcesChecked: Int,
    val message: String,
    val timestampEpoch: Long
)

@Dao
interface NewsDao {
    @Query("SELECT * FROM articles ORDER BY publishedAtEpoch DESC, fetchedAtEpoch DESC")
    fun observeAllArticles(): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles WHERE bookmarked = 1 ORDER BY publishedAtEpoch DESC")
    fun observeBookmarkedArticles(): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles")
    suspend fun getAllArticlesSnapshot(): List<ArticleEntity>

    @Query("SELECT * FROM articles WHERE articleKey = :key LIMIT 1")
    suspend fun getArticleByKey(key: String): ArticleEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNewArticles(items: List<ArticleEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArticle(item: ArticleEntity)

    @Query("UPDATE articles SET bookmarked = :bookmarked WHERE articleKey = :key")
    suspend fun setBookmarked(key: String, bookmarked: Boolean)

    @Query(
        """
        UPDATE articles
        SET headlineDari = :headlineDari,
            headlinePashto = :headlinePashto,
            summaryDari = :summaryDari,
            summaryPashto = :summaryPashto,
            categoryId = :categoryId,
            reliabilityTag = :reliabilityTag,
            aiTranslated = 1
        WHERE articleKey = :key
        """
    )
    suspend fun updateAiTranslation(
        key: String,
        headlineDari: String,
        headlinePashto: String,
        summaryDari: String,
        summaryPashto: String,
        categoryId: String,
        reliabilityTag: String
    )

    @Query(
        """
        UPDATE articles
        SET approvalStatus = :status,
            translationReviewed = :translationReviewed,
            imageAttributionVerified = :imageVerified,
            reliabilityTag = :reliabilityTag,
            editorialNote = :note,
            headlineDari = COALESCE(:headlineDari, headlineDari),
            headlinePashto = COALESCE(:headlinePashto, headlinePashto),
            summaryDari = COALESCE(:summaryDari, summaryDari),
            summaryPashto = COALESCE(:summaryPashto, summaryPashto)
        WHERE articleKey = :key
        """
    )
    suspend fun applyEditorialReview(
        key: String,
        status: String,
        translationReviewed: Boolean,
        imageVerified: Boolean,
        reliabilityTag: String,
        note: String,
        headlineDari: String?,
        headlinePashto: String?,
        summaryDari: String?,
        summaryPashto: String?
    )

    @Query("SELECT * FROM sources ORDER BY name ASC")
    fun observeSources(): Flow<List<SourceEntity>>

    @Query("SELECT * FROM sources")
    suspend fun getSourcesSnapshot(): List<SourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSource(source: SourceEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefaultSources(sources: List<SourceEntity>)

    @Query("DELETE FROM sources WHERE id = :id")
    suspend fun deleteSource(id: String)

    @Query("UPDATE sources SET lastStatus = :status, lastItemCount = :count WHERE id = :id")
    suspend fun updateSourceStatus(id: String, status: String, count: Int)

    @Query("SELECT * FROM update_logs ORDER BY timestampEpoch DESC LIMIT 50")
    fun observeUpdateLogs(): Flow<List<UpdateLogEntity>>

    @Insert
    suspend fun insertLog(log: UpdateLogEntity)
}

@Database(
    entities = [ArticleEntity::class, SourceEntity::class, UpdateLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AfghanNewsDatabase : RoomDatabase() {
    abstract fun newsDao(): NewsDao

    companion object {
        @Volatile
        private var INSTANCE: AfghanNewsDatabase? = null

        fun getInstance(context: Context): AfghanNewsDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AfghanNewsDatabase::class.java,
                    "afghan_news_offline.db"
                ).build().also { INSTANCE = it }
            }
    }
}
