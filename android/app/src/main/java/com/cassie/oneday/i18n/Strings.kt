package com.cassie.oneday.i18n

import java.util.Locale

enum class AppLanguage { SYSTEM, ENGLISH, CHINESE }

object Strings {
    @Volatile var chosen: AppLanguage = AppLanguage.SYSTEM

    val isChinese: Boolean
        get() = when (chosen) {
            AppLanguage.CHINESE -> true
            AppLanguage.ENGLISH -> false
            AppLanguage.SYSTEM -> Locale.getDefault().language == "zh"
        }

    fun pick(zh: String, en: String) = if (isChinese) zh else en
}
