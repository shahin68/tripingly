package com.pindover.core.storage

import android.app.LocaleManager
import android.content.Context
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * Android 13 and later keep the app's language themselves (the phone's Settings > Apps > Pindover > Language), and
 * apply it from the start. Earlier versions keep it here, and [Locale.setDefault] applies it from the app's start
 * (this store is created with the app).
 */
internal class AndroidLanguageStore(private val context: Context) : LanguageStore {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        applyDefault(read())
    }

    override fun read(): String? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.getSystemService(LocaleManager::class.java).applicationLocales.takeUnless { it.isEmpty }?.get(0)?.toLanguageTag()
    } else {
        prefs.getString(KEY, null)
    }

    override fun write(tag: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales =
                tag?.let(LocaleList::forLanguageTags) ?: LocaleList.getEmptyLocaleList()
        } else {
            prefs.edit().run { if (tag == null) remove(KEY) else putString(KEY, tag) }.apply()
        }
        applyDefault(tag)
    }

    private fun applyDefault(tag: String?) =
        Locale.setDefault(tag?.let(Locale::forLanguageTag) ?: Resources.getSystem().configuration.locales[0])

    private companion object {
        const val PREFS_NAME = "pindover.language"
        const val KEY = "tag"
    }
}
