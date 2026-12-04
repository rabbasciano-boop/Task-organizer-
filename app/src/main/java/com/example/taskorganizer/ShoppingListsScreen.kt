package com.example.taskorganizer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.Locale

private const val SHOPPING_GROUP = "builtin-shopping"
private const val TODO_GROUP = "builtin-todo"

internal fun listGroupOf(item: OrganizerListItem): String = item.groupId.ifBlank {
    if (item.listType == "shopping") SHOPPING_GROUP else TODO_GROUP
}

internal fun detectShoppingAisle(title: String, fallback: String = "pantry"): String {
    val lower = title.lowercase(Locale.ROOT)
    return when {
        listOf("mela", "mele", "banana", "zucchin", "insalata", "pomodor", "frutta", "verdura", "patat", "apple", "vegetable").any { it in lower } -> "produce"
        listOf("latte", "yogurt", "formagg", "parmigian", "uova", "burro", "mozzarella", "milk", "eggs", "cheese").any { it in lower } -> "dairy"
        listOf("pollo", "carne", "pesce", "salmone", "prosciutto", "chicken", "fish").any { it in lower } -> "meat"
        listOf("pane", "focaccia", "grissini", "biscotti", "bread").any { it in lower } -> "bakery"
        listOf("vitamina", "cerott", "farmac", "esami", "analisi", "vitamin").any { it in lower } -> "health"
        listOf("carta", "sapone", "detersiv", "spugn", "soap", "paper").any { it in lower } -> "home"
        else -> fallback
    }
}

