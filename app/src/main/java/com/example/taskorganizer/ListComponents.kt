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
import androidx.compose.ui.text.style.TextDecoration
import java.util.Locale

@Composable
internal fun listButtonColors() = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)

@Composable
internal fun ListSurface(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = CardBlue,
        border = nordicTaskBorder ?: BorderStroke(1.dp, SoftText.copy(alpha = .18f)), content = content)
}

@Composable
internal fun sectionTitle(key: String) = sectionLabels[key]?.let { stringResource(it.second) } ?: key.removePrefix(CUSTOM_SECTION)

@Composable
internal fun ListTabs(all: List<OrganizerListGroup>, selected: String, onSelect: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        val cols = if (maxWidth < 320.dp || LocalResources.current.configuration.fontScale > 1.25f) 2 else 3
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
            maxItemsInEachRow = cols) {
            all.forEach { group ->
                val active = group.id == selected
                Surface(selected = active, onClick = { onSelect(group.id) },
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(20.dp),
                    color = if (active) Gold else CardBlue,
                    border = if (active) null else BorderStroke(1.dp, SoftText.copy(alpha = .32f))) {
                    Text(group.icon + " " + group.name, Modifier.padding(9.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = if (active) NightBlue else MainText, style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun ListSummary(list: OrganizerListGroup, rows: List<OrganizerListItem>, locale: Locale) {
    val type = list.model().id
    val shop = type == "shopping"
    val checked = rows.count { it.completed }
    val total = rows.fold(0L) { acc, item -> runCatching { Math.addExact(acc, item.lineCents()) }.getOrDefault(Long.MAX_VALUE) }
    val colors = when {
        nordicCards && shop -> listOf(Color(0xFFDDF5EB), Color(0xFFEAF5EF), Color(0xFFF9E6EF))
        nordicCards -> listOf(Color(0xFFDDF3F1), Color(0xFFE6EEFF), Color(0xFFFAE3ED))
        else -> listOf(CardBlue, androidx.compose.ui.graphics.lerp(CardBlue, Gold, .12f))
    }
    val shape = RoundedCornerShape(21.dp)
    Row(Modifier.fillMaxWidth().padding(bottom = 11.dp).background(Brush.linearGradient(colors), shape)
        .border(1.dp, Gold.copy(alpha = .35f), shape).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (shop) stringResource(R.string.lists_total) else list.name, color = SoftText, style = MaterialTheme.typography.labelMedium)
            Text(if (shop) formatCurrency(total, locale) else stringResource(R.string.lists_progress, checked, rows.size),
                color = MainText, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            val bar = RoundedCornerShape(8.dp)
            Box(Modifier.fillMaxWidth().height(6.dp).background(Gold.copy(alpha = .18f), bar)) {
                if (checked > 0) Box(Modifier.fillMaxWidth(checked.toFloat() / rows.size).fillMaxHeight().background(Gold, bar))
            }
            Text(when {
                shop -> stringResource(R.string.lists_cart_count, checked, rows.size)
                rows.isNotEmpty() && checked == rows.size -> stringResource(R.string.lists_ready)
                else -> stringResource(R.string.lists_left, rows.size - checked)
            }, color = SoftText, style = MaterialTheme.typography.labelMedium)
        }
        Image(painterResource(when (type) {
            "shopping" -> R.drawable.list_groceries
            "travel" -> R.drawable.list_travel
            else -> R.drawable.list_checklist
        }), null, Modifier.width(94.dp).aspectRatio(1.25f))
    }
}

@Composable
internal fun SectionHeader(section: String, count: Int, size: Int, opened: Boolean, hasRows: Boolean, toggle: () -> Unit) {
    val bottom = if (opened && hasRows) 0.dp else 20.dp
    val shape = RoundedCornerShape(20.dp, 20.dp, bottom, bottom)
    Surface(onClick = toggle, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), color = CardBlue, shape = shape) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(34.dp).background(Gold.copy(alpha = .1f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Text(sectionLabels[section]?.first ?: "📌")
            }
            Text(sectionTitle(section), Modifier.weight(1f), color = MainText, fontWeight = FontWeight.Bold)
            Text("$count/$size", Modifier.background(Gold.copy(alpha = .09f), RoundedCornerShape(12.dp)).padding(8.dp, 3.dp),
                color = MainText, style = MaterialTheme.typography.labelMedium)
            Icon(painterResource(R.drawable.ic_task_chevron), stringResource(if (opened) R.string.lists_collapse else R.string.lists_open),
                Modifier.size(18.dp).rotate(if (opened) -90f else 90f), tint = SoftText)
        }
    }
}

@Composable
internal fun ListItemRow(
    item: OrganizerListItem, last: Boolean, shopping: Boolean, locale: Locale,
    onCheck: (Boolean) -> Unit, onQuantity: (Int) -> Unit, onEdit: () -> Unit
) {
    val bottom = if (last) 20.dp else 0.dp
    Column(Modifier.fillMaxWidth().background(CardBlue, RoundedCornerShape(0.dp, 0.dp, bottom, bottom)).padding(horizontal = 6.dp)) {
        HorizontalDivider(Modifier.padding(horizontal = 9.dp), color = SoftText.copy(alpha = .17f))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < 300.dp || LocalResources.current.configuration.fontScale > 1.3f
            val showQty = shopping || item.quantity > 1 || item.amountCents != null
            Column {
                Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
                    val desc = stringResource(R.string.lists_mark, item.title)
                    Checkbox(item.completed, onCheck, Modifier.semantics { contentDescription = desc },
                        colors = CheckboxDefaults.colors(checkedColor = Gold, uncheckedColor = SoftText, checkmarkColor = NightBlue))
                    Column(Modifier.weight(1f).padding(end = 4.dp, top = 5.dp, bottom = 5.dp)) {
                        Text(item.title, color = if (item.completed) SoftText else MainText,
                            textDecoration = if (item.completed) TextDecoration.LineThrough else null,
                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        if (shopping || item.amountCents != null) Text(
                            if (item.amountCents == null) stringResource(R.string.lists_unnamed_price) else formatCurrency(item.lineCents(), locale),
                            color = SoftText, style = MaterialTheme.typography.bodySmall)
                    }
                    if (showQty && !compact) QuantityControls(item, onQuantity)
                    IconButton(onClick = onEdit) {
                        Icon(painterResource(R.drawable.ic_more_horizontal), stringResource(R.string.lists_edit_named, item.title),
                            modifier = Modifier.rotate(90f), tint = SoftText)
                    }
                }
                if (showQty && compact) Box(Modifier.align(Alignment.End).padding(bottom = 4.dp, end = 10.dp)) { QuantityControls(item, onQuantity) }
            }
        }
    }
}

@Composable
private fun QuantityControls(item: OrganizerListItem, change: (Int) -> Unit) {
    Box(contentAlignment = Alignment.Center) {
        Row(Modifier.background(Gold.copy(alpha = .08f), RoundedCornerShape(18.dp)),
            verticalAlignment = Alignment.CenterVertically) {
            val less = stringResource(R.string.lists_decrease, item.title)
            val more = stringResource(R.string.lists_increase, item.title)
            IconButton({ change(-1) }, Modifier.size(38.dp).semantics { contentDescription = less }, enabled = item.quantity > 1) {
                Text("−", color = if (item.quantity == 1) SoftText else Gold)
            }
            Text(item.quantity.toString(), color = MainText, style = MaterialTheme.typography.labelLarge)
            IconButton({ change(1) }, Modifier.size(38.dp).semantics { contentDescription = more }, enabled = item.quantity < 9999) {
                Text("+", color = Gold)
            }
        }
    }
}

@Composable
internal fun EmptyListSections(sections: List<String>) {
    ListSurface {
        Column(Modifier.padding(13.dp)) {
            Text(stringResource(R.string.lists_empty), color = MainText, fontWeight = FontWeight.Bold)
            SectionChips(sections)
        }
    }
}

@Composable
internal fun SectionChips(sections: List<String>) {
    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        sections.forEach {
            Text(sectionTitle(it), Modifier.background(Gold.copy(alpha = .1f), RoundedCornerShape(16.dp)).padding(10.dp, 6.dp),
                color = MainText, style = MaterialTheme.typography.labelMedium)
        }
    }
}
