package com.sira.loupe.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Current settings, saved on every change. */
class SettingsStore(private val prefs: SharedPreferences) {

    private val _settings = MutableStateFlow(SettingsCodec.decode(prefs.all))
    val settings: StateFlow<LoupeSettings> = _settings.asStateFlow()

    fun update(change: (LoupeSettings) -> LoupeSettings) {
        val changed = change(_settings.value)
        _settings.value = changed
        prefs.edit {
            SettingsCodec.encode(changed).forEach { (key, value) -> putString(key, value) }
        }
    }
}
