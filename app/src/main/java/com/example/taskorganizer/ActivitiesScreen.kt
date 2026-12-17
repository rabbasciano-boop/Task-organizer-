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
import kotlinx.coroutines.launch


private data class IndexedActivity(val task: OrganizerTask, val fields: List<String>)
private data class ActivityIndex(val source: List<OrganizerTask>, val labels: Map<String, String>, val entries: List<ActivityEntry>)

@Composable
internal fun ActivitiesScreen(
    tasks: List<OrganizerTask>, deletedTasks: List<OrganizerTask>, onAdd: () -> Unit,
    onToggle: (String) -> Unit, onEdit: (OrganizerTask) -> Unit, onDelete: (String) -> Unit,
    onRestore: (String) -> Unit, onPermanentlyDelete: (String) -> Unit,
    onRestoreMany: (Set<String>) -> Unit, onPermanentlyDeleteMany: (Set<String>) -> Unit,
    onDuplicate: (OrganizerTask) -> Unit = {}, customCategories: List<String> = emptyList(),
    customIcons: Map<String, String> = emptyMap(),
    onBatch: ((ActivityBatch, (ActivityDelta?, Boolean) -> Unit) -> Unit)? = null,
    onToggleSubtask: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onPostpone: (String, (TaskPostponement?, TaskPostponementResult) -> Unit) -> Unit = { _, _ -> },
    onUndoPostpone: (TaskPostponement, (TaskPostponementResult) -> Unit) -> Unit = { _, _ -> }
) {
    val resources = LocalResources.current
    val locale = organizerLocale(resources.configuration.locales[0])
    val today = java.time.LocalDate.now()
    var filters by rememberSaveable(stateSaver = activityFilterSaver) { mutableStateOf(ActivityFilters()) }
    var query by rememberSaveable { mutableStateOf("") }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var trashOpen by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Set<String>?>(null) }
    var categoryOpen by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var collapsed by remember { mutableStateOf(setOf(ActivityGroup.DONE)) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    androidx.activity.compose.BackHandler(selected.isNotEmpty()) { selected = emptySet() }
    val snapshot = tasks.toList()
    val labels = snapshot.map { it.category }.distinct().associateWith { categoryLabel(resources, it) }
    val index by produceState<ActivityIndex?>(null, snapshot, labels, today) {
        value = withContext(Dispatchers.Default) {
            ActivityIndex(snapshot, labels, snapshot.map { task ->
                coroutineContext.ensureActive()
                ActivityEntry(task, searchableTaskFields(task, labels.getValue(task.category)), groupActivity(task, today))
            })
        }
    }
    val current = index?.takeIf { it.source == snapshot && it.labels == labels }
    val entries = current?.entries.orEmpty()
    val filtered by produceState<List<ActivityEntry>?>(null, current, filters, query) {
        val source = current ?: return@produceState
        value = null
        if (query.isNotBlank()) delay(200)
        value = withContext(Dispatchers.Default) { source.entries.filter(activityMatches(filters, today, query)) }
    }
    val visible = if (current == null) null else filtered
    val categories = (snapshot.map { it.category } + customCategories).distinct().sorted()
    val months = snapshot.map { it.date.take(7) }.filter { it.length == 7 }.distinct().sortedDescending()
    val completed = snapshot.count { it.completed }
    fun change(action: ActivityBatch, message: Int) {
        onBatch?.invoke(action) { delta, ok ->
            selected = emptySet()
            scope.launch {
                val text = resources.getString(if (ok) message else R.string.act_alert_error)
                val result = snackbar.showSnackbar(text, if (delta != null) resources.getString(R.string.home_undo) else null,
                    duration = SnackbarDuration.Short)
                if (result == SnackbarResult.ActionPerformed && delta != null) onBatch.invoke(ActivityBatch.Undo(delta)) { restored, _ ->
                    if (restored == null) scope.launch { snackbar.showSnackbar(resources.getString(R.string.act_undo_error)) }
                }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                LazyPageColumn {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (selected.isNotEmpty()) {
                                TextButton({ selected = emptySet() }) { Text("×", color = Gold) }
                                Text(stringResource(R.string.act_selected, selected.size), Modifier.weight(1f), color = MainText, fontWeight = FontWeight.Bold)
                                TextButton({ selected = visible.orEmpty().map { it.task.id }.toSet() }) {
                                    Text(stringResource(R.string.activities_seleziona_tutto), color = Gold)
                                }
                            } else {
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(R.string.activities_attivita), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

                                }
                                Button(onClick = onAdd, contentPadding = PaddingValues(horizontal = 10.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)) { Text(stringResource(R.string.activities_nuova_attivita), fontSize = 12.sp, maxLines = 1) }
                                IconButton(onClick = { trashOpen = true }, enabled = deletedTasks.isNotEmpty()) {
                                    Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.activities_cestino_2, deletedTasks.size), tint = Gold)
                                }
                            }
                        }
                    }
                    item {
                        ActivitySummary(snapshot.size, completed, filters.status) { filters = filters.copy(status = it) }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { ActivitySearchField(query) { query = it } }
                            OutlinedButton(onClick = { filterOpen = true }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                                Icon(painterResource(R.drawable.act_filter), null, Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.act_filter))
                            }
                        }
                        ActivityFilterTags(filters) { filters = it }
                    }
                    if (visible == null) {
                        item { CircularProgressIndicator(modifier = Modifier.size(24.dp).testTag("activity_search_loading"), color = Gold) }
                    } else if (visible!!.isEmpty()) {
                        item {
                            if (query.isNotBlank()) EmptyState(stringResource(R.string.activity_search_no_results, query.trim()), stringResource(R.string.activity_search_no_results_hint))
                            else EmptyState(stringResource(R.string.activities_nessuna_attivita_trovata), stringResource(R.string.activities_prova_a_cambiare_i_filtri_oppure_aggiungi_una))
                        }
                    } else {
                        ActivityGroup.entries.forEach { group ->
                            val rows = visible!!.filter { it.group == group }.map { it.task }.sortedWith(activityOrder(filters.order, locale))
                            if (rows.isNotEmpty()) {
                                item(key = "group_${group.name}") {
                                    Row(Modifier.fillMaxWidth().clickable { collapsed = if (group in collapsed) collapsed - group else collapsed + group }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(painterResource(group.icon), null, Modifier.size(18.dp), tint = Gold)
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(group.title), color = MainText, fontWeight = FontWeight.Bold)
                                        Text("  ${rows.size}", color = SoftText)
                                        Spacer(Modifier.weight(1f))
                                        Text(if (group in collapsed) "⌄" else "⌃", color = SoftText)
                                    }
                                }
                                if (group !in collapsed || query.isNotBlank() || filters != ActivityFilters()) {
                                    items(rows, key = { it.id }) { task ->
                                        ActivityListCard(task, today, selected.isNotEmpty(), task.id in selected,
                                            onSelect = { selected = if (task.id in selected) selected - task.id else selected + task.id },
                                            onToggle = { onToggle(task.id) }, onEdit = { onEdit(task) },
                                            onDelete = { pendingDelete = setOf(task.id) }, onDuplicate = { onDuplicate(task) },
                                            onPostpone = { onPostpone(task.id) { postponement, result ->
                                                scope.launch {
                                                    if (postponement == null) {
                                                        snackbar.showSnackbar(resources.getString(if (result == TaskPostponementResult.ALREADY_COPIED) R.string.task_postpone_already_copied else R.string.task_postpone_failed))
                                                    } else {
                                                        val date = postponement.postponedCopy.date
                                                        val message = when {
                                                            result == TaskPostponementResult.REMINDER_ERROR -> resources.getString(R.string.task_postponed_reminder_failed)
                                                            date != today.plusDays(1).toString() -> resources.getString(R.string.task_postponed_for_date, formatDisplayDate(date, locale))
                                                            else -> resources.getString(R.string.task_postponed_tomorrow)
                                                        }
                                                        if (snackbar.showSnackbar(message, resources.getString(R.string.home_undo), duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                                                            onUndoPostpone(postponement) { undo -> scope.launch {
                                                                snackbar.showSnackbar(resources.getString(when (undo) {
                                                                    TaskPostponementResult.SUCCESS -> R.string.task_postpone_undone
                                                                    TaskPostponementResult.REMINDER_ERROR -> R.string.task_postpone_undone_reminder_failed
                                                                    else -> R.string.task_postpone_undo_failed
                                                                }))
                                                            } }
                                                        }
                                                    }
                                                }
                                            } },
                                            onStep = { step, checked -> onToggleSubtask(task.id, step, checked) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (selected.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton({ change(ActivityBatch.Complete(selected), R.string.act_done) }) { Text(stringResource(R.string.act_complete), color = Gold) }
                    TextButton({ categoryOpen = true }) { Text(stringResource(R.string.activities_filter_category), color = Gold) }
                    TextButton({ pendingDelete = selected }) { Text(stringResource(R.string.activities_elimina), color = Danger) }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = if (selected.isEmpty()) 8.dp else 60.dp))
    }
    if (filterOpen) ActivityFiltersSheet(filters, entries, today, query, categories, months,
        close = { filterOpen = false }, apply = { filters = it; filterOpen = false })
    if (categoryOpen) AlertDialog(onDismissRequest = { categoryOpen = false }, containerColor = CardBlue,
        title = { Text(stringResource(R.string.act_category), color = MainText) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            (listOf("Studio", "Personale", "Lavoro", "Esami") + customCategories).distinct().forEach { category ->
                Text(categoryLabel(resources, category), Modifier.fillMaxWidth().clickable {
                    change(ActivityBatch.Move(selected, category), R.string.act_updated); categoryOpen = false
                }.padding(12.dp), color = MainText)
            }
        } }, confirmButton = { TextButton({ categoryOpen = false }) { Text(stringResource(R.string.activities_annulla)) } })
    pendingDelete?.let { ids ->
        AlertDialog(onDismissRequest = { pendingDelete = null }, containerColor = CardBlue,
            title = { Text(stringResource(R.string.activities_eliminare_attivita), color = MainText) },
            text = { Text(stringResource(R.string.act_trash_many, ids.size), color = SoftText) },
            confirmButton = { TextButton({ if (onBatch != null) change(ActivityBatch.Trash(ids), R.string.act_trashed) else ids.forEach(onDelete); pendingDelete = null }) { Text(stringResource(R.string.activities_elimina), color = Danger) } },
            dismissButton = { TextButton({ pendingDelete = null }) { Text(stringResource(R.string.activities_annulla), color = SoftText) } })
    }
    if (trashOpen) TrashDialog(tasks = deletedTasks.sortedByDescending { it.createdAt }, onDismiss = { trashOpen = false },
        onRestore = onRestore, onPermanentlyDelete = onPermanentlyDelete,
        onRestoreMany = onRestoreMany, onPermanentlyDeleteMany = onPermanentlyDeleteMany)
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
