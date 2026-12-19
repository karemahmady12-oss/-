package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.AppStrings
import com.example.domain.NewsArticle
import com.example.domain.NewsCategory
import com.example.ui.NewsFeedUiState
import com.example.ui.components.DailyQuotaBanner
import com.example.ui.components.FeaturedBreakingCard
import com.example.ui.components.NewsArticleCard
import com.example.ui.theme.AfghanCrimson

@Composable
fun HomeFeedScreen(
    state: NewsFeedUiState,
    categoriesOnlyMode: Boolean,
    onCategorySelected: (NewsCategory) -> Unit,
    onSearchChanged: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenArticle: (NewsArticle) -> Unit,
    onToggleBookmark: (NewsArticle) -> Unit,
    onShareArticle: (NewsArticle) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = state.language
    val listArticles = if (state.featuredArticle != null && !categoriesOnlyMode) {
        state.filteredArticles.filter { it.articleKey != state.featuredArticle.articleKey }
    } else {
        state.filteredArticles
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 700.dp) 2 else 1

        Column(modifier = Modifier.fillMaxSize()) {
            if (state.isSyncing) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = AfghanCrimson
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Search Bar + Sync Action
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchChanged,
                            placeholder = {
                                Text(
                                    text = AppStrings.searchPlaceholder.get(language),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = AppStrings.searchPlaceholder.get(language)
                                )
                            },
                            trailingIcon = {
                                if (state.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChanged("") }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear search"
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("news_search_input")
                        )

                        IconButton(
                            onClick = onRefresh,
                            enabled = !state.isSyncing,
                            modifier = Modifier.testTag("refresh_feed_button")
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = AfghanCrimson
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = AppStrings.refreshNews.get(language),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Category Chips Row
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(NewsCategory.entries, key = { it.id }) { category ->
                            val selected = state.selectedCategory == category
                            FilterChip(
                                selected = selected,
                                onClick = { onCategorySelected(category) },
                                label = {
                                    Text(
                                        text = category.label(language),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("category_chip_${category.id}")
                            )
                        }
                    }
                }

                // Daily Quota & Sync Status Banner
                if (!categoriesOnlyMode) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        DailyQuotaBanner(
                            dailyFreshCount = state.dailyFreshCount,
                            language = language,
                            lastSyncEpoch = state.lastSuccessfulSyncEpoch,
                            lastSyncFailed = state.lastSyncFailed
                        )
                    }
                }

                // Featured Breaking News Hero
                if (state.featuredArticle != null && !categoriesOnlyMode) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        FeaturedBreakingCard(
                            article = state.featuredArticle,
                            language = language,
                            lowDataMode = state.lowDataMode,
                            onClick = { onOpenArticle(state.featuredArticle) },
                            onToggleBookmark = { onToggleBookmark(state.featuredArticle) },
                            onShare = { onShareArticle(state.featuredArticle) }
                        )
                    }
                }

                // Section Title
                if (listArticles.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text(
                                text = if (state.selectedCategory == NewsCategory.ALL) {
                                    AppStrings.latestNews.get(language)
                                } else {
                                    state.selectedCategory.label(language)
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Empty State
                if (listArticles.isEmpty() && (state.featuredArticle == null || categoriesOnlyMode)) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp, horizontal = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Article,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(56.dp)
                                )
                                Text(
                                    text = if (state.isSyncing) {
                                        AppStrings.syncingNow.get(language)
                                    } else {
                                        AppStrings.noArticlesTitle.get(language)
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                if (!state.isSyncing) {
                                    Text(
                                        text = AppStrings.noArticlesSubtitle.get(language),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Button(
                                        onClick = onRefresh,
                                        colors = ButtonDefaults.buttonColors(containerColor = AfghanCrimson),
                                        modifier = Modifier.testTag("empty_retry_sync_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(AppStrings.refreshNews.get(language))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(listArticles, key = { it.articleKey }) { article ->
                        NewsArticleCard(
                            article = article,
                            language = language,
                            lowDataMode = state.lowDataMode,
                            onClick = { onOpenArticle(article) },
                            onToggleBookmark = { onToggleBookmark(article) },
                            onShare = { onShareArticle(article) }
                        )
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
