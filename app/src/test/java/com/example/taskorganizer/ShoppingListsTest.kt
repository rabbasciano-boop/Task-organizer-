package com.example.taskorganizer

import org.junit.Assert.assertEquals
import org.junit.Test

class ShoppingListsTest {
    @Test fun explicitSectionWinsForNewAndRepeatedItemsInEveryTemplate() {
        for (model in listTemplates) {
            val custom = CUSTOM_SECTION + "Scelta"
            val group = OrganizerListGroup(name = "Lista", template = model.id, sections = listOf(custom))
            val archive = TaskArchive(listGroups = listOf(group))
            val first = archive.addListRow(group, "Prova xyz", custom, manual = true)
            assertEquals(model.id, custom, group.sectionFor(first.listItems.single()))
            val target = model.sections.first()
            val changed = first.addListRow(group, "Prova xyz", target, manual = true)
            assertEquals(model.id, target, group.sectionFor(changed.listItems.single()))
        }
    }

    @Test fun recognizesCareDairyAndAmbiguousNames() {
        val samples = mapOf(
            "dairy" to listOf("Gorgonzola dolce 200 g", "Gorgonzola piccante", "Taleggio", "cheddar cheese"),
            "care" to listOf("Shampoo 200ml", "sapone per le mani", "Dentifricio", "deodorante", "latte detergente", "body wash", "toothbrush"),
            "home" to listOf("sapone per i piatti", "Dish soap", "detersivo"),
            "drinks" to listOf("latte di avena", "Oat milk"),
            "frozen" to listOf("Spinaci surgelati"),
            "pantry" to listOf("Burro di arachidi", "Passata di pomodoro"),
            "other" to listOf("panettone", "cartella", "Prova xyz")
        )
        samples.forEach { (expected, words) ->
            words.forEach { assertEquals(it, expected, detectShoppingAisle(it)) }
        }
    }

    @Test fun listsUseTheirOwnSectionsAndKeepOldAssignments() {
        val travel = OrganizerListGroup(name = "Viaggi")
        assertEquals("accessories", travel.suggest("Caricatore"))
        assertEquals("documents", travel.suggest("Passaporto"))
        assertEquals("suitcase", travel.suggest("Shampoo"))
        assertEquals("other", travel.suggest("Latte"))
        assertEquals("today", OrganizerListGroup(id = TODO_GROUP, name = "Da fare").suggest("Pane"))
        assertEquals("entries", OrganizerListGroup(name = "Esempio").suggest("Latte"))
        val shopping = OrganizerListGroup(id = SHOPPING_GROUP, name = "Spesa")
        assertEquals("pantry", shopping.sectionFor(OrganizerListItem(title = "Gorgonzola", aisle = "pantry")))
        assertEquals("dairy", shopping.suggest("Gorgonzola"))
    }

    @Test fun correctionsAreLocalAndSurviveDeletingAnItem() {
        val list = OrganizerListGroup(id = SHOPPING_GROUP, name = "Spesa")
        val saved = TaskArchive().addListRow(list, "Marca X 200 g", "care", manual = true)
        val group = saved.listGroups.single()
        val empty = saved.copy(listItems = emptyList())
        assertEquals("care", empty.listGroups.single().suggest("MARCA X 500g"))
        assertEquals("other", OrganizerListGroup(name = "Spesa").suggest("Marca X"))
        val reset = empty.rememberAisle(group, "Marca X", null)
        assertEquals("other", reset.listGroups.single().suggest("Marca X"))
    }

    @Test fun duplicateRowsUpdateQuantityAndCopyIsIndependent() {
        val group = OrganizerListGroup(name = "Market", template = "shopping", sections = listOf("care", "custom:Pet"))
        val archive = TaskArchive(listGroups = listOf(group))
            .addListRow(group, "Latte", "dairy", false).addListRow(group, "latte", "dairy", false)
        val item = archive.listItems.single()
        assertEquals(2, item.quantity)
        val destination = group.copy(id = "copy")
        val both = archive.changeRow(item.id) { it.copy(amountCents = 125, completed = true) }.duplicateList(group, destination)
        val copied = both.listItems.last()
        assertEquals(false, copied.completed)
        assertEquals(true, both.listItems.first().completed)
        assertEquals(250L, copied.lineCents())
        assertEquals(false, copied.id == item.id)
        assertEquals("care", destination.orderedSections().first())
    }

    @Test fun recognizesCommonProductsInBothLanguages() {
        assertEquals("produce", detectShoppingAisle("Mele Golden"))
        assertEquals("dairy", detectShoppingAisle("Uova"))
        assertEquals("dairy", detectShoppingAisle("Milk"))
        assertEquals("bakery", detectShoppingAisle("Pane"))
        assertEquals("pantry", detectShoppingAisle("Pasta"))
    }

    @Test fun keepsLegacyShoppingAndOtherItemsSeparate() {
        assertEquals("builtin-shopping", listGroupOf(OrganizerListItem(title = "Latte", listType = "shopping", completed = true, kanbanStage = "done")))
        assertEquals("builtin-todo", listGroupOf(OrganizerListItem(title = "Commissione")))
        assertEquals("travel", listGroupOf(OrganizerListItem(title = "Valigia", groupId = "travel")))
    }
}
