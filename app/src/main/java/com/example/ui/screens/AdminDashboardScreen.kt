package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AppStrings
import com.example.core.SolarHijriCalendar
import com.example.data.firebase.CloudAdminRepository
import com.example.data.firebase.GoogleSignInButton
import com.example.data.firebase.signOutUser
import com.example.data.local.SourceEntity
import com.example.domain.NewsCategory
import com.example.ui.AdminViewModel
import com.example.ui.CloudUiState
import com.example.ui.NewsFeedUiState
import com.example.ui.NewsViewModel
import com.example.ui.theme.AfghanCrimson
import com.google.firebase.auth.FirebaseUser

private enum class AdminTab { OVERVIEW, SOURCES, CATEGORIES, REVIEW, LOGS }

@Composable
fun AdminDashboardScreen(
    feedState: NewsFeedUiState,
    newsViewModel: NewsViewModel,
    currentUser: FirebaseUser?,
    onAuthChanged: () -> Unit,
    modifier: Modifier = Modifier
) {
    val language = feedState.language
    if (currentUser == null) {
        AdminAuthGate(
            language = language,
            onAuthSuccess = onAuthChanged,
            modifier = modifier
        )
    } else {
        val uid = currentUser.uid
        key(uid) {
            val context = LocalContext.current
            val adminViewModel: AdminViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        AdminViewModel(CloudAdminRepository(context.applicationContext))
                    }
                }
            )
            AuthenticatedAdminContent(
                uid = uid,
                userLabel = currentUser.email ?: currentUser.displayName ?: uid,
                feedState = feedState,
                newsViewModel = newsViewModel,
                adminViewModel = adminViewModel,
                onSignOut = onAuthChanged,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun AdminAuthGate(
    language: com.example.domain.AppLanguage,
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    var authError by remember { mutableStateOf<String?>(null) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(14.dp).size(36.dp)
                    )
                }
                Text(
                    text = AppStrings.adminAuthRequiredTitle.get(language),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = AppStrings.adminAuthRequiredDesc.get(language),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                GoogleSignInButton(
                    label = AppStrings.signInWithGoogle.get(language),
                    onAuthSuccess = {
                        authError = null
                        onAuthSuccess()
                    },
                    onAuthError = { authError = it },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                )
                if (authError != null) {
                    Text(
                        text = authError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedAdminContent(
    uid: String,
    userLabel: String,
    feedState: NewsFeedUiState,
    newsViewModel: NewsViewModel,
    adminViewModel: AdminViewModel,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val language = feedState.language
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedTab by remember { mutableStateOf(AdminTab.OVERVIEW) }
    var showAddSourceDialog by remember { mutableStateOf(false) }

    val cloudSources by adminViewModel.sourcesState.collectAsStateWithLifecycle()
    val cloudCategories by adminViewModel.categoriesState.collectAsStateWithLifecycle()
    val cloudLogs by adminViewModel.logsState.collectAsStateWithLifecycle()
    val statusMessage by adminViewModel.statusMessage.collectAsStateWithLifecycle()

    val totalArticles = feedState.articles.size
    val duplicatesSkipped = feedState.logs.sumOf { it.duplicatesSkipped }
    val pendingReviews = feedState.articles.count { !it.translationReviewed }
    val verifiedImages = feedState.articles.count { it.imageAttributionVerified }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Header + Sign Out
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AppStrings.adminTitle.get(language),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${AppStrings.signedInAs.get(language)}: $userLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { signOutUser(credentialManager, scope, onSignOut) },
                    modifier = Modifier.testTag("admin_sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Logout,
                        contentDescription = AppStrings.signOut.get(language),
                        tint = AfghanCrimson
                    )
                }
            }
        }

        if (statusMessage != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        // Admin Section Tabs
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tabs = listOf(
                    AdminTab.OVERVIEW to AppStrings.tabOverview.get(language),
                    AdminTab.SOURCES to AppStrings.tabSources.get(language),
                    AdminTab.CATEGORIES to AppStrings.tabCategories.get(language),
                    AdminTab.REVIEW to AppStrings.tabReview.get(language),
                    AdminTab.LOGS to AppStrings.tabLogs.get(language)
                )
                items(tabs, key = { it.first.name }) { (tab, label) ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(label) },
                        modifier = Modifier.height(48.dp).testTag("admin_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        when (selectedTab) {
            AdminTab.OVERVIEW -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        AdminMetricCard(
                            label = AppStrings.totalArticles.get(language),
                            value = SolarHijriCalendar.toLocalizedDigits(totalArticles.toString()),
                            highlight = true,
                            modifier = Modifier.weight(1f)
                        )
                        AdminMetricCard(
                            label = AppStrings.dailyPublished.get(language),
                            value = "${SolarHijriCalendar.toLocalizedDigits(feedState.dailyFreshCount.toString())} / ۱۰",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        AdminMetricCard(
                            label = AppStrings.duplicatesSkipped.get(language),
                            value = SolarHijriCalendar.toLocalizedDigits(duplicatesSkipped.toString()),
                            modifier = Modifier.weight(1f)
                        )
                        AdminMetricCard(
                            label = AppStrings.pendingReview.get(language),
                            value = SolarHijriCalendar.toLocalizedDigits(pendingReviews.toString()),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        AdminMetricCard(
                            label = AppStrings.imageVerified.get(language),
                            value = SolarHijriCalendar.toLocalizedDigits(verifiedImages.toString()),
                            modifier = Modifier.weight(1f)
                        )
                        AdminMetricCard(
                            label = AppStrings.tabSources.get(language),
                            value = SolarHijriCalendar.toLocalizedDigits(feedState.sources.count { it.enabled }.toString()),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    AdminRunSyncButton(
                        isSyncing = feedState.isSyncing,
                        language = language,
                        onRunSync = { newsViewModel.refreshNews() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            AdminTab.SOURCES -> {
                item {
                    AdminAddSourceButton(
                        language = language,
                        onClick = { showAddSourceDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                items(feedState.sources, key = { it.id }) { source ->
                    val existsInCloud = (cloudSources as? CloudUiState.Success)
                        ?.data?.any { it.id == source.id } == true
                    AdminSourceCard(
                        source = source,
                        language = language,
                        onToggleEnabled = { enabled ->
                            newsViewModel.upsertLocalSource(
                                SourceEntity(
                                    id = source.id,
                                    name = source.name,
                                    feedUrl = source.feedUrl,
                                    language = source.language,
                                    enabled = enabled,
                                    attributionPolicy = source.attributionPolicy,
                                    defaultCategoryId = source.defaultCategoryId,
                                    lastStatus = source.lastStatus,
                                    lastItemCount = source.lastItemCount
                                )
                            )
                            adminViewModel.saveSource(
                                id = source.id,
                                name = source.name,
                                feedUrl = source.feedUrl,
                                language = source.language,
                                enabled = enabled,
                                attributionPolicy = source.attributionPolicy,
                                defaultCategoryId = source.defaultCategoryId,
                                isUpdate = existsInCloud
                            )
                        },
                        onDelete = {
                            newsViewModel.deleteLocalSource(source.id)
                            adminViewModel.deleteSource(source.id)
                        }
                    )
                }
            }

            AdminTab.CATEGORIES -> {
                when (val catState = cloudCategories) {
                    is CloudUiState.Loading -> {
                        items(NewsCategory.selectableCategories, key = { it.id }) { cat ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${cat.labelDari} | ${cat.labelPashto} (${cat.labelEnglish})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                    is CloudUiState.Error -> {
                        item {
                            Text(
                                text = catState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    is CloudUiState.Success -> {
                        items(catState.data.sortedBy { it.sortOrder }, key = { it.id }) { cat ->
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${cat.labelDari} / ${cat.labelPashto}",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = cat.labelEnglish,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = cat.enabled,
                                        onCheckedChange = { adminViewModel.toggleCategory(cat.id, it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AdminTab.REVIEW -> {
                items(feedState.articles.take(30), key = { it.articleKey }) { article ->
                    AdminReviewArticleCard(
                        article = article,
                        language = language,
                        onUpdateReview = { status, transReviewed, imgVerified, rel, note, hDari, hPashto, sDari, sPashto ->
                            newsViewModel.applyLocalEditorialReview(
                                articleKey = article.articleKey,
                                status = status,
                                translationReviewed = transReviewed,
                                imageVerified = imgVerified,
                                reliabilityTag = rel,
                                note = note,
                                headlineDari = hDari,
                                headlinePashto = hPashto,
                                summaryDari = sDari,
                                summaryPashto = sPashto
                            )
                            adminViewModel.saveEditorialReview(
                                articleKey = article.articleKey,
                                approvalStatus = status,
                                translationReviewed = transReviewed,
                                imageAttributionVerified = imgVerified,
                                reliabilityTag = rel,
                                editorialNote = note,
                                headlineDari = hDari,
                                headlinePashto = hPashto,
                                summaryDari = sDari,
                                summaryPashto = sPashto
                            )
                        }
                    )
                }
            }

            AdminTab.LOGS -> {
                item {
                    AdminRunSyncButton(
                        isSyncing = feedState.isSyncing,
                        language = language,
                        onRunSync = { newsViewModel.refreshNews() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (cloudLogs is CloudUiState.Error) {
                    item {
                        Text(
                            text = (cloudLogs as CloudUiState.Error).message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                items(feedState.logs, key = { it.id }) { log ->
                    AdminLogCard(log = log, language = language)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showAddSourceDialog) {
        AddSourceDialog(
            language = language,
            onDismiss = { showAddSourceDialog = false },
            onSave = { name, url, feedLang, policy ->
                val slug = "src_${System.currentTimeMillis()}"
                newsViewModel.upsertLocalSource(
                    SourceEntity(
                        id = slug,
                        name = name,
                        feedUrl = url,
                        language = feedLang,
                        enabled = true,
                        attributionPolicy = policy,
                        defaultCategoryId = NewsCategory.PROVINCES.id,
                        lastStatus = "",
                        lastItemCount = 0
                    )
                )
                adminViewModel.saveSource(
                    id = slug,
                    name = name,
                    feedUrl = url,
                    language = feedLang,
                    enabled = true,
                    attributionPolicy = policy,
                    defaultCategoryId = NewsCategory.PROVINCES.id,
                    isUpdate = false
                )
                showAddSourceDialog = false
            }
        )
    }
}
