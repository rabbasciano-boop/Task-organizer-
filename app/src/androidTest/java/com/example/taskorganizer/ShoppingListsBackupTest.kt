package com.example.taskorganizer

import android.content.Context
import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Test

class ShoppingListsBackupTest {
    @Test fun listsAndItemsSurviveEncryptedBackup() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val token = UUID.randomUUID().toString().replace("-", "")
        val root = File(base.cacheDir, "lists-test-$token").apply { check(mkdir()) }
        val isolated = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = root
        }
        val store = EncryptedTaskStore(isolated, keyAlias = "lists_test_$token")
        try {
            val legacyJson = """{"version":9,"tasks":[],"listItems":[{"id":"legacy","title":"Pane","listType":"shopping","amountCents":250,"completed":true,"kanbanStage":"done","createdAt":123}]}"""
            val decoder = EncryptedTaskStore::class.java.getDeclaredMethod("decode", ByteArray::class.java).apply { isAccessible = true }
            val legacy = decoder.invoke(store, legacyJson.toByteArray(Charsets.UTF_8)) as TaskArchive
            assertEquals("builtin-shopping", listGroupOf(legacy.listItems.single()))
            assertEquals(1, legacy.listItems.single().quantity)
            assertEquals(250L, legacy.listItems.single().amountCents)
            assertEquals(true, legacy.listItems.single().completed)
            val v10 = """{"version":10,"tasks":[],"listGroups":[{"id":"travel","name":"Viaggi","icon":"🧳"}],"listItems":[{"id":"row","groupId":"travel","title":"Passaporto","quantity":2,"completed":true}]}"""
            val migrated = decoder.invoke(store, v10.toByteArray()) as TaskArchive
            assertEquals("documents", migrated.listGroups.single().sectionFor(migrated.listItems.single()))
            assertEquals(2, migrated.listItems.single().quantity)
            assertEquals(true, migrated.listItems.single().completed)
            val group = OrganizerListGroup(id = "travel", name = "Viaggio", icon = "🧳", template = "travel",
                sections = listOf("custom:Mare", "documents"))
            val shopping = OrganizerListGroup(id = "builtin-shopping", name = "Spesa", template = "shopping",
                sections = listOf("care", "dairy"), assignments = mapOf("crema" to "care"))
            val old = OrganizerListItem(id = "old", title = "Latte", listType = "shopping", amountCents = 150)
            val item = OrganizerListItem(id = "new", title = "Crema", groupId = group.id, aisle = "health", quantity = 3, amountCents = 475, completed = true)
            val archive = TaskArchive(listGroups = listOf(group, shopping), listItems = listOf(old, item))
            store.replaceArchive(archive)
            assertEquals(archive, store.load())
            val password = "password-prova-lunga".toCharArray()
            val restored = store.decodePasswordProtectedBackup(store.exportPasswordProtectedBackup(password), password)
            assertEquals(archive, restored)
            assertEquals("builtin-shopping", listGroupOf(restored.listItems.first()))
        } finally {
            store.clearAll()
            root.delete()
        }
    }
}
