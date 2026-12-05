package com.villagenova.app.data.local

import android.content.Context
import android.content.SharedPreferences
import com.villagenova.app.utils.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LanguagePreferences(context: Context) {
    private val preferences: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _language = MutableStateFlow(loadLanguage())
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _voiceInputEnabled = MutableStateFlow(
        preferences.getBoolean(KEY_VOICE_INPUT, true)
    )
    val voiceInputEnabled: StateFlow<Boolean> = _voiceInputEnabled.asStateFlow()

    private val _ttsEnabled = MutableStateFlow(preferences.getBoolean(KEY_TTS, false))
    val ttsEnabled: StateFlow<Boolean> = _ttsEnabled.asStateFlow()

    private fun loadLanguage(): AppLanguage =
        AppLanguage.fromCode(preferences.getString(KEY_LANGUAGE, AppLanguage.ENGLISH.code))

    fun setLanguage(language: AppLanguage) {
        preferences.edit().putString(KEY_LANGUAGE, language.code).apply()
        _language.value = language
    }

    fun setVoiceInputEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_VOICE_INPUT, enabled).apply()
        _voiceInputEnabled.value = enabled
    }

    fun setTtsEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_TTS, enabled).apply()
        _ttsEnabled.value = enabled
    }

    private companion object {
        const val PREFS_NAME = "villagenova_language_preferences"
        const val KEY_LANGUAGE = "preferred_language"
        const val KEY_VOICE_INPUT = "voice_input_enabled"
        const val KEY_TTS = "tts_enabled"
    }
}
