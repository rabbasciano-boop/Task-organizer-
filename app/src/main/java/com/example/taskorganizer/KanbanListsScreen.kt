package com.example.taskorganizer

import androidx.compose.ui.res.stringResource

import androidx.compose.foundation.layout.*

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
private data class KanbanColumn(val id: String, val label: Int, val icon: String)

private val KanbanColumns = listOf(
    KanbanColumn("todo", R.string.kanban_column_todo, "📥"),
    KanbanColumn("shopping", R.string.kanban_column_shopping, "🛒"),
    KanbanColumn("doing", R.string.kanban_column_doing, "⚡"),
    KanbanColumn("done", R.string.kanban_column_done, "✓")
)
private val KanbanStageIds = KanbanColumns.mapTo(mutableSetOf()) { it.id }

private fun kanbanStageOf(item: OrganizerListItem): String = when {
    item.completed -> "done"
    item.kanbanStage in KanbanStageIds -> item.kanbanStage
    item.listType == "shopping" -> "shopping"
    else -> "todo"
}

@Composable
fun KanbanListsScreen(
    items: List<OrganizerListItem>,
    onAdd: (OrganizerListItem) -> Unit,
    onChange: (OrganizerListItem) -> Unit,
    onDelete: (OrganizerListItem) -> Unit
) {
    val amountLocale = organizerLocale(LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)
    var activeColumn by rememberSaveable { mutableStateOf("todo") }
    var title by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }
    var deleteCandidate by remember { mutableStateOf<OrganizerListItem?>(null) }
    val active = KanbanColumns.first { it.id == activeColumn }
    val emptyError = stringResource(R.string.kanban_error_empty)
    val amountError = stringResource(R.string.kanban_error_amount)
    val visibleItems = items.filter { kanbanStageOf(it) == activeColumn }.sortedByDescending { it.createdAt }

    // The window already resizes for the IME here. Avoid adding a second bottom inset,
    // which previously left an unnecessary empty area above the keyboard.
    PageColumn(keyboardPadding = false) {
        Text(stringResource(R.string.kanban_lists_liste_e_spesa), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            KanbanColumns.forEach { column ->
                val selected = column.id == activeColumn
                val count = items.count { kanbanStageOf(it) == column.id }
                TextButton(
                    onClick = { activeColumn = column.id; error = "" },
                    modifier = Modifier.weight(1f).background(if (selected) Gold else CardBlue, RoundedCornerShape(14.dp)).padding(vertical = 4.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(column.icon, fontSize = 14.sp)
                        Text(stringResource(column.label), color = if (selected) NightBlue else SoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text(count.toString(), color = if (selected) NightBlue else MainText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(20.dp)) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(stringResource(R.string.kanban_lists_aggiungi_in, active.icon, stringResource(active.label)), color = MainText, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text(if (activeColumn == "shopping") stringResource(R.string.kanban_lists_cosa_devi_comprare) else stringResource(R.string.kanban_lists_scrivi_una_nuova_voce)) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = compactEditorFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (activeColumn == "shopping") {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        placeholder = { Text(stringResource(R.string.kanban_lists_spesa_prevista_facoltativa)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(18.dp),
                        colors = compactEditorFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (error.isNotBlank()) Text(error, color = Danger, fontSize = 12.sp)
                Button(
                    onClick = {
                        val cents = if (activeColumn == "shopping") parseAmountCents(amount, amountLocale) else null
                        error = when {
                            title.isBlank() -> emptyError
                            activeColumn == "shopping" && amount.isNotBlank() && cents == null -> amountError
                            else -> ""
                        }
                        if (error.isBlank()) {
                            onAdd(
                                OrganizerListItem(
                                    title = title.trim(),
                                    listType = if (activeColumn == "shopping") "shopping" else "todo",
                                    amountCents = cents,
                                    completed = activeColumn == "done",
                                    kanbanStage = activeColumn
                                )
                            )
                            title = ""
                            amount = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)
                ) { Text(stringResource(R.string.kanban_lists_card), fontWeight = FontWeight.Bold) }
            }
        }

        if (visibleItems.isEmpty()) {
            EmptyState(stringResource(R.string.kanban_lists_nessuna_card_in_questa_corsia), stringResource(R.string.kanban_lists_aggiungi_una_voce_oppure_sposta_qui_una_card))
        } else {
            visibleItems.forEach { item ->
                key(item.id) {
                    Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(20.dp)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(
                                        stringResource(if (item.listType == "shopping") R.string.kanban_tag_shopping else R.string.kanban_tag_list),
                                        color = if (item.listType == "shopping") Gold else SoftText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(item.title, color = if (item.completed) SoftText else MainText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    item.amountCents?.let { Text(formatCurrency(it, LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                }
                                TextButton(onClick = { deleteCandidate = item }) { Text(stringResource(R.string.kanban_lists_label), color = Danger, fontSize = 20.sp) }
                            }
                            HorizontalDivider(color = CardBlueLight)
                            Text(stringResource(R.string.kanban_lists_sposta_in), color = SoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                KanbanColumns.filter { it.id != activeColumn }.forEach { target ->
                                    TextButton(
                                        onClick = {
                                            onChange(
                                                item.copy(
                                                    kanbanStage = target.id,
                                                    listType = when (target.id) {
                                                        "shopping" -> "shopping"
                                                        "todo" -> "todo"
                                                        else -> item.listType
                                                    },
                                                    completed = target.id == "done"
                                                )
                                            )
                                        },
                                        modifier = Modifier.weight(1f).background(CardBlueLight, RoundedCornerShape(10.dp))
                                    ) { Text(stringResource(R.string.kanban_target, target.icon, stringResource(target.label)), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    deleteCandidate?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.kanban_lists_eliminare_elemento), color = MainText) },
            text = { Text(stringResource(R.string.kanban_lists_vuoi_eliminare_l_operazione_non_puo_essere_an, item.title), color = SoftText) },
            confirmButton = { TextButton(onClick = { onDelete(item); deleteCandidate = null }) { Text(stringResource(R.string.kanban_lists_elimina), color = Danger) } },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text(stringResource(R.string.kanban_lists_annulla), color = SoftText) } }
        )
    }
}
