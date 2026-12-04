package com.example.taskorganizer

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test

class ShoppingListsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun quickAddQuantityAndSeparateLists() {
        val items = mutableStateListOf<OrganizerListItem>()
        val groups = mutableStateListOf<OrganizerListGroup>()
        compose.setContent {
            MaterialTheme {
                ShoppingListsScreen(items, groups, onAdd = { item, onFinished -> items.add(item); onFinished(true) }, onChange = { id, transform ->
                    val index = items.indexOfFirst { it.id == id }
                    if (index >= 0) items[index] = transform(items[index])
                }, onDelete = { items.remove(it) }, onAddGroup = { groups.add(it) }, onDeleteGroup = { id -> groups.removeAll { it.id == id }; items.removeAll { it.groupId == id } })
            }
        }
        compose.onNodeWithText("+ Pane").performClick()
        compose.onNodeWithText("Pane").assertExists()
        compose.onNodeWithContentDescription("Aumenta quantità di Pane").performClick()
        compose.runOnIdle { check(items.single().quantity == 2) }
        compose.onNodeWithText("+ Lista").performClick()
        compose.onNodeWithText("Nome della lista").performTextInput("Viaggio")
        compose.onNodeWithText("Crea").performClick()
        compose.onNodeWithText("Aggiungi alla lista…").performTextInput("Valigia")
        compose.onNodeWithText("Aggiungi").performClick()
        compose.onNodeWithText("Valigia").assertExists()
        compose.runOnIdle { check(items.size == 2 && listGroupOf(items[0]) != listGroupOf(items[1])) }
    }

    @Test fun failedSaveKeepsTypedItem() {
        compose.setContent {
            MaterialTheme {
                ShoppingListsScreen(emptyList(), emptyList(), onAdd = { _, finished -> finished(false) }, onChange = { _, _ -> }, onDelete = { }, onAddGroup = { }, onDeleteGroup = { })
            }
        }
        compose.onNodeWithText("Aggiungi alla lista…").performTextInput("Pane fresco")
        compose.onNodeWithText("Aggiungi").performClick()
        compose.onNodeWithText("Pane fresco").assertExists()
    }
}
