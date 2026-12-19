package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AppStrings
import com.example.data.firebase.attemptAutoSignIn
import com.example.domain.NewsArticle
import com.example.ui.components.AfghanNewsMasthead
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.ArticleDetailScreen
import com.example.ui.screens.BookmarksAndSettingsScreen
import com.example.ui.screens.HomeFeedScreen
import com.example.ui.theme.AfghanCrimson
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class RootDestination(
    val route: String,
    val iconSelected: ImageVector,
    val iconUnselected: ImageVector
) {
    FEED("feed", Icons.Filled.Home, Icons.Outlined.Home),
    CATEGORIES("categories", Icons.Filled.Category, Icons.Outlined.Category),
    SAVED("saved", Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder),
    ADMIN("admin", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
}

@Composable
fun AfghanNewsApp(
    newsViewModel: NewsViewModel = viewModel()
) {
    val state by newsViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language = state.language

    var currentRoute by remember { mutableStateOf(RootDestination.FEED) }
    var selectedArticleKey by remember { mutableStateOf<String?>(null) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Attempt silent auto sign-in for returning users (never blocks reading news)
    LaunchedEffect(Unit) {
        val credentialManager = CredentialManager.create(context)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope
        )
    }

    val shareArticle: (NewsArticle) -> Unit = { article ->
        val shareText = buildString {
            appendLine(article.displayHeadline(language))
            appendLine()
            val summary = article.displaySummary(language)
            if (summary.isNotBlank()) {
                appendLine(summary)
                appendLine()
            }
            appendLine("${AppStrings.sourceLabel.get(language)}: ${article.publisher}")
            append(article.sourceUrl)
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_TEXT, shareText)
            type = "text/plain"
        }
        context.startActivity(Intent.createChooser(sendIntent, AppStrings.share.get(language)))
    }

    // Enforce native RTL layout direction for both Dari and Pashto
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        val openArticle = selectedArticleKey?.let { key ->
            state.articles.firstOrNull { it.articleKey == key }
        }

        if (openArticle != null) {
            Scaffold(
                contentWindowInsets = WindowInsets.statusBars
            ) { innerPadding ->
                ArticleDetailScreen(
                    article = openArticle,
                    language = language,
                    lowDataMode = state.lowDataMode,
                    aiSummaryState = state.aiSummaryState,
                    onBack = {
                        selectedArticleKey = null
                        newsViewModel.clearAiError()
                    },
                    onToggleBookmark = { newsViewModel.toggleBookmark(openArticle) },
                    onShare = { shareArticle(openArticle) },
                    onGenerateAiSummary = { newsViewModel.generateBilingualSummary(openArticle) },
                    modifier = Modifier
                        .padding(innerPadding)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                )
            }
        } else {
            if (currentRoute != RootDestination.FEED) {
                BackHandler { currentRoute = RootDestination.FEED }
            }
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 840.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.statusBars,
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 4.dp
                            ) {
                                RootDestination.entries.forEach { dest ->
                                    val selected = currentRoute == dest
                                    val label = when (dest) {
                                        RootDestination.FEED -> AppStrings.navFeed.get(language)
                                        RootDestination.CATEGORIES -> AppStrings.navCategories.get(language)
                                        RootDestination.SAVED -> AppStrings.navSaved.get(language)
                                        RootDestination.ADMIN -> AppStrings.navAdmin.get(language)
                                    }
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentRoute = dest },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.iconSelected else dest.iconUnselected,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label, maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = AfghanCrimson,
                                            selectedTextColor = AfghanCrimson,
                                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                                        ),
                                        modifier = Modifier.testTag("nav_${dest.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                RootDestination.entries.forEach { dest ->
                                    val selected = currentRoute == dest
                                    val label = when (dest) {
                                        RootDestination.FEED -> AppStrings.navFeed.get(language)
                                        RootDestination.CATEGORIES -> AppStrings.navCategories.get(language)
                                        RootDestination.SAVED -> AppStrings.navSaved.get(language)
                                        RootDestination.ADMIN -> AppStrings.navAdmin.get(language)
                                    }
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentRoute = dest },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.iconSelected else dest.iconUnselected,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label, maxLines = 1) },
                                        modifier = Modifier.testTag("rail_${dest.route}")
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.fillMaxSize()) {
                            AfghanNewsMasthead(
                                language = language,
                                onLanguageSelected = { newsViewModel.setLanguage(it) }
                            )

                            when (currentRoute) {
                                RootDestination.FEED -> HomeFeedScreen(
                                    state = state,
                                    categoriesOnlyMode = false,
                                    onCategorySelected = { newsViewModel.selectCategory(it) },
                                    onSearchChanged = { newsViewModel.updateSearchQuery(it) },
                                    onRefresh = { newsViewModel.refreshNews() },
                                    onOpenArticle = { selectedArticleKey = it.articleKey },
                                    onToggleBookmark = { newsViewModel.toggleBookmark(it) },
                                    onShareArticle = shareArticle
                                )
                                RootDestination.CATEGORIES -> HomeFeedScreen(
                                    state = state,
                                    categoriesOnlyMode = true,
                                    onCategorySelected = { newsViewModel.selectCategory(it) },
                                    onSearchChanged = { newsViewModel.updateSearchQuery(it) },
                                    onRefresh = { newsViewModel.refreshNews() },
                                    onOpenArticle = { selectedArticleKey = it.articleKey },
                                    onToggleBookmark = { newsViewModel.toggleBookmark(it) },
                                    onShareArticle = shareArticle
                                )
                                RootDestination.SAVED -> BookmarksAndSettingsScreen(
                                    state = state,
                                    currentUser = currentUser,
                                    onAuthChanged = { currentUser = Firebase.auth.currentUser },
                                    onLanguageSelected = { newsViewModel.setLanguage(it) },
                                    onLowDataModeChanged = { newsViewModel.setLowDataMode(it) },
                                    onAutoRefreshChanged = { newsViewModel.setAutoRefreshMinutes(it) },
                                    onOpenArticle = { selectedArticleKey = it.articleKey },
                                    onToggleBookmark = { newsViewModel.toggleBookmark(it) },
                                    onShareArticle = shareArticle
                                )
                                RootDestination.ADMIN -> AdminDashboardScreen(
                                    feedState = state,
                                    newsViewModel = newsViewModel,
                                    currentUser = currentUser,
                                    onAuthChanged = { currentUser = Firebase.auth.currentUser }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
