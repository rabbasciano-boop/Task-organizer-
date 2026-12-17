package com.example.taskorganizer

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private data class IndexedActivity(val task: OrganizerTask, val fields: List<String>)
private data class ActivityIndex(val source: List<OrganizerTask>, val labels: Map<String, String>, val entries: List<IndexedActivity>)
private data class ActivitySearchResult(val index: ActivityIndex, val query: String, val month: String, val category: String, val status: String, val tasks: List<OrganizerTask>)
@Composable
fun ActivitiesScreen(
    tasks: List<OrganizerTask>,
    deletedTasks: List<OrganizerTask>,
    onAdd: () -> Unit,
    onToggle: (String) -> Unit,
    onEdit: (OrganizerTask) -> Unit,
    onDelete: (String) -> Unit,
    onRestore: (String) -> Unit,
    onPermanentlyDelete: (String) -> Unit,
    onRestoreMany: (Set<String>) -> Unit,
    onPermanentlyDeleteMany: (Set<String>) -> Unit,
    onDuplicate: (OrganizerTask) -> Unit = {}
) {
    val resources = LocalResources.current
    var selectedMonth by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("") }
    var selectedStatus by rememberSaveable { mutableStateOf("all") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filterOpen by rememberSaveable { mutableStateOf<String?>(null) }
    var taskToDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val taskToDelete = taskToDeleteId?.let { id -> tasks.firstOrNull { it.id == id } }
    var trashOpen by rememberSaveable { mutableStateOf(false) }
    val monthOptions = listOf("" to stringResource(R.string.activities_all_months)) + tasks.map { it.date.take(7) }.distinct().sorted().map { it to formatMonthKey(it, resources.configuration.locales[0] ?: Locale.ITALIAN) }
    val categoryOptions = listOf("" to stringResource(R.string.activities_all_categories)) + tasks.map { it.category to it.categoryIcon }
        .distinctBy { it.first }
        .sortedBy { it.first }
        .map { (category, icon) -> category to categoryDisplay(resources, category, icon) }
    val statusOptions = listOf("all" to stringResource(R.string.activities_status_all), "todo" to stringResource(R.string.activities_status_todo), "done" to stringResource(R.string.activities_status_done))
    val taskSnapshot = tasks.toList()
    val displayedCategories = taskSnapshot.map { it.category }.distinct().associateWith { categoryLabel(resources, it) }
    val index by produceState<ActivityIndex?>(null, taskSnapshot, displayedCategories) {
        value = null
        value = withContext(Dispatchers.Default) {
            val entries = taskSnapshot.sortedWith(compareBy<OrganizerTask> { it.completed }.thenBy { it.date }.thenBy { it.time ?: "99:99" }).map { task ->
                coroutineContext.ensureActive()
                IndexedActivity(task, searchableTaskFields(task, displayedCategories.getValue(task.category)))
            }
            ActivityIndex(taskSnapshot, displayedCategories, entries)
        }
    }
    val currentIndex = index?.takeIf { it.source == taskSnapshot && it.labels == displayedCategories }
    val result by produceState<ActivitySearchResult?>(null, currentIndex, selectedMonth, selectedCategory, selectedStatus, searchQuery) {
        val source = currentIndex ?: return@produceState
        if (searchQuery.isNotBlank()) delay(200)
        value = withContext(Dispatchers.Default) {
            val words = searchWords(searchQuery)
            val filtered = source.entries.mapNotNull { entry ->
                coroutineContext.ensureActive()
                val task = entry.task
                if ((selectedMonth.isBlank() || task.date.startsWith(selectedMonth)) &&
                    (selectedCategory.isBlank() || task.category == selectedCategory) &&
                    taskMatchesWords(entry.fields, words) &&
                    when (selectedStatus) { "todo" -> !task.completed; "done" -> task.completed; else -> true }) task else null
            }
            ActivitySearchResult(source, searchQuery, selectedMonth, selectedCategory, selectedStatus, filtered)
        }
    }
    val currentResult = result?.takeIf { it.index === currentIndex && it.query == searchQuery && it.month == selectedMonth && it.category == selectedCategory && it.status == selectedStatus }
    val sortedTasks = currentResult?.tasks.orEmpty()
    val completed = tasks.count { it.completed }

    LazyPageColumn {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.activities_attivita), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.activities_tutto_quello_che_devi_fare_in_un_unico_posto), color = SoftText)
                }
                IconButton(onClick = { trashOpen = true }, enabled = deletedTasks.isNotEmpty()) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.activities_cestino_2, deletedTasks.size), tint = if (deletedTasks.isNotEmpty()) Gold else SoftText.copy(alpha = .5f))
                }
            }
        }
        item { Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)) { Text(stringResource(R.string.activities_nuova_attivita), fontWeight = FontWeight.Bold) } }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(24.dp)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceAround) {
                    Stat("${tasks.size}", stringResource(R.string.activities_stat_total))
                    Stat("$completed", stringResource(R.string.activities_stat_done))
                    Stat("${tasks.size - completed}", stringResource(R.string.activities_stat_todo))
                }
            }
        }
        item { ActivitySearchField(searchQuery) { searchQuery = it } }
        item {
            val month = if (selectedMonth.isEmpty()) stringResource(R.string.activities_filter_month) else monthOptions.firstOrNull { it.first == selectedMonth }?.second ?: stringResource(R.string.activities_all_months)
            val category = if (selectedCategory.isEmpty()) stringResource(R.string.activities_filter_category) else categoryOptions.firstOrNull { it.first == selectedCategory }?.second ?: stringResource(R.string.activities_all_categories)
            val status = if (selectedStatus == "all") stringResource(R.string.activities_filter_status) else statusOptions.firstOrNull { it.first == selectedStatus }?.second ?: stringResource(R.string.activities_status_all)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (LocalDensity.current.fontScale > 1.3f || maxWidth < 300.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ActivityFilterChip(month, Modifier.fillMaxWidth()) { filterOpen = "month" }
                        ActivityFilterChip(category, Modifier.fillMaxWidth()) { filterOpen = "category" }
                        ActivityFilterChip(status, Modifier.fillMaxWidth()) { filterOpen = "status" }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ActivityFilterChip(month, Modifier.weight(1f)) { filterOpen = "month" }
                        ActivityFilterChip(category, Modifier.weight(1f)) { filterOpen = "category" }
                        ActivityFilterChip(status, Modifier.weight(1f)) { filterOpen = "status" }
                    }
                }
            }
        }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(stringResource(R.string.activity_list_heading), color = MainText, fontWeight = FontWeight.Bold); if (currentResult != null) Text(pluralStringResource(R.plurals.activities_attivita_mostrate, sortedTasks.size, sortedTasks.size), color = SoftText, fontSize = 12.sp) } }
        if (currentResult == null) {
            item { CircularProgressIndicator(modifier = Modifier.size(24.dp).testTag("activity_search_loading"), color = Gold) }
        } else if (sortedTasks.isEmpty()) {
            item {
                if (searchQuery.isNotBlank()) {
                    EmptyState(stringResource(R.string.activity_search_no_results, searchQuery.trim()), stringResource(R.string.activity_search_no_results_hint))
                } else {
                    EmptyState(stringResource(R.string.activities_nessuna_attivita_trovata), stringResource(R.string.activities_prova_a_cambiare_i_filtri_oppure_aggiungi_una))
                }
            }
        } else {
            items(sortedTasks, key = { it.id }) { task ->
                ActivityListCard(task, onToggle = { onToggle(task.id) }, onEdit = { onEdit(task) },
                    onDuplicate = { onDuplicate(task) }, onDelete = { taskToDeleteId = task.id })
            }
        }
    }
    filterOpen?.let { filter ->
        val title = when (filter) {
            "month" -> stringResource(R.string.activities_filter_month_title)
            "category" -> stringResource(R.string.activities_filter_category_title)
            else -> stringResource(R.string.activities_filter_status_title)
        }
        val options = when (filter) {
            "month" -> monthOptions
            "category" -> categoryOptions
            else -> statusOptions
        }
        AlertDialog(
            onDismissRequest = { filterOpen = null },
            containerColor = CardBlue,
            title = { Text(title, color = MainText) },
            text = {
                Column {
                    options.forEach { (value, label) ->
                        Text(label, color = MainText, modifier = Modifier.fillMaxWidth().clickable {
                            when (filter) {
                                "month" -> selectedMonth = value
                                "category" -> selectedCategory = value
                                else -> selectedStatus = value
                            }
                            filterOpen = null
                        }.padding(vertical = 12.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { filterOpen = null }) { Text(stringResource(R.string.activities_chiudi), color = Gold) } }
        )
    }
    taskToDelete?.let { task ->
        AlertDialog(
            onDismissRequest = { taskToDeleteId = null },
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.activities_eliminare_attivita), color = MainText) },
            text = { Text(stringResource(R.string.activities_vuoi_spostare_nel_cestino_potrai_ripristinarl, task.title), color = SoftText) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(task.id)
                    taskToDeleteId = null
                }) { Text(stringResource(R.string.activities_elimina), color = Danger) }
            },
            dismissButton = { TextButton(onClick = { taskToDeleteId = null }) { Text(stringResource(R.string.activities_annulla), color = SoftText) } }
        )
    }
    if (trashOpen) {
        TrashDialog(
            tasks = deletedTasks.sortedByDescending { it.createdAt },
            onDismiss = { trashOpen = false },
            onRestore = onRestore,
            onPermanentlyDelete = onPermanentlyDelete,
            onRestoreMany = onRestoreMany,
            onPermanentlyDeleteMany = onPermanentlyDeleteMany
        )
    }
}