private val aisleLabels = linkedMapOf(
    "produce" to R.string.lists_aisle_produce, "dairy" to R.string.lists_aisle_dairy,
    "meat" to R.string.lists_aisle_meat, "bakery" to R.string.lists_aisle_bakery,
    "health" to R.string.lists_aisle_health, "home" to R.string.lists_aisle_home,
    "pantry" to R.string.lists_aisle_pantry, "other" to R.string.lists_aisle_other
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShoppingListsScreen(
    items: List<OrganizerListItem>,
    groups: List<OrganizerListGroup>,
    onAdd: (OrganizerListItem, (Boolean) -> Unit) -> Unit,
    onChange: (String, (OrganizerListItem) -> OrganizerListItem) -> Unit,
    onDelete: (OrganizerListItem) -> Unit,
    onAddGroup: (OrganizerListGroup) -> Unit,
    onDeleteGroup: (String) -> Unit
) {
    val resources = LocalResources.current
    val locale = organizerLocale(resources.configuration.locales[0] ?: Locale.ITALIAN)
    val builtIn = listOf(OrganizerListGroup(SHOPPING_GROUP, stringResource(R.string.lists_shopping), "🛒"), OrganizerListGroup(TODO_GROUP, stringResource(R.string.lists_todo), "📋"))
    val allGroups = builtIn + groups.filterNot { it.id == SHOPPING_GROUP || it.id == TODO_GROUP }
    var activeId by rememberSaveable { mutableStateOf(SHOPPING_GROUP) }
    val selectedId = activeId.takeIf { id -> allGroups.any { it.id == id } } ?: SHOPPING_GROUP
    var hideDone by rememberSaveable { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var createList by rememberSaveable { mutableStateOf(false) }
    var deleteGroup by remember { mutableStateOf<OrganizerListGroup?>(null) }
    var editing by remember { mutableStateOf<OrganizerListItem?>(null) }
    var deleting by remember { mutableStateOf<OrganizerListItem?>(null) }
    val current = items.filter { listGroupOf(it) == selectedId }
    val visible = current.filter { !hideDone || !it.completed }
    val total = current.fold(0L) { acc, item ->
        val amount = item.amountCents ?: 0L
        val row = runCatching { Math.multiplyExact(amount, item.quantity.toLong()) }.getOrDefault(Long.MAX_VALUE)
        runCatching { Math.addExact(acc, row) }.getOrDefault(Long.MAX_VALUE)
    }
    fun add(title: String, onFinished: (Boolean) -> Unit = {}) {
        val value = title.trim()
        if (value.isBlank()) return
        onAdd(OrganizerListItem(title = value, listType = if (selectedId == SHOPPING_GROUP) "shopping" else "todo", groupId = selectedId, aisle = detectShoppingAisle(value, if (selectedId == SHOPPING_GROUP) "pantry" else "other")), onFinished)
    }
    PageColumn(keyboardPadding = false) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.lists_title), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.lists_subtitle), color = SoftText, style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = { createList = true }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)) { Text(stringResource(R.string.lists_add_list)) }
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), maxItemsInEachRow = 2) {
            allGroups.forEach { group ->
                val count = items.count { listGroupOf(it) == group.id && !it.completed }
                FilterChip(selected = group.id == selectedId, onClick = { activeId = group.id }, label = { Text("${group.icon} ${group.name}  $count") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(18.dp), colors = FilterChipDefaults.filterChipColors(containerColor = CardBlue, labelColor = MainText, selectedContainerColor = Gold, selectedLabelColor = NightBlue))
            }
        }
        groups.firstOrNull { it.id == selectedId }?.let { group -> TextButton(onClick = { deleteGroup = group }) { Text(stringResource(R.string.lists_delete_group), color = Danger) } }
        Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column { Text(stringResource(R.string.lists_checked), color = SoftText, style = MaterialTheme.typography.bodySmall); Text(stringResource(R.string.lists_done_count, current.count { it.completed }, current.size), color = MainText, fontWeight = FontWeight.Bold) }
                    Column(horizontalAlignment = Alignment.End) { Text(stringResource(R.string.lists_total), color = SoftText, style = MaterialTheme.typography.bodySmall); Text(formatCurrency(total, locale), color = Gold, fontWeight = FontWeight.Bold) }
                }
                Text(stringResource(R.string.lists_total_note), color = SoftText, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { hideDone = !hideDone }) { Text(stringResource(if (hideDone) R.string.lists_show_done else R.string.lists_hide_done), color = Gold) }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = input, onValueChange = { input = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(stringResource(R.string.lists_add_hint)) }, shape = RoundedCornerShape(16.dp), colors = compactEditorFieldColors())
                Button(onClick = { val submitted = input; adding = true; add(submitted) { success -> adding = false; if (success && input == submitted) input = "" } }, enabled = input.isNotBlank() && !adding, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)) { Text(stringResource(R.string.lists_add)) }
                if (selectedId == SHOPPING_GROUP) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.lists_quick), color = SoftText)
                        listOf(R.string.lists_bread, R.string.lists_eggs, R.string.lists_milk).forEach { label -> val value = stringResource(label); AssistChip(onClick = { add(value) }, label = { Text("+ $value") }, colors = AssistChipDefaults.assistChipColors(containerColor = CardBlueLight, labelColor = MainText)) }
                    }
                }
            }
        }
        if (visible.isEmpty()) Text(stringResource(R.string.lists_empty), color = SoftText)
        visible.groupBy { it.aisle.ifBlank { if (listGroupOf(it) == SHOPPING_GROUP) detectShoppingAisle(it.title) else "other" } }.forEach { (aisle, rows) ->
            Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Text(stringResource(aisleLabels[aisle] ?: R.string.lists_aisle_other), color = Gold, fontWeight = FontWeight.Bold)
                    rows.forEach { item ->
                        HorizontalDivider(color = CardBlueLight, modifier = Modifier.padding(vertical = 5.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            val checkDescription = stringResource(R.string.lists_mark, item.title)
                            val decreaseDescription = stringResource(R.string.lists_decrease, item.title)
                            val increaseDescription = stringResource(R.string.lists_increase, item.title)
                            val editDescription = stringResource(R.string.lists_edit_named, item.title)
                            Checkbox(checked = item.completed, onCheckedChange = { checked -> onChange(item.id) { it.copy(completed = checked, kanbanStage = if (checked) "done" else if (it.listType == "shopping") "shopping" else "todo") } }, modifier = Modifier.size(44.dp).semantics { contentDescription = checkDescription }, colors = CheckboxDefaults.colors(checkedColor = Gold, uncheckedColor = SoftText, checkmarkColor = NightBlue))
                            Column(Modifier.weight(1f)) {
                                Text(item.title, color = if (item.completed) SoftText else MainText, fontWeight = FontWeight.Bold)
                                item.amountCents?.let { cents -> Text(formatCurrency(runCatching { Math.multiplyExact(cents, item.quantity.toLong()) }.getOrDefault(Long.MAX_VALUE), locale), color = SoftText, style = MaterialTheme.typography.bodySmall) }
                            }
                            IconButton(onClick = { onChange(item.id) { it.copy(quantity = (it.quantity - 1).coerceAtLeast(1)) } }, modifier = Modifier.size(48.dp).semantics { contentDescription = decreaseDescription }) { Text("−", color = Gold) }
                            Text(item.quantity.toString(), color = MainText)
                            IconButton(onClick = { onChange(item.id) { it.copy(quantity = (it.quantity + 1).coerceAtMost(9999)) } }, modifier = Modifier.size(48.dp).semantics { contentDescription = increaseDescription }) { Text("+", color = Gold) }
                            TextButton(onClick = { editing = item }, modifier = Modifier.semantics { contentDescription = editDescription }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("⋮", color = Gold) }
                        }
                    }
                }
            }
        }
    }
    if (createList) {
        var name by rememberSaveable { mutableStateOf("") }
        var icon by rememberSaveable { mutableStateOf("📋") }
        AlertDialog(onDismissRequest = { createList = false }, containerColor = CardBlue, title = { Text(stringResource(R.string.lists_new), color = MainText) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.lists_name)) }, singleLine = true, colors = compactEditorFieldColors())
                Row(Modifier.horizontalScroll(rememberScrollState())) { listOf("📋", "🛒", "💊", "🧳", "🏠", "🎁", "🐾").forEach { emoji -> FilterChip(selected = icon == emoji, onClick = { icon = emoji }, label = { Text(emoji) }, modifier = Modifier.padding(end = 4.dp)) } }
            }
        }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { val group = OrganizerListGroup(name = name.trim(), icon = icon); onAddGroup(group); activeId = group.id; createList = false }) { Text(stringResource(R.string.lists_create)) } }, dismissButton = { TextButton(onClick = { createList = false }) { Text(stringResource(R.string.lists_cancel)) } })
    }
    deleteGroup?.let { group -> AlertDialog(onDismissRequest = { deleteGroup = null }, containerColor = CardBlue, title = { Text(stringResource(R.string.lists_delete_group_title), color = MainText) }, text = { Text(stringResource(R.string.lists_delete_group_message, group.name), color = SoftText) }, confirmButton = { TextButton(onClick = { onDeleteGroup(group.id); activeId = SHOPPING_GROUP; deleteGroup = null }) { Text(stringResource(R.string.lists_delete), color = Danger) } }, dismissButton = { TextButton(onClick = { deleteGroup = null }) { Text(stringResource(R.string.lists_cancel)) } }) }
    editing?.let { item ->
        var title by remember(item.id) { mutableStateOf(item.title) }
        var price by remember(item.id) { mutableStateOf(item.amountCents?.let { (it / 100).toString() + java.text.DecimalFormatSymbols.getInstance(locale).decimalSeparator + (it % 100).toString().padStart(2, '0') } ?: "") }
        var aisle by remember(item.id) { mutableStateOf(item.aisle.ifBlank { if (listGroupOf(item) == SHOPPING_GROUP) detectShoppingAisle(item.title) else "other" }) }
        var expanded by remember { mutableStateOf(false) }
        val parsed = if (price.isBlank()) null else parseAmountCents(price, locale)
        AlertDialog(onDismissRequest = { editing = null }, containerColor = CardBlue, title = { Text(stringResource(R.string.lists_edit), color = MainText) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(stringResource(R.string.lists_item_name)) }, singleLine = true, colors = compactEditorFieldColors())
                OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text(stringResource(R.string.lists_unit_price)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = price.isNotBlank() && parsed == null, colors = compactEditorFieldColors())
                if (price.isNotBlank() && parsed == null) Text(stringResource(R.string.lists_invalid_price), color = Danger)
                Box { TextButton(onClick = { expanded = true }) { Text(stringResource(aisleLabels[aisle] ?: R.string.lists_aisle_other)) }; DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) { aisleLabels.forEach { (id, label) -> DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = { aisle = id; expanded = false }) } } }
            }
        }, confirmButton = { TextButton(enabled = title.isNotBlank() && (price.isBlank() || parsed != null), onClick = { onChange(item.id) { it.copy(title = title.trim(), amountCents = parsed, aisle = aisle) }; editing = null }) { Text(stringResource(R.string.lists_save)) } }, dismissButton = { Row { TextButton(onClick = { deleting = item; editing = null }) { Text(stringResource(R.string.lists_delete), color = Danger) }; TextButton(onClick = { editing = null }) { Text(stringResource(R.string.lists_cancel)) } } })
    }
    deleting?.let { item -> AlertDialog(onDismissRequest = { deleting = null }, containerColor = CardBlue, title = { Text(stringResource(R.string.lists_delete_title), color = MainText) }, text = { Text(stringResource(R.string.lists_delete_message, item.title), color = SoftText) }, confirmButton = { TextButton(onClick = { onDelete(item); deleting = null }) { Text(stringResource(R.string.lists_delete), color = Danger) } }, dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.lists_cancel)) } }) }
}
