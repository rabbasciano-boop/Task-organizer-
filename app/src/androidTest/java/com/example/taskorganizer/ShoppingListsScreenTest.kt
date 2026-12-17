package com.example.taskorganizer

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test

class ShoppingListsScreenTest {
    @get:Rule val compose = createComposeRule()
    private val saved = mutableStateOf(TaskArchive())

    private fun start(success: Boolean = true) {
        compose.setContent {
            MaterialTheme {
                ShoppingListsScreen(saved.value.listItems, saved.value.listGroups) { change, done ->
                    if (success) saved.value = change(saved.value)
                    done(success)
                }
            }
        }
    }

    @Test fun quickAddQuantityAndSeparateLists() {
        start()
        compose.onNodeWithText("+ Pane").performClick()
        compose.onNodeWithContentDescription("Aumenta quantità di Pane").performScrollTo().performClick()
        compose.runOnIdle { check(saved.value.listItems.single().quantity == 2) }
        compose.onNodeWithText("+ Lista").performClick()
        compose.onNodeWithText("Nome della lista").performTextInput("Viaggio")
        compose.onNodeWithText("Crea lista").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Aggiungi alla lista…").performTextInput("Passaporto")
        compose.onNodeWithContentDescription("Aggiungi").performClick()
        compose.runOnIdle {
            val items = saved.value.listItems
            check(items.size == 2 && listGroupOf(items[0]) != listGroupOf(items[1]))
            check(items.first().aisle == "documents")
        }
    }

    @Test fun careAndDairyUseSeparateDepartments() {
        start()
        compose.onNodeWithContentDescription("Aggiungi un prodotto").performTextInput("Shampoo")
        compose.onNodeWithContentDescription("Aggiungi").performClick()
        compose.runOnIdle { check(saved.value.listItems.single().aisle == "care") }
        compose.onNodeWithContentDescription("Aggiungi un prodotto").performTextInput("Gorgonzola")
        compose.onNodeWithContentDescription("Aggiungi").performClick()
        compose.runOnIdle { check(saved.value.listItems.first().aisle == "dairy") }
    }

    @Test fun failedSaveKeepsTypedItem() {
        start(false)
        compose.onNodeWithContentDescription("Aggiungi un prodotto").performTextInput("Pane fresco")
        compose.onNodeWithContentDescription("Aggiungi").performClick()
        compose.onNodeWithText("Pane fresco").assertExists()
    }
}
