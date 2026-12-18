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
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.launch

internal typealias ListSave = ((TaskArchive) -> TaskArchive, (Boolean) -> Unit) -> Unit

@Composable
internal fun ShoppingListsScreen(
    items: List<OrganizerListItem>, groups: List<OrganizerListGroup>, onSave: ListSave
) {
    val existingTravel = groups.firstOrNull { it.id != TRAVEL_GROUP && it.model().id == "travel" && it.name.lowercase(Locale.ROOT) in setOf("viaggi", "travel") }
    val builtIn = listOfNotNull(
        OrganizerListGroup(SHOPPING_GROUP, stringResource(R.string.lists_shopping), "🛒", "shopping"),
        if (existingTravel == null || groups.any { it.id == TRAVEL_GROUP } || items.any { it.groupId == TRAVEL_GROUP })
            OrganizerListGroup(TRAVEL_GROUP, stringResource(R.string.lists_travel), "✈️", "travel") else null,
        OrganizerListGroup(TODO_GROUP, stringResource(R.string.lists_todo), "☑️", "todo")
    )
    val all = (builtIn.map { base -> groups.find { it.id == base.id }?.copy(name = base.name) ?: base } +
        groups.filterNot { g -> builtIn.any { it.id == g.id } }.distinctBy { it.id })
        .sortedBy { when (it.id) { SHOPPING_GROUP -> 0; TRAVEL_GROUP, existingTravel?.id -> 1; TODO_GROUP -> 2; else -> 3 } }
    var selected by rememberSaveable { mutableStateOf(SHOPPING_GROUP) }
    val list = all.find { it.id == selected } ?: all.first()
    val model = list.model()
    val shopping = model.id == "shopping"
    val rows = items.filter { listGroupOf(it) == list.id }
    val sections = remember(list) { list.orderedSections() }
    val grouped = remember(rows, list) { rows.groupBy { list.sectionFor(it) } }
    val resources = LocalResources.current
    val locale = organizerLocale(resources.configuration.locales[0] ?: Locale.ITALIAN)
    var addingList by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val state = rememberLazyListState()
    fun save(change: (TaskArchive) -> TaskArchive, done: () -> Unit = {}) {
        if (saving) return
        saving = true
        onSave(change) { success -> saving = false; if (success) done() }
    }
    fun create(new: OrganizerListGroup, duplicate: Boolean) {
        save({ disk -> if (duplicate) disk.duplicateList(list, new) else disk.copy(listGroups = disk.listGroups + new) }) {
            selected = new.id
            addingList = false
        }
    }
    if (addingList) {
        BackHandler { if (!saving) addingList = false }
        CreateListScreen(all, saving, { addingList = false }) { create(it, false) }
        return
    }
    LaunchedEffect(list.id) { state.scrollToItem(0) }
    key(list.id) {
        var draft by rememberSaveable { mutableStateOf("") }
        var pick by rememberSaveable { mutableStateOf<String?>(null) }
        var hide by rememberSaveable { mutableStateOf(false) }
        var closed by rememberSaveable { mutableStateOf(listOf<String>()) }
        var dialog by rememberSaveable { mutableStateOf("") }
        var editId by rememberSaveable { mutableStateOf("") }
        val editing = rows.firstOrNull { it.id == editId }
        val checked = rows.count { it.completed }
        val selectedSection = pick ?: list.suggest(draft)
        val quick = model.shortcuts.map { stringResource(it) }
        var pendingScroll by remember { mutableStateOf<String?>(null) }
        val scope = rememberCoroutineScope()
        fun add(value: String, shortcut: Boolean) {
            val title = value.trim()
            if (title.isBlank()) return
            // Read the live choice at submission, including when the IME retains an older callback.
            val chosen = if (shortcut) null else pick
            val section = chosen ?: list.suggest(title)
            val manual = chosen != null
            val existing = rows.find { it.title.equals(title, true) }
            val destination = if (manual || existing == null) section else list.sectionFor(existing)
            save({ it.addListRow(list, title, section, manual) }) {
                if (!shortcut && draft == value) { draft = ""; pick = null }
                closed = closed - destination
                pendingScroll = destination
            }
        }
        fun change(id: String, transform: (OrganizerListItem) -> OrganizerListItem) {
            onSave({ it.changeRow(id, transform) }, {})
        }
        LaunchedEffect(pendingScroll) {
            val section = pendingScroll ?: return@LaunchedEffect
            val header = state.layoutInfo.visibleItemsInfo.find { it.key == "section:" + section }
            if (header == null || header.offset + header.size + 150 > state.layoutInfo.viewportEndOffset) {
                val index = sections.takeWhile { it != section }.sumOf { key ->
                    val children = grouped[key].orEmpty()
                    val visible = if (hide) children.filterNot { it.completed } else children
                    if (visible.isEmpty() && !key.startsWith(CUSTOM_SECTION)) 0 else 1 + if (key in closed) 0 else visible.size
                }
                state.animateScrollToItem(5 + index)
            }
            pendingScroll = null
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = 600.dp).fillMaxWidth(), state = state,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                item {
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.lists_title), Modifier.weight(1f), color = MainText,
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Button(onClick = { addingList = true }, enabled = !saving, colors = listButtonColors(),
                            shape = RoundedCornerShape(16.dp)) { Text(stringResource(R.string.lists_add_list)) }
                    }
                }
                item {
                    ListTabs(all, list.id) { if (!saving) selected = it }
                }
                item { ListSummary(list, rows, locale) }
                item {
                    ListInput(draft, { draft = it; if (it.isBlank()) pick = null }, sections, selectedSection, shopping,
                        { pick = it }, quick, !saving, ::add)
                }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(if (shopping) R.string.lists_departments else R.string.lists_sections),
                            Modifier.weight(1f), color = MainText, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { hide = !hide }) {
                            Text(stringResource(if (hide) R.string.lists_show_done else R.string.lists_hide_done),
                                color = Gold, style = MaterialTheme.typography.labelMedium)
                        }
                        var menu by remember { mutableStateOf(false) }
                        Box {
                            IconButton({ menu = true }) {
                                Icon(painterResource(R.drawable.ic_more_horizontal), stringResource(R.string.lists_options), tint = MainText)
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = CardBlue) {
                                DropdownMenuItem(text = { Text(stringResource(if (shopping) R.string.lists_aisle_order else R.string.lists_order), color = MainText) },
                                    onClick = { menu = false; dialog = "order" })
                                DropdownMenuItem(text = { Text(stringResource(R.string.lists_copy), color = MainText) }, onClick = {
                                    menu = false
                                    val base = resources.getString(R.string.lists_copy_name, list.name)
                                    val name = generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base $it" }
                                        .first { candidate -> all.none { it.name.equals(candidate, true) } }
                                    create(list.copy(id = UUID.randomUUID().toString(), name = name, template = model.id), true)
                                })
                                DropdownMenuItem(text = { Text(stringResource(R.string.lists_clear), color = if (checked > 0) Danger else SoftText) },
                                    enabled = checked > 0, onClick = { menu = false; dialog = "clear" })
                                if (builtIn.none { it.id == list.id }) DropdownMenuItem(
                                    text = { Text(stringResource(R.string.lists_delete_group), color = Danger) },
                                    onClick = { menu = false; dialog = "deleteList" })
                            }
                        }
                    }
                }
                sections.forEach { section ->
                    val members = grouped[section].orEmpty()
                    val visible = if (hide) members.filterNot { it.completed } else members
                    if (visible.isEmpty() && !section.startsWith(CUSTOM_SECTION)) return@forEach
                    val expanded = section !in closed
                    item("section:" + section) {
                        SectionHeader(section, members.count { it.completed }, members.size, expanded, visible.isNotEmpty()) {
                            closed = if (expanded) closed + section else closed - section
                        }
                    }
                    if (expanded) items(visible, key = { "row:" + it.id }) { row ->
                        ListItemRow(row, row.id == visible.last().id, shopping, locale,
                            onCheck = { value -> change(row.id) { it.copy(completed = value,
                                kanbanStage = if (value) "done" else if (shopping) "shopping" else "todo") } },
                            onQuantity = { delta -> change(row.id) { it.copy(quantity = (it.quantity + delta).coerceIn(1, 9999)) } },
                            onEdit = { editId = row.id; dialog = "edit" })
                    }
                }
                if (rows.isEmpty()) item { EmptyListSections(sections) }
                if (hide && checked == rows.size && checked > 0) item {
                    Text(stringResource(R.string.lists_ready), color = MainText)
                }
                item {
                    TextButton(onClick = { dialog = "section" }, modifier = Modifier.fillMaxWidth()) {
                        Text("+ " + stringResource(if (shopping) R.string.lists_aisle_add else R.string.lists_section_add), color = Gold)
                    }
                }
            }
        }
        fun dismiss() { if (!saving) dialog = "" }
        when (dialog) {
            "section" -> AddSectionDialog(sections, shopping, ::dismiss) { new ->
                save({ disk -> disk.updateList(list) { it.copy(sections = it.orderedSections() + new) } }) {
                    dialog = ""; pick = new; pendingScroll = null
                    scope.launch { state.animateScrollToItem(3) }
                }
            }
            "order" -> OrderSectionsDialog(sections, shopping, ::dismiss) { order ->
                save({ disk -> disk.updateList(list) { it.copy(sections = order) } }) { dialog = "" }
            }
            "edit" -> if (editing != null) EditListItemDialog(editing, list, locale, ::dismiss, { dialog = "delete" }) { title, price, section, learn ->
                save({ disk ->
                    val updated = disk.changeRow(editing.id) { it.copy(title = title, amountCents = price, aisle = section) }
                    if (shopping) updated.rememberAisle(list, title, section.takeIf { learn }) else updated
                }) { closed = closed - section; dialog = "" }
            }
            "delete" -> if (editing != null) ListConfirm(R.string.lists_delete_title,
                stringResource(R.string.lists_delete_message, editing.title), ::dismiss) {
                save({ disk -> disk.copy(listItems = disk.listItems.filterNot { it.id == editing.id }) }) { dialog = "" }
            }
            "deleteList" -> ListConfirm(R.string.lists_delete_group_title,
                stringResource(R.string.lists_delete_group_message, list.name), ::dismiss) {
                save({ disk -> disk.copy(listGroups = disk.listGroups.filterNot { it.id == list.id },
                    listItems = disk.listItems.filterNot { listGroupOf(it) == list.id }) }) {
                    selected = SHOPPING_GROUP; dialog = ""
                }
            }
            "clear" -> ListConfirm(R.string.lists_clear_question,
                stringResource(R.string.lists_clear_text, checked, list.name), ::dismiss) {
                save({ disk -> disk.copy(listItems = disk.listItems.filterNot { listGroupOf(it) == list.id && it.completed }) }) { dialog = "" }
            }
        }
    }
}

