package com.example.taskorganizer

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document

internal data class AutoFile(val id: String, val name: String, val modified: Long)

internal fun expiredCopies(files: List<AutoFile>, owner: String, newest: String, now: Long): List<AutoFile> {
    val pattern = Regex("TaskOrganizer-auto-" + Regex.escape(owner) +
        "-[0-9]{8}-[0-9]{6}-[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}[.](tob|partial)")
    val owned = files.filter { pattern.matches(it.name) }
    if (owned.none { it.name == newest && it.name.endsWith(".tob") }) return emptyList()
    val stale = owned.filter { it.name.endsWith(".partial") && it.modified > 0 && now - it.modified > 86_400_000L }
    val older = owned.filter { it.name.endsWith(".tob") && it.name != newest }
        .sortedWith(compareByDescending<AutoFile> { it.modified }.thenByDescending { it.name })
    return stale + older.drop(7)
}

internal fun pruneAutomaticCopies(resolver: ContentResolver, tree: Uri, owner: String, newest: String, checkActive: () -> Unit) {
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_MIME_TYPE)
    val files = mutableListOf<AutoFile>()
    resolver.query(children, columns, null, null, null)?.use { cursor ->
        while (cursor.moveToNext()) {
            if (cursor.getString(3) == Document.MIME_TYPE_DIR) continue
            files.add(AutoFile(cursor.getString(0), cursor.getString(1), cursor.getLong(2)))
        }
    }
    for (file in expiredCopies(files, owner, newest, System.currentTimeMillis())) {
        checkActive()
        DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, file.id))
    }
}
