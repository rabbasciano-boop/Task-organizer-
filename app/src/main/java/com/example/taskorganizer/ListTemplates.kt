package com.example.taskorganizer

import java.util.UUID

internal const val SHOPPING_GROUP = "builtin-shopping"
internal const val TRAVEL_GROUP = "builtin-travel"
internal const val TODO_GROUP = "builtin-todo"
internal const val CUSTOM_SECTION = "custom:"

internal fun listGroupOf(item: OrganizerListItem): String = item.groupId.ifBlank {
    if (item.listType == "shopping") SHOPPING_GROUP else TODO_GROUP
}

internal data class ListTemplate(
    val id: String, val label: Int, val icon: String, val sections: List<String>,
    val shortcuts: List<Int> = emptyList()
)

internal val listTemplates = listOf(
    ListTemplate("shopping", R.string.lists_shopping, "🛒",
        listOf("dairy", "produce", "bakery", "pantry", "meat", "frozen", "drinks", "health", "home", "care", "other"),
        listOf(R.string.lists_bread, R.string.lists_eggs, R.string.lists_milk, R.string.lists_pasta)),
    ListTemplate("travel", R.string.lists_travel, "✈️",
        listOf("documents", "suitcase", "bookings", "accessories", "other"),
        listOf(R.string.lists_passport, R.string.lists_charger, R.string.lists_tickets)),
    ListTemplate("todo", R.string.lists_todo, "☑️",
        listOf("today", "week", "later"),
        listOf(R.string.lists_call, R.string.lists_parcel)),
    ListTemplate("wellness", R.string.lists_wellness, "💊",
        listOf("visits", "pharmacy", "exams", "other")),
    ListTemplate("house", R.string.lists_house, "🏠",
        listOf("cleaning", "maintenance", "purchases", "other")),
    ListTemplate("study", R.string.lists_study, "📚",
        listOf("lessons", "revise", "exams", "other")),
    ListTemplate("gifts", R.string.lists_gifts, "🎁",
        listOf("ideas", "buy", "deliver")),
    ListTemplate("free", R.string.lists_free, "📋",
        listOf("entries"))
)
internal val sectionLabels = mapOf(
    "dairy" to ("🥛" to R.string.lists_aisle_dairy),
    "produce" to ("🍎" to R.string.lists_aisle_produce),
    "bakery" to ("🥖" to R.string.lists_aisle_bakery),
    "pantry" to ("🍝" to R.string.lists_aisle_pantry),
    "meat" to ("🥩" to R.string.lists_aisle_meat),
    "frozen" to ("❄️" to R.string.lists_aisle_frozen),
    "drinks" to ("🧃" to R.string.lists_aisle_drinks),
    "health" to ("🩺" to R.string.lists_aisle_health),
    "home" to ("🧽" to R.string.lists_aisle_home),
    "care" to ("🧴" to R.string.lists_aisle_care),
    "other" to ("📦" to R.string.lists_aisle_other),
    "documents" to ("🪪" to R.string.lists_aisle_documents),
    "suitcase" to ("🧳" to R.string.lists_aisle_suitcase),
    "bookings" to ("🎫" to R.string.lists_aisle_bookings),
    "accessories" to ("🎧" to R.string.lists_aisle_accessories),
    "today" to ("📌" to R.string.lists_aisle_today),
    "week" to ("📅" to R.string.lists_aisle_week),
    "later" to ("🕒" to R.string.lists_aisle_later),
    "visits" to ("🩺" to R.string.lists_aisle_visits),
    "pharmacy" to ("💊" to R.string.lists_aisle_pharmacy),
    "exams" to ("📄" to R.string.lists_aisle_exams),
    "cleaning" to ("🧹" to R.string.lists_aisle_cleaning),
    "maintenance" to ("🛠️" to R.string.lists_aisle_maintenance),
    "purchases" to ("🛍️" to R.string.lists_aisle_purchases),
    "lessons" to ("📖" to R.string.lists_aisle_lessons),
    "revise" to ("📚" to R.string.lists_aisle_revise),
    "ideas" to ("💡" to R.string.lists_aisle_ideas),
    "buy" to ("🛍️" to R.string.lists_aisle_buy),
    "deliver" to ("🎁" to R.string.lists_aisle_deliver),
    "entries" to ("📝" to R.string.lists_aisle_entries)
)

