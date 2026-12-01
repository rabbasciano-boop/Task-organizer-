package com.example.taskorganizer

import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.net.Uri
import android.os.Build

internal const val SUPPORT_EMAIL = "taskorganizer692@gmail.com"

internal data class SupportDiagnostics(
    val appVersion: String,
    val androidVersion: String,
    val deviceModel: String,
    val language: String
)

internal fun supportDiagnostics(context: Context): SupportDiagnostics {
    val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    val locale = context.resources.configuration.locales[0]
    return SupportDiagnostics(
        appVersion = version ?: "?",
        androidVersion = Build.VERSION.RELEASE ?: "?",
        deviceModel = Build.MODEL ?: "?",
        language = locale?.toLanguageTag() ?: "?"
    )
}

internal fun supportEmailIntent(resources: Resources, diagnostics: SupportDiagnostics): Intent =
    Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", SUPPORT_EMAIL, null)).apply {
        putExtra(Intent.EXTRA_SUBJECT, resources.getString(R.string.support_email_subject))
        putExtra(Intent.EXTRA_TEXT, resources.getString(
            R.string.support_email_body,
            diagnostics.appVersion,
            diagnostics.androidVersion,
            diagnostics.deviceModel,
            diagnostics.language
        ))
    }
