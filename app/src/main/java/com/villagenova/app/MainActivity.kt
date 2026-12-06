package com.villagenova.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import android.content.res.Configuration
import java.util.Locale
import com.villagenova.app.navigation.VillageNovaApp
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.LocalAppLanguage
import com.villagenova.app.utils.LocalAppStrings
import com.villagenova.app.utils.LocalTtsEnabled
import com.villagenova.app.utils.LocalVoiceInputEnabled
import com.villagenova.app.utils.LocalizationCatalog

/**
 * Single-activity host for VillageNova. Application UI and navigation live in [VillageNovaApp].
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        val appContainer = (application as VillageNovaApplication).appContainer
        setContent {
            val language by appContainer.languagePreferences.language.collectAsState()
            val voiceInputEnabled by appContainer.languagePreferences.voiceInputEnabled.collectAsState()
            val ttsEnabled by appContainer.languagePreferences.ttsEnabled.collectAsState()
            val strings = LocalizationCatalog.stringsFor(language)
            LaunchedEffect(language) {
                val locale = Locale.forLanguageTag(language.bcp47Tag)
                Locale.setDefault(locale)
                val config = Configuration(resources.configuration)
                config.setLocale(locale)
                @Suppress("DEPRECATION")
                resources.updateConfiguration(config, resources.displayMetrics)
            }
            CompositionLocalProvider(
                LocalAppLanguage provides language,
                LocalAppStrings provides strings,
                LocalVoiceInputEnabled provides voiceInputEnabled,
                LocalTtsEnabled provides ttsEnabled
            ) {
                VillageNovaTheme(darkTheme = false) {
                    VillageNovaApp(appContainer = appContainer)
                }
            }
        }
    }
}
