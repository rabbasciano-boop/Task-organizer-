package com.example.taskorganizer

import org.junit.Assert.assertEquals
import org.junit.Test

class ShoppingListsTest {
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