@Composable
private fun ActivityFilterChip(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), shape = RoundedCornerShape(13.dp), colors = if (atelierCards) ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFF9FBFF)) else ButtonDefaults.outlinedButtonColors()) {
        Text(label, color = Gold, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TrashDialog(
    tasks: List<OrganizerTask>,
    onDismiss: () -> Unit,
    onRestore: (String) -> Unit,
    onPermanentlyDelete: (String) -> Unit,
    onRestoreMany: (Set<String>) -> Unit,
    onPermanentlyDeleteMany: (Set<String>) -> Unit
) {
    var permanentDeleteTask by remember { mutableStateOf<OrganizerTask?>(null) }
    var deleteSelectionConfirmation by remember { mutableStateOf<Set<String>?>(null) }
    var selectedTaskIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val currentIds = tasks.mapTo(mutableSetOf()) { it.id }
    val effectiveSelection = selectedTaskIds.intersect(currentIds)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBlue,
        title = { Text(stringResource(R.string.activities_cestino), color = MainText) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.activities_le_attivita_nel_cestino_possono_essere_ripris), color = SoftText, fontSize = 13.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { selectedTaskIds = if (effectiveSelection.size == currentIds.size) emptySet() else currentIds },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(if (effectiveSelection.size == currentIds.size && currentIds.isNotEmpty()) stringResource(R.string.activities_deseleziona) else stringResource(R.string.activities_seleziona_tutto), color = Gold, fontSize = 12.sp) }
                    if (effectiveSelection.isEmpty()) {
                        OutlinedButton(onClick = { deleteSelectionConfirmation = currentIds }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Text(stringResource(R.string.activities_elimina_tutto), color = Danger, fontSize = 12.sp)
                        }
                    }
                }
                if (effectiveSelection.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onRestoreMany(effectiveSelection); selectedTaskIds = emptySet() }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Text(stringResource(R.string.activities_ripristina_selezionate, effectiveSelection.size), color = Success, fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = { deleteSelectionConfirmation = effectiveSelection }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Text(stringResource(R.string.activities_elimina_selezionate, effectiveSelection.size), color = Danger, fontSize = 12.sp)
                        }
                    }
                }
                tasks.forEach { task ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (task.id in selectedTaskIds) Gold.copy(alpha = 0.18f) else CardBlueLight),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.clickable { selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id }
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Checkbox(checked = task.id in selectedTaskIds, onCheckedChange = { checked -> selectedTaskIds = if (checked) selectedTaskIds + task.id else selectedTaskIds - task.id })
                                Text(task.title, color = MainText, fontWeight = FontWeight.Bold)
                            }
                            Text("${formatDisplayDate(task.date, LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)}${formatTimeRange(task)?.let { " · $it" } ?: ""}", color = SoftText, fontSize = 12.sp)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                TextButton(onClick = { onRestore(task.id) }) { Text(stringResource(R.string.activities_ripristina), color = Success) }
                                TextButton(onClick = { permanentDeleteTask = task }) { Text(stringResource(R.string.activities_elimina), color = Danger) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.activities_chiudi), color = Gold) } }
    )
    permanentDeleteTask?.let { task ->
        AlertDialog(
            onDismissRequest = { permanentDeleteTask = null },
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.activities_eliminare_definitivamente), color = MainText) },
            text = { Text(stringResource(R.string.activities_non_potra_piu_essere_recuperata_dal_cestino, task.title), color = SoftText) },
            confirmButton = { TextButton(onClick = { onPermanentlyDelete(task.id); permanentDeleteTask = null }) { Text(stringResource(R.string.activities_elimina_definitivamente), color = Danger) } },
            dismissButton = { TextButton(onClick = { permanentDeleteTask = null }) { Text(stringResource(R.string.activities_annulla), color = SoftText) } }
        )
    }
    deleteSelectionConfirmation?.let { ids ->
        AlertDialog(
            onDismissRequest = { deleteSelectionConfirmation = null },
            containerColor = CardBlue,
            title = { Text(if (ids.size == tasks.size) stringResource(R.string.activities_eliminare_tutto_il_cestino) else stringResource(R.string.activities_eliminare_le_attivita_selezionate), color = MainText) },
            text = { Text(pluralStringResource(R.plurals.activities_le_attivita_selezionate_non_potranno_piu_esse, ids.size, ids.size), color = SoftText) },
            confirmButton = {
                TextButton(onClick = {
                    onPermanentlyDeleteMany(ids)
                    selectedTaskIds = emptySet()
                    deleteSelectionConfirmation = null
                    if (ids.size == tasks.size) onDismiss()
                }) { Text(stringResource(R.string.activities_elimina_definitivamente), color = Danger) }
            },
            dismissButton = { TextButton(onClick = { deleteSelectionConfirmation = null }) { Text(stringResource(R.string.activities_annulla), color = SoftText) } }
        )
    }
}
