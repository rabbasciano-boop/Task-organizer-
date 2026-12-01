package com.example.taskorganizer

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContract

internal data class BackupDocumentRequest(val fileName: String, val destination: String)

internal class BackupDocumentContract : ActivityResultContract<BackupDocumentRequest, Uri?>() {
    override fun createIntent(context: Context, input: BackupDocumentRequest): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_TITLE, input.fileName)
            if (input.destination == "phone" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val phoneRoot = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:")
                putExtra(DocumentsContract.EXTRA_INITIAL_URI, phoneRoot)
            }
        }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        if (resultCode == Activity.RESULT_OK) intent?.data else null
}
