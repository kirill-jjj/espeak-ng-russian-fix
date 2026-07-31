/*
 * Copyright (C) 2015 Reece H. Dunn
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.reecedunn.espeak.test

import android.content.Context
import android.os.Build
import android.preference.PreferenceManager
import android.speech.tts.TextToSpeech
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reecedunn.espeak.LanguageSettings
import com.reecedunn.espeak.TtsService
import com.reecedunn.espeak.Voice
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.`is`
import org.hamcrest.Matchers.notNullValue
import org.hamcrest.Matchers.startsWith
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.HashSet
import java.util.Locale
import java.util.Set

@RunWith(AndroidJUnit4::class)
class TextToSpeechServiceTest {
    inner class TtsServiceTest(context: Context) : TtsService() {
        init {
            attachBaseContext(context)
        }

        fun getLanguagePublic(): Array<String> = super.onGetLanguage()

        fun isLanguageAvailablePublic(language: String, country: String, variant: String): Int =
            super.onIsLanguageAvailable(language, country, variant)

        fun loadLanguagePublic(language: String, country: String, variant: String): Int =
            super.onLoadLanguage(language, country, variant)

        fun getFeaturesForLanguagePublic(language: String, country: String, variant: String) =
            super.onGetFeaturesForLanguage(language, country, variant)

        fun getActiveVoice(): Voice? = matchingVoice

        fun selectLanguageWithFallbackPublic(language: String, country: String, variant: String): Int =
            super.selectLanguageWithFallback(language, country, variant)

        fun rebuildAvailableVoicesNow() {
            rebuildAvailableVoices()
        }

        @Suppress("NewApi")
        private fun getVoice(name: String): android.speech.tts.Voice? {
            for (voice in onGetVoices()) {
                if (voice.name == name) {
                    return voice
                }
            }
            return null
        }

        fun getVoicePublic(name: String): android.speech.tts.Voice? = getVoice(name)
    }

    private var service: TtsServiceTest? = null
    private var context: Context? = null

    @Before
    fun setUp() {
        var ctx = InstrumentationRegistry.getInstrumentation().targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            ctx = ctx.createDeviceProtectedStorageContext()
        }
        context = ctx
        service = TtsServiceTest(ctx)
        service?.onCreate()
    }

    @After
    fun tearDown() {
        val ctx = context
        if (ctx != null) {
            PreferenceManager.getDefaultSharedPreferences(ctx)
                .edit()
                .remove(LanguageSettings.PREF_SUPPORTED_LANGUAGES)
                .apply()
        }
        service?.onDestroy()
        service = null
    }

    private fun checkLanguage(locale: Array<String>, language: String, country: String, variant: String) {
        assertThat(locale.size, `is`(3))
        assertThat(locale[0], `is`(language))
        assertThat(locale[1], `is`(country))
        assertThat(locale[2], `is`(variant))
    }

    @Test
    fun testOnLoadLanguage() {
        // When loading language-only ("eng"), the selected voice depends on
        // HashMap iteration order among matching en-gb voices.
        assertThat(service?.loadLanguagePublic("eng", "", ""), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, startsWith("en-gb"))
        val defaultEnName = service?.getActiveVoice()?.name

        assertThat(service?.loadLanguagePublic("eng", "USA", ""), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "eng", "USA", "")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("en-us"))

        assertThat(service?.loadLanguagePublic("eng", "GBR", "scotland"), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "eng", "GBR", "scotland")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("en-gb-scotland"))

        assertThat(service?.loadLanguagePublic("eng", "USA", "rp"), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_AVAILABLE))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "eng", "USA", "")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("en-us"))

        assertThat(service?.loadLanguagePublic("eng", "", "scotland"), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`(defaultEnName))

        assertThat(service?.loadLanguagePublic("eng", "FRA", "rp"), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`(defaultEnName))

        assertThat(service?.loadLanguagePublic("eng", "FRA", ""), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`(defaultEnName))

        // Genuinely unsupported languages now fall back to the previously
        // loaded voice and report LANG_AVAILABLE so screen readers don't skip
        // the engine.
        assertThat(service?.loadLanguagePublic("ine", "", ""), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`(defaultEnName))
    }

    @Test
    fun testOnIsLanguageAvailable() {
        assertThat(service?.loadLanguagePublic("vie", "VNM", "central"), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE))

        assertThat(service?.isLanguageAvailablePublic("eng", "", ""), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))

        assertThat(service?.isLanguageAvailablePublic("eng", "USA", ""), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))

        assertThat(service?.isLanguageAvailablePublic("eng", "GBR", "scotland"), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))

        assertThat(service?.isLanguageAvailablePublic("eng", "USA", "rp"), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_AVAILABLE))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))

        assertThat(service?.isLanguageAvailablePublic("eng", "", "scotland"), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))

        assertThat(service?.isLanguageAvailablePublic("eng", "FRA", "rp"), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))

        assertThat(service?.isLanguageAvailablePublic("eng", "FRA", ""), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))

        // Genuinely unsupported languages now report LANG_AVAILABLE so that
        // screen readers don't skip the engine when other voices are loaded.
        assertThat(service?.isLanguageAvailablePublic("ine", "", ""), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))
    }

    @Test
    fun testOnGetDefaultVoiceNameFor() {
        assertThat(service?.loadLanguagePublic("vie", "VNM", "central"), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE))

        // The default voice for language-only depends on HashMap iteration order.
        val defaultEn = service?.onGetDefaultVoiceNameFor("eng", "", "")
        assertThat(defaultEn, startsWith("en-gb"))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))

        assertThat(service?.onGetDefaultVoiceNameFor("eng", "USA", ""), `is`("en-us"))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))

        assertThat(service?.onGetDefaultVoiceNameFor("eng", "GBR", "scotland"), `is`("en-gb-scotland"))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))

        assertThat(service?.onGetDefaultVoiceNameFor("eng", "USA", "rp"), `is`("en-us"))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))

        assertThat(service?.onGetDefaultVoiceNameFor("eng", "", "scotland"), `is`(defaultEn))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))

        assertThat(service?.onGetDefaultVoiceNameFor("eng", "FRA", "rp"), `is`(defaultEn))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))

        assertThat(service?.onGetDefaultVoiceNameFor("eng", "FRA", ""), `is`(defaultEn))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))

        assertThat(service?.onGetDefaultVoiceNameFor("ine", "", ""), `is`(null))
        checkLanguage(service?.getLanguagePublic() ?: emptyArray(), "vie", "VNM", "central")
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("vi-vn-x-central"))
    }

    @Test
    fun testLanguages() {
        for (data in VoiceData.voices) {
            assertThat(
                service?.isLanguageAvailablePublic(data.javaLanguage, data.javaCountry, data.variant),
                TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE),
            )
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
                assertThat(
                    service?.loadLanguagePublic(data.javaLanguage, data.javaCountry, data.variant),
                    TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE),
                )
                checkLanguage(service?.getLanguagePublic() ?: emptyArray(), data.javaLanguage, data.javaCountry, data.variant)
            } else {
                assertThat(service?.onGetDefaultVoiceNameFor(data.javaLanguage, data.javaCountry, data.variant), `is`(data.name))
                assertThat(service?.onLoadVoice(data.name), `is`(TextToSpeech.SUCCESS))

                val voice = service?.getVoicePublic(data.name)
                assertThat(voice, `is`(notNullValue()))

                val locale = voice?.locale
                assertThat(locale, `is`(notNullValue()))
                assertThat(locale?.getISO3Language(), `is`(data.javaLanguage))
                assertThat(locale?.getISO3Country(), `is`(data.javaCountry))
                assertThat(locale?.variant, `is`(data.variant))

                val features = service?.getFeaturesForLanguagePublic(data.javaLanguage, data.javaCountry, data.variant)
                assertThat(features, `is`(notNullValue()))
                assertThat(features?.size, `is`(0))
            }
        }
    }

    private fun setFilteredLanguages(vararg voiceIds: String) {
        val selected = HashSet<String>()
        for (id in voiceIds) {
            selected.add(id)
        }
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .putStringSet(LanguageSettings.PREF_SUPPORTED_LANGUAGES, selected)
            .commit()
        // SharedPreferences listener is dispatched on the main thread when
        // commit() is called from a non-main thread, so the service's filter
        // would otherwise rebuild asynchronously after our assertions run.
        service?.rebuildAvailableVoicesNow()
    }

    @Test
    fun testOnIsLanguageAvailable_filteredFallback() {
        // Filter to Russian only.
        setFilteredLanguages("rus")

        // English is not in the filtered set, but Russian is available.
        // Should report LANG_AVAILABLE so screen readers don't skip this engine.
        assertThat(
            service?.isLanguageAvailablePublic("eng", "", ""),
            TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE),
        )
    }

    @Test
    fun testOnLoadLanguage_filteredFallback_freshStart() {
        // Filter to Russian only.
        setFilteredLanguages("rus")

        // Fresh start: no voice loaded yet, requesting English.
        // Should fall back to Russian and report LANG_AVAILABLE.
        assertThat(
            service?.loadLanguagePublic("eng", "", ""),
            TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE),
        )
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("ru"))
    }

    @Test
    fun testOnLoadLanguage_filteredFallback_reusesExistingVoice() {
        // Load Russian first.
        assertThat(
            service?.loadLanguagePublic("rus", "", ""),
            TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE),
        )
        assertThat(service?.getActiveVoice()?.name, `is`("ru"))

        // Now filter to Russian only.
        setFilteredLanguages("rus")

        // Request English — should keep the previously loaded Russian voice.
        assertThat(
            service?.loadLanguagePublic("eng", "", ""),
            TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE),
        )
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("ru"))
    }

    @Test
    fun testSelectLanguageWithFallback_filteredToRussianOnly() {
        // Filter to Russian only.
        setFilteredLanguages("rus")

        // Fresh start: requesting English should fall back to Russian.
        val result = service?.selectLanguageWithFallbackPublic("eng", "", "")
        assertThat(result, `is`(TextToSpeech.SUCCESS))
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, `is`("ru"))
    }

    @Test
    fun testSelectLanguageWithFallback_supportedLanguageStillWorks() {
        // With all languages available, requesting English should work normally.
        val result = service?.selectLanguageWithFallbackPublic("eng", "", "")
        assertThat(result, `is`(TextToSpeech.SUCCESS))
        assertThat(service?.getActiveVoice(), `is`(notNullValue()))
        assertThat(service?.getActiveVoice()?.name, startsWith("en-gb"))
    }
}
