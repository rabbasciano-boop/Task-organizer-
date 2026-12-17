package com.example.taskorganizer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import java.text.DecimalFormatSymbols
import java.util.Locale

@Composable
internal fun SectionPicker(sections: List<String>, current: String, shopping: Boolean, choose: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.padding(start = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("✦ " + stringResource(if (shopping) R.string.lists_aisle else R.string.lists_section),
            color = Gold, style = MaterialTheme.typography.labelMedium)
        Box {
            TextButton(onClick = { open = true }, colors = ButtonDefaults.textButtonColors(containerColor = Gold.copy(alpha = .1f))) {
                Text(sectionTitle(current), Modifier.weight(1f, fill = false), color = Gold, style = MaterialTheme.typography.labelMedium)
                Icon(painterResource(R.drawable.ic_task_chevron), null, Modifier.size(16.dp).rotate(90f), tint = Gold)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = CardBlue) {
                sections.forEach { id ->
                    DropdownMenuItem(text = { Text((sectionLabels[id]?.first ?: "📌") + " " + sectionTitle(id), color = MainText) },
                        onClick = { choose(id); open = false })
                }
            }
        }
    }
}

@Composable
internal fun CreateListScreen(groups: List<OrganizerListGroup>, saving: Boolean, cancel: () -> Unit, create: (OrganizerListGroup) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf("travel") }
    var custom by rememberSaveable { mutableStateOf(listOf<String>()) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val model = listTemplates.first { it.id == selected }
    val sections = model.sections + custom
    val fallback = stringResource(model.label)
    val suggestion = generateSequence(1) { it + 1 }.map { if (it == 1) fallback else "$fallback $it" }
        .first { candidate -> groups.none { it.name.equals(candidate, true) } }
    val duplicate = groups.any { it.name.equals(name.trim(), true) }
    PageColumn(keyboardPadding = false) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = cancel, enabled = !saving) {
                Icon(painterResource(R.drawable.ic_arrow_left), stringResource(R.string.lists_back), tint = MainText)
            }
            Text(stringResource(R.string.lists_new), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MainText)
        }
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(stringResource(R.string.lists_name)) }, placeholder = { Text(suggestion) },
            shape = RoundedCornerShape(15.dp), colors = compactEditorFieldColors(), isError = duplicate)
        if (duplicate) Text(stringResource(R.string.lists_unique), color = Danger)
        Text(stringResource(R.string.lists_choose), color = MainText, fontWeight = FontWeight.Bold)
        FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = 2,
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listTemplates.forEach { option ->
                val active = option.id == selected
                Surface(selected = active, onClick = { selected = option.id }, modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(17.dp), color = CardBlue,
                    border = if (active) BorderStroke(2.dp, Gold) else BorderStroke(1.dp, SoftText.copy(alpha = .25f))) {
                    Row(Modifier.heightIn(min = 56.dp).padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(option.icon)
                        Text(stringResource(option.label), Modifier.weight(1f), color = MainText,
                            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        if (active) Text("✓", color = Gold)
                    }
                }
            }
        }
        ListSurface {
            Column(Modifier.padding(13.dp)) {
                Text(stringResource(if (selected == "shopping") R.string.lists_departments else R.string.lists_sections),
                    color = MainText, fontWeight = FontWeight.Bold)
                SectionChips(sections)
                TextButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("+ " + stringResource(if (selected == "shopping") R.string.lists_aisle_add else R.string.lists_section_add), color = Gold)
                }
            }
        }
        Button(onClick = {
            create(OrganizerListGroup(name = name.trim().ifBlank { suggestion }, icon = model.icon, template = model.id, sections = sections))
        }, modifier = Modifier.fillMaxWidth(), enabled = !saving && !duplicate, colors = listButtonColors()) {
            Text(stringResource(R.string.lists_create))
        }
    }
    if (adding) AddSectionDialog(sections, selected == "shopping", { adding = false }) {
        custom = custom + it
        adding = false
    }
}

@Composable
internal fun AddSectionDialog(sections: List<String>, shopping: Boolean, cancel: () -> Unit, add: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val duplicate = sections.map { sectionTitle(it) }.any { it.equals(name.trim(), true) }
    AlertDialog(onDismissRequest = cancel, containerColor = CardBlue,
        title = { Text(stringResource(if (shopping) R.string.lists_aisle_add else R.string.lists_section_add), color = MainText) },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, singleLine = true, isError = duplicate,
                    label = { Text(stringResource(R.string.lists_item_name)) }, colors = compactEditorFieldColors())
                if (duplicate) Text(stringResource(R.string.lists_unique), color = Danger)
            }
        },
        confirmButton = { TextButton({ add(CUSTOM_SECTION + name.trim()) }, enabled = name.isNotBlank() && !duplicate) {
            Text(stringResource(R.string.lists_add))
        } }, dismissButton = { ListCancel(cancel) })
}

