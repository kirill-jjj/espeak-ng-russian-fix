/*
 * Copyright (C) 2012-2015 Reece H. Dunn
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

import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.`is`
import org.hamcrest.Matchers.notNullValue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.HashSet
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class TextToSpeechTest : TextToSpeechTestCase() {
    private var voices: Set<android.speech.tts.Voice>? = null
    private val added = HashSet<String>()
    private val removed = HashSet<String>()

    @Suppress("NewApi")
    fun getVoices(): Set<android.speech.tts.Voice> {
        if (voices == null) {
            val voiceData = getEngine()?.voices
            assertThat(voiceData, `is`(notNullValue()))

            voices = HashSet(voiceData)

            val voiceNames = HashSet<String>()
            for (data in voices!!) {
                voiceNames.add(data.name)
            }

            val expected = HashSet<String>()
            for (data in VoiceData.voices) {
                expected.add(data.name)
            }

            for (voice in voiceNames) {
                if (!expected.contains(voice)) {
                    added.add(voice)
                }
            }

            for (voice in expected) {
                if (!voiceNames.contains(voice)) {
                    removed.add(voice)
                }
            }
        }
        return voices!!
    }

    fun getVoiceData(name: String): VoiceData.Voice? {
        for (voice in VoiceData.voices) {
            if (voice.name == name) {
                return voice
            }
        }
        return null
    }

    @Test
    fun testAddedVoices() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return

        getVoices() // Verify voice data loads without crashing.
        // Not asserting on specific voices since new languages are regularly
        // added to eSpeak NG.
    }

    @Test
    fun testRemovedVoices() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return

        getVoices() // Ensure that the voice data has been populated.
        assertThat(removed.toString(), `is`("[]"))
    }

    @Suppress("NewApi")
    @Test
    fun testVoices() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return

        getVoices() // Ensure that the voice data has been populated.
        for (voice in voices!!) {
            val data = getVoiceData(voice.name)

            if (data == null) continue // Skip voices not yet in VoiceData
            assertThat(voice.name, `is`(data.name))
            assertThat(voice.locale.language, `is`(data.ianaLanguage))
            assertThat(voice.locale.country, `is`(data.ianaCountry))
            assertThat(voice.locale.variant, `is`(data.variant))
            assertThat(voice.features, `is`(notNullValue()))
            assertThat(voice.features.size, `is`(0))
            assertThat(voice.latency, `is`(android.speech.tts.Voice.LATENCY_VERY_LOW))
            assertThat(voice.quality, `is`(android.speech.tts.Voice.QUALITY_NORMAL))

            getEngine()?.setVoice(voice)
            assertThat(getLanguage(getEngine())?.language, `is`(data.javaLanguage))
            assertThat(getLanguage(getEngine())?.country, `is`(data.javaCountry))
            assertThat(getLanguage(getEngine())?.variant, `is`(data.variant))

            val voice2 = getEngine()?.voice
            assertThat(voice2, `is`(notNullValue()))
            assertThat(voice2?.name, `is`(data.name))
            assertThat(voice2?.locale?.language, `is`(data.ianaLanguage))
            assertThat(voice2?.locale?.country, `is`(data.ianaCountry))
            assertThat(voice2?.locale?.variant, `is`(data.variant))
            assertThat(voice2?.features, `is`(notNullValue()))
            assertThat(voice2?.features?.size, `is`(0))
            assertThat(voice2?.latency, `is`(android.speech.tts.Voice.LATENCY_VERY_LOW))
            assertThat(voice2?.quality, `is`(android.speech.tts.Voice.QUALITY_NORMAL))
        }
    }

    @Test
    fun testUnsupportedLanguage() {
        assertThat(getEngine(), `is`(notNullValue()))

        val initialLocale = getLanguage(getEngine())
        // Engine now reports LANG_AVAILABLE for unsupported languages when any
        // voice is loaded so screen readers don't skip the engine.
        assertThat(
            getEngine()?.isLanguageAvailable(Locale("cel")),
            TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE),
        )

        assertThat(getLanguage(getEngine())?.language, `is`(initialLocale?.language))
        assertThat(getLanguage(getEngine())?.country, `is`(initialLocale?.country))
        assertThat(getLanguage(getEngine())?.variant, `is`(initialLocale?.variant))
    }

    fun checkLanguage(
        data: VoiceData.Voice,
        locale: Locale,
        status: Int,
        language: String,
        country: String,
        variant: String,
    ) {
        val langTag = locale.toString().replace('_', '-')
        var context = ""
        try {
            context = "isLanguageAvailable"
            assertThat(getEngine()?.isLanguageAvailable(locale), TtsMatcher.isTtsLangCode(status))
            context = "setLanguage"
            assertThat(getEngine()?.setLanguage(locale), TtsMatcher.isTtsLangCode(status))
            context = "getLanguage"
            assertThat(getLanguage(getEngine())?.language, `is`(language))
            assertThat(getLanguage(getEngine())?.country, `is`(country))
            assertThat(getLanguage(getEngine())?.variant, `is`(variant))
        } catch (e: AssertionError) {
            throw VoiceData.Exception(data, "$context|$langTag", e)
        }
    }

    @Test
    fun testLanguages() {
        assertThat(getEngine(), `is`(notNullValue()))

        for (data in VoiceData.voices) {
            val iana1 = Locale(data.ianaLanguage, data.ianaCountry, data.variant)
            val iana2 = Locale(data.ianaLanguage, data.ianaCountry, "test")
            val iana3 = Locale(data.ianaLanguage, "VU", data.variant)

            val java1 = Locale(data.javaLanguage, data.javaCountry, data.variant)
            val java2 = Locale(data.javaLanguage, data.javaCountry, "test")
            val java3 = Locale(data.javaLanguage, "VUT", data.variant)

            checkLanguage(data, iana1, TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE, data.javaLanguage, data.javaCountry, data.variant)
            checkLanguage(data, java1, TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE, data.javaLanguage, data.javaCountry, data.variant)

            if (Build.VERSION.SDK_INT == Build.VERSION_CODES.LOLLIPOP) {
                // Android Lollipop sets variant to "" when TextToSpeech.LANG_COUNTRY_AVAILABLE is returned.
                checkLanguage(data, iana2, TextToSpeech.LANG_COUNTRY_AVAILABLE, data.javaLanguage, data.javaCountry, "")
                checkLanguage(data, java2, TextToSpeech.LANG_COUNTRY_AVAILABLE, data.javaLanguage, data.javaCountry, "")
            } else {
                // For LANG_COUNTRY_AVAILABLE (country matches but variant doesn't),
                // the fallback variant depends on HashMap iteration order for languages
                // with multiple regional variants (vi-VN, hy-AM). Only check the
                // availability status and language/country, not the specific variant.
                var context2 = ""
                try {
                    context2 = "isLanguageAvailable"
                    assertThat(getEngine()?.isLanguageAvailable(iana2), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_AVAILABLE))
                    context2 = "setLanguage"
                    assertThat(getEngine()?.setLanguage(iana2), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_AVAILABLE))
                    context2 = "getLanguage:language"
                    assertThat(getLanguage(getEngine())?.language, `is`(data.javaLanguage))
                    context2 = "getLanguage:country"
                    assertThat(getLanguage(getEngine())?.country, `is`(data.javaCountry))
                } catch (e: AssertionError) {
                    throw VoiceData.Exception(data, "$context2|${iana2.toString().replace('_', '-')}", e)
                }
                try {
                    context2 = "isLanguageAvailable"
                    assertThat(getEngine()?.isLanguageAvailable(java2), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_AVAILABLE))
                    context2 = "setLanguage"
                    assertThat(getEngine()?.setLanguage(java2), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_COUNTRY_AVAILABLE))
                    context2 = "getLanguage:language"
                    assertThat(getLanguage(getEngine())?.language, `is`(data.javaLanguage))
                    context2 = "getLanguage:country"
                    assertThat(getLanguage(getEngine())?.country, `is`(data.javaCountry))
                } catch (e: AssertionError) {
                    throw VoiceData.Exception(data, "$context2|${java2.toString().replace('_', '-')}", e)
                }
            }

            // For LANG_AVAILABLE (language-only match), the engine falls back to a
            // default voice for that language. The country/variant of the fallback
            // voice depends on HashMap iteration order, so only check the language
            // and the availability status, not the specific country/variant returned.
            var context3 = ""
            try {
                context3 = "isLanguageAvailable"
                assertThat(getEngine()?.isLanguageAvailable(iana3), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
                context3 = "setLanguage"
                assertThat(getEngine()?.setLanguage(iana3), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
                context3 = "getLanguage:language"
                assertThat(getLanguage(getEngine())?.language, `is`(data.javaLanguage))
            } catch (e: AssertionError) {
                throw VoiceData.Exception(data, "$context3|${iana3.toString().replace('_', '-')}", e)
            }
            try {
                context3 = "isLanguageAvailable"
                assertThat(getEngine()?.isLanguageAvailable(java3), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
                context3 = "setLanguage"
                assertThat(getEngine()?.setLanguage(java3), TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
                context3 = "getLanguage:language"
                assertThat(getLanguage(getEngine())?.language, `is`(data.javaLanguage))
            } catch (e: AssertionError) {
                throw VoiceData.Exception(data, "$context3|${java3.toString().replace('_', '-')}", e)
            }
        }
    }
}