internal fun OrganizerListGroup.model(): ListTemplate {
    val type = when {
        id == SHOPPING_GROUP -> "shopping"
        id == TRAVEL_GROUP -> "travel"
        id == TODO_GROUP -> "todo"
        template.isNotBlank() -> template
        icon == "🛒" -> "shopping"
        icon == "🧳" -> "travel"
        else -> when (productKey(name)) {
            "spesa", "shopping", "groceries" -> "shopping"
            "viaggio", "viaggi", "travel", "vacanza", "vacanze" -> "travel"
            "salute", "farmacia", "health" -> "wellness"
            "casa", "home" -> "house"
            "studio", "study" -> "study"
            "regali", "gifts" -> "gifts"
            "da fare", "to do" -> "todo"
            else -> listTemplates.find { it.icon == icon }?.id
        }
    }
    return listTemplates.find { it.id == type } ?: listTemplates.last()
}

internal fun OrganizerListGroup.orderedSections(): List<String> {
    val defaults = model().sections
    return (sections.filter { it in defaults || it.startsWith(CUSTOM_SECTION) } + defaults).distinct()
}

internal fun OrganizerListGroup.suggest(title: String): String {
    val type = model()
    val key = productKey(title)
    assignments[key]?.takeIf { it in orderedSections() }?.let { return it }
    if (key.isEmpty()) return type.sections.first()
    return when (type.id) {
        "shopping" -> detectShoppingAisle(title)
        "travel" -> detectTravelSection(key)
        else -> type.sections.first()
    }
}

// Older non-shopping lists could contain grocery aisles. Only reinterpret those
// for display, keeping the original data until the user actually edits a row.
internal fun OrganizerListGroup.sectionFor(item: OrganizerListItem): String =
    item.aisle.takeIf { it in orderedSections() } ?: suggest(item.title)

internal fun TaskArchive.updateList(group: OrganizerListGroup, change: (OrganizerListGroup) -> OrganizerListGroup): TaskArchive {
    val current = listGroups.firstOrNull { it.id == group.id }
    if (current == null && group.id !in setOf(SHOPPING_GROUP, TRAVEL_GROUP, TODO_GROUP)) return this
    val updated = change(current ?: group)
    return copy(listGroups = if (current == null) listGroups + updated else listGroups.map { if (it.id == group.id) updated else it })
}

internal fun TaskArchive.changeRow(id: String, change: (OrganizerListItem) -> OrganizerListItem): TaskArchive =
    copy(listItems = listItems.map { if (it.id == id) change(it) else it })

internal fun TaskArchive.addListRow(group: OrganizerListGroup, title: String, section: String, manual: Boolean): TaskArchive {
    val shopping = group.model().id == "shopping"
    val same = listItems.firstOrNull { listGroupOf(it) == group.id && it.title.equals(title, ignoreCase = true) }
    val stage = if (shopping) "shopping" else "todo"
    val updated = if (same == null) {
        copy(listItems = listOf(OrganizerListItem(title = title, listType = stage, groupId = group.id, aisle = section)) + listItems)
    } else changeRow(same.id) {
        it.copy(completed = false, kanbanStage = stage, aisle = if (manual) section else group.sectionFor(it),
            quantity = if (shopping && !it.completed) (it.quantity + 1).coerceAtMost(9999) else it.quantity)
    }
    return if (shopping && manual) updated.rememberAisle(group, title, section) else updated
}

internal fun TaskArchive.rememberAisle(group: OrganizerListGroup, title: String, section: String?): TaskArchive {
    val key = productKey(title)
    if (key.isEmpty()) return this
    return updateList(group) {
        val kept = (it.assignments - key).entries.toList().takeLast(if (section == null) 500 else 499)
            .associate { entry -> entry.key to entry.value }
        it.copy(assignments = if (section == null) kept else kept + (key to section))
    }
}

internal fun TaskArchive.duplicateList(source: OrganizerListGroup, destination: OrganizerListGroup): TaskArchive {
    val stage = if (source.model().id == "shopping") "shopping" else "todo"
    val copies = listItems.filter { listGroupOf(it) == source.id }.map {
        it.copy(id = UUID.randomUUID().toString(), groupId = destination.id, completed = false, kanbanStage = stage)
    }
    return copy(listGroups = listGroups + destination, listItems = listItems + copies)
}

internal fun OrganizerListItem.lineCents(): Long = runCatching {
    Math.multiplyExact(amountCents ?: 0L, quantity.toLong())
}.getOrDefault(Long.MAX_VALUE)
