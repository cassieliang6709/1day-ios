package com.cassie.oneday.ui.settings

import android.content.Context
import com.cassie.oneday.i18n.AppLanguage
import com.cassie.oneday.i18n.Strings

// android/PORTING.md "Already built" doesn't cover persisted display settings; this package owns them.
private const val PREFS_NAME = "oneday.settings"
private const val LANGUAGE_KEY = "language"
private const val APPEARANCE_KEY = "appearance"

enum class AppAppearance { SYSTEM, LIGHT, DARK }

private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

fun savedLanguage(context: Context): AppLanguage =
    prefs(context).getString(LANGUAGE_KEY, null)?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
        ?: AppLanguage.SYSTEM

fun saveLanguage(context: Context, language: AppLanguage) {
    prefs(context).edit().putString(LANGUAGE_KEY, language.name).apply()
    Strings.chosen = language
}

// Called from OneDayApp.onCreate so Strings.pick() is correct before the first screen draws.
fun applySavedLanguage(context: Context) {
    Strings.chosen = savedLanguage(context)
}

fun savedAppearance(context: Context): AppAppearance =
    prefs(context).getString(APPEARANCE_KEY, null)?.let { runCatching { AppAppearance.valueOf(it) }.getOrNull() }
        ?: AppAppearance.SYSTEM

fun saveAppearance(context: Context, appearance: AppAppearance) {
    prefs(context).edit().putString(APPEARANCE_KEY, appearance.name).apply()
}

fun AppLanguage.displayName(): String = when (this) {
    AppLanguage.SYSTEM -> Strings.pick("跟随系统", "System")
    AppLanguage.ENGLISH -> "English"
    AppLanguage.CHINESE -> "中文"
}

fun AppAppearance.displayName(): String = when (this) {
    AppAppearance.SYSTEM -> Strings.pick("跟随系统", "System")
    AppAppearance.LIGHT -> Strings.pick("浅色", "Light")
    AppAppearance.DARK -> Strings.pick("深色", "Dark")
}