@Composable
private fun ListInput(
    text: String, change: (String) -> Unit, sections: List<String>, current: String, shopping: Boolean,
    choose: (String) -> Unit, quick: List<String>, enabled: Boolean, add: (String, Boolean) -> Unit
) {
    ListSurface {
        Column(Modifier.fillMaxWidth().padding(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val hint = stringResource(if (shopping) R.string.lists_new_product else R.string.lists_add_hint)
                BasicTextField(text, change, singleLine = true,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp).semantics { contentDescription = hint },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (enabled) add(text, false) }),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MainText), cursorBrush = SolidColor(Gold),
                    decorationBox = { field ->
                        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                            if (text.isEmpty()) Text(hint, color = SoftText)
                            field()
                        }
                    })
                val label = stringResource(R.string.lists_add)
                Button({ add(text, false) }, enabled = enabled && text.isNotBlank(), colors = listButtonColors(),
                    modifier = Modifier.size(48.dp).semantics { contentDescription = label },
                    shape = RoundedCornerShape(15.dp), contentPadding = PaddingValues(0.dp)) {
                    Text("+", style = MaterialTheme.typography.headlineSmall)
                }
            }
            SectionPicker(sections, current, shopping, choose)
        }
    }
    FlowRow(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        quick.forEach { value ->
            AssistChip(onClick = { add(value, true) }, enabled = enabled, label = { Text("+ $value") },
                shape = RoundedCornerShape(18.dp), colors = AssistChipDefaults.assistChipColors(containerColor = CardBlue, labelColor = Gold))
        }
    }
}
