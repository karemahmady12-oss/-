package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppStrings
import com.example.core.SolarHijriCalendar
import com.example.domain.AppLanguage
import com.example.domain.ApprovalStatus
import com.example.domain.NewsArticle
import com.example.domain.NewsSourceRecord
import com.example.domain.ReliabilityTag
import com.example.domain.UpdateLogRecord
import com.example.ui.theme.AfghanCrimson
import com.example.ui.theme.StatusVerified
import com.example.ui.theme.StatusVerifiedBg

@Composable
fun AdminMetricCard(
    label: String,
    value: String,
    highlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = if (highlight) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AdminSourceCard(
    source: NewsSourceRecord,
    language: AppLanguage,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = source.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = source.feedUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(checked = source.enabled, onCheckedChange = onToggleEnabled)
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = AppStrings.delete.get(language),
                        tint = AfghanCrimson
                    )
                }
            }
            Text(
                text = source.attributionPolicy,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (source.lastStatus.isNotBlank()) {
                Text(
                    text = "${source.lastStatus} • ${source.lastItemCount} items (${source.language.uppercase()})",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (source.lastStatus == "OK") StatusVerified else AfghanCrimson
                )
            }
        }
    }
}

@Composable
fun AddSourceDialog(
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (name: String, url: String, lang: String, policy: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var feedLang by remember { mutableStateOf("en") }
    var policy by remember { mutableStateOf("Original summary only with publisher link.") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(AppStrings.addSource.get(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(AppStrings.sourceName.get(language)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(AppStrings.feedUrl.get(language)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("fa" to "دری", "ps" to "پښتو", "en" to "EN").forEach { (code, lbl) ->
                        FilterChip(
                            selected = feedLang == code,
                            onClick = { feedLang = code },
                            label = { Text(lbl) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = policy,
                    onValueChange = { policy = it },
                    label = { Text(AppStrings.attributionPolicy.get(language)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && url.startsWith("http")) {
                        onSave(name.trim(), url.trim(), feedLang, policy.trim())
                    }
                }
            ) { Text(AppStrings.save.get(language)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(AppStrings.cancel.get(language)) }
        }
    )
}

@Composable
fun AdminReviewArticleCard(
    article: NewsArticle,
    language: AppLanguage,
    onUpdateReview: (
        status: ApprovalStatus,
        translationReviewed: Boolean,
        imageVerified: Boolean,
        reliability: ReliabilityTag,
        note: String,
        headlineDari: String?,
        headlinePashto: String?,
        summaryDari: String?,
        summaryPashto: String?
    ) -> Unit
) {
    var editing by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (article.approvalStatus == ApprovalStatus.APPROVED) StatusVerifiedBg else MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = AppStrings.approvalLabel(article.approvalStatus, language),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (article.approvalStatus == ApprovalStatus.APPROVED) StatusVerified else AfghanCrimson,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                IconButton(onClick = { editing = true }) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit review",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = article.displayHeadline(language),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${article.publisher} • ${SolarHijriCalendar.formatDualDate(article.publishedAtEpoch, language, includeTime = false)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = (if (article.translationReviewed) "✓ " else "○ ") + AppStrings.translationReviewedLabel.get(language),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (article.translationReviewed) StatusVerified else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = (if (article.imageAttributionVerified) "✓ " else "○ ") + AppStrings.imageAttributionChecked.get(language),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (article.imageAttributionVerified) StatusVerified else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onUpdateReview(
                            ApprovalStatus.APPROVED, true, article.imageAttributionVerified,
                            article.reliabilityTag, article.editorialNote, null, null, null, null
                        )
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text(AppStrings.approve.get(language)) }

                OutlinedButton(
                    onClick = {
                        onUpdateReview(
                            ApprovalStatus.DUPLICATE_HIDDEN, article.translationReviewed,
                            article.imageAttributionVerified, article.reliabilityTag,
                            "Marked duplicate by editor", null, null, null, null
                        )
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text(AppStrings.markDuplicate.get(language), color = AfghanCrimson) }
            }
        }
    }

    if (editing) {
        var headlineDari by remember { mutableStateOf(article.headlineDari) }
        var headlinePashto by remember { mutableStateOf(article.headlinePashto) }
        var summaryDari by remember { mutableStateOf(article.summaryDari) }
        var summaryPashto by remember { mutableStateOf(article.summaryPashto) }
        var note by remember { mutableStateOf(article.editorialNote) }
        var transChecked by remember { mutableStateOf(article.translationReviewed) }
        var imgChecked by remember { mutableStateOf(article.imageAttributionVerified) }
        var status by remember { mutableStateOf(article.approvalStatus) }

        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(AppStrings.tabReview.get(language)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = headlineDari, onValueChange = { headlineDari = it }, label = { Text("عنوان دری") })
                    OutlinedTextField(value = headlinePashto, onValueChange = { headlinePashto = it }, label = { Text("پښتو سرلیک") })
                    OutlinedTextField(value = summaryDari, onValueChange = { summaryDari = it }, label = { Text("خلاصه دری") }, maxLines = 3)
                    OutlinedTextField(value = summaryPashto, onValueChange = { summaryPashto = it }, label = { Text("پښتو لنډیز") }, maxLines = 3)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("یادداشت ویراستار") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = transChecked, onCheckedChange = { transChecked = it })
                        Text(AppStrings.translationReviewedLabel.get(language), style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = imgChecked, onCheckedChange = { imgChecked = it })
                        Text(AppStrings.imageAttributionChecked.get(language), style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(ApprovalStatus.APPROVED, ApprovalStatus.NEEDS_CORRECTION).forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(AppStrings.approvalLabel(st, language)) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateReview(
                        status, transChecked, imgChecked, article.reliabilityTag,
                        note, headlineDari, headlinePashto, summaryDari, summaryPashto
                    )
                    editing = false
                }) { Text(AppStrings.save.get(language)) }
            },
            dismissButton = {
                TextButton(onClick = { editing = false }) { Text(AppStrings.cancel.get(language)) }
            }
        )
    }
}

@Composable
fun AdminLogCard(log: UpdateLogRecord, language: AppLanguage) {
    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = log.status,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = when (log.status) {
                        "SUCCESS" -> StatusVerified
                        "FAILED" -> AfghanCrimson
                        else -> MaterialTheme.colorScheme.primary
                    }
                )
                Text(
                    text = SolarHijriCalendar.formatDualDate(log.timestampEpoch, language),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = log.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Sources: ${log.sourcesChecked} • Fetched: ${log.fetchedCount} • New: ${log.newArticlesCount} • Duplicates: ${log.duplicatesSkipped}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AdminRunSyncButton(
    isSyncing: Boolean,
    language: AppLanguage,
    onRunSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onRunSync,
        enabled = !isSyncing,
        colors = ButtonDefaults.buttonColors(containerColor = AfghanCrimson),
        modifier = modifier.height(48.dp).testTag("admin_run_sync_button")
    ) {
        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(AppStrings.runSyncNow.get(language))
    }
}

@Composable
fun AdminAddSourceButton(
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(48.dp).testTag("admin_add_source_button")
    ) {
        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(AppStrings.addSource.get(language))
    }
}