@Composable
internal fun OrderSectionsDialog(sections: List<String>, shopping: Boolean, cancel: () -> Unit, save: (List<String>) -> Unit) {
    var order by rememberSaveable { mutableStateOf(sections) }
    AlertDialog(onDismissRequest = cancel, containerColor = CardBlue,
        title = { Text(stringResource(if (shopping) R.string.lists_aisle_order else R.string.lists_order), color = MainText) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                order.forEachIndexed { index, id ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val title = sectionTitle(id)
                        Text(title, Modifier.weight(1f), color = MainText)
                        listOf(-1, 1).forEach { delta ->
                            val destination = index + delta
                            IconButton(enabled = destination in order.indices, onClick = {
                                order = order.toMutableList().apply { add(destination, removeAt(index)) }
                            }) {
                                Icon(painterResource(R.drawable.ic_task_chevron),
                                    stringResource(if (delta < 0) R.string.lists_up else R.string.lists_down, title),
                                    modifier = Modifier.rotate(90f * delta), tint = if (destination in order.indices) Gold else SoftText.copy(alpha = .35f))
                            }
                        }
                    }
                }
            }
        }, confirmButton = { TextButton({ save(order) }) { Text(stringResource(R.string.lists_save), color = Gold) } },
        dismissButton = { ListCancel(cancel) })
}

@Composable
internal fun EditListItemDialog(
    item: OrganizerListItem, list: OrganizerListGroup, locale: Locale, cancel: () -> Unit, delete: () -> Unit,
    save: (String, Long?, String, Boolean) -> Unit
) {
    val shopping = list.model().id == "shopping"
    var title by rememberSaveable(item.id) { mutableStateOf(item.title) }
    var price by rememberSaveable(item.id) { mutableStateOf(item.amountCents?.let {
        (it / 100).toString() + DecimalFormatSymbols.getInstance(locale).decimalSeparator + (it % 100).toString().padStart(2, '0')
    } ?: "") }
    var section by rememberSaveable(item.id) { mutableStateOf(list.sectionFor(item)) }
    var learn by rememberSaveable { mutableStateOf(true) }
    val parsed = if (price.isBlank()) null else parseAmountCents(price, locale)
    val invalid = price.isNotBlank() && parsed == null
    AlertDialog(onDismissRequest = cancel, containerColor = CardBlue, title = { Text(stringResource(R.string.lists_edit), color = MainText) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, singleLine = true,
                    label = { Text(stringResource(R.string.lists_item_name)) }, colors = compactEditorFieldColors())
                SectionPicker(list.orderedSections(), section, shopping) { section = it }
                if (shopping || item.amountCents != null) {
                    OutlinedTextField(price, { price = it }, label = { Text(stringResource(R.string.lists_unit_price)) },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = invalid, colors = compactEditorFieldColors())
                    if (invalid) Text(stringResource(R.string.lists_invalid_price), color = Danger)
                }
                if (shopping) Row(Modifier.toggleable(learn, role = Role.Checkbox) { learn = it }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(learn, null, colors = CheckboxDefaults.colors(checkedColor = Gold, checkmarkColor = NightBlue, uncheckedColor = SoftText))
                    Text(stringResource(R.string.lists_remember), Modifier.padding(start = 10.dp), color = MainText)
                }
            }
        },
        confirmButton = { TextButton({ save(title.trim(), parsed, section, learn) }, enabled = title.isNotBlank() && !invalid) {
            Text(stringResource(R.string.lists_save))
        } },
        dismissButton = {
            FlowRow {
                TextButton(delete) { Text(stringResource(R.string.lists_delete), color = Danger) }
                ListCancel(cancel)
            }
        })
}

@Composable
private fun ListCancel(cancel: () -> Unit) {
    TextButton(cancel) { Text(stringResource(R.string.lists_cancel), color = SoftText) }
}

@Composable
internal fun ListConfirm(label: Int, message: String, cancel: () -> Unit, confirm: () -> Unit) {
    AlertDialog(onDismissRequest = cancel, containerColor = CardBlue,
        title = { Text(stringResource(label), color = MainText) },
        text = { Text(message, color = SoftText) },
        confirmButton = { TextButton(confirm) { Text(stringResource(R.string.lists_delete), color = Danger) } },
        dismissButton = { ListCancel(cancel) })
}
