package com.example.taskorganizer

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import androidx.test.runner.AndroidJUnitRunner
import java.util.Locale

// UI tests assert Italian copy, so pin the app language instead of depending on the device language.
class ItalianLocaleTestRunner : AndroidJUnitRunner() {
    private var previousLocales: LocaleList? = null

    override fun onCreate(arguments: Bundle?) {
        // shortcut: per-app locales need API 33+, so older devices must run in Italian; switch to an AppCompat locale if that matters.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val manager = targetContext.getSystemService(LocaleManager::class.java)
            previousLocales = manager.applicationLocales
            manager.applicationLocales = LocaleList.forLanguageTags("it-IT")
        }
        super.onCreate(arguments)
    }

    override fun finish(resultCode: Int, results: Bundle?) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                previousLocales?.let { targetContext.getSystemService(LocaleManager::class.java).applicationLocales = it }
            }
        } finally {
            super.finish(resultCode, results)
        }
    }
}

// Per-app locales do not reach the instrumentation target context used to build notifications.
fun italianContext(base: Context): Context =
    base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocale(Locale.ITALIAN) })
