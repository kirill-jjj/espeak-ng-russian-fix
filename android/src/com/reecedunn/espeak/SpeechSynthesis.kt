/*
 * Copyright (C) 2012-2015 Reece H. Dunn
 * Copyright (C) 2011 Google Inc.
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

/*
 * This file implements the Java/Kotlin API to eSpeak using the JNI bindings.
 *
 * NOTE: The JNI layer (jni/jni/eSpeakService.c) uses statically registered
 * symbols (Java_com_reecedunn_espeak_SpeechSynthesis_*) and looks up
 * "nativeSynthCallback" via GetMethodID("([B)V"). Method names and the class
 * name MUST NOT be renamed.
 */

package com.reecedunn.espeak

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.util.DisplayMetrics
import android.util.Log
import java.io.File
import java.util.Locale
import java.util.MissingResourceException

class SpeechSynthesis(
    context: Context,
    private val callback: SynthReadyCallback?,
) {
    // First, ensure the data directory exists, otherwise init will crash.
    private val dataPath: File = CheckVoiceData.getDataPath(context)

    private var initialized = false
    var sampleRate = 0
        private set

    init {
        if (!dataPath.exists()) {
            Log.e(TAG, "Missing voice data")
            dataPath.mkdirs()
        }
        attemptInit()
    }

    val channelCount: Int
        get() = CHANNEL_COUNT_MONO

    val audioFormat: Int
        get() = FORMAT_PCM_S16

    private fun getLocaleFromLanguageName(name: String): Locale? {
        localeFixes[name]?.let { return it }
        val parts = name.split("-")
        return when (parts.size) {
            1 -> Locale(parts[0])
            2 -> Locale(parts[0], parts[1])
            3 -> Locale(parts[0], parts[1], parts[2])
            4 -> Locale(parts[0], parts[1], parts[3])
            else -> null
        }
    }

    fun getAvailableVoices(): List<Voice> {
        val voices = mutableListOf<Voice>()
        val results = nativeGetAvailableVoices()
        voiceCount = results.size / 4

        for (i in results.indices step 4) {
            val name = results[i]
            val identifier = results[i + 1]
            val gender = results[i + 2].toInt()
            val age = results[i + 3].toInt()

            try {
                val locale = if (identifier == "asia/fa-en-us") {
                    throw IllegalArgumentException("Voice '$identifier' is a duplicate voice.")
                } else {
                    getLocaleFromLanguageName(name)
                        ?: throw IllegalArgumentException("Locale not supported.")
                }

                if (locale.getISO3Language().isEmpty()) {
                    throw IllegalArgumentException("Language '${locale.language}' not supported.")
                }

                if (locale.getISO3Country().isEmpty() && locale.country.isNotEmpty()) {
                    throw IllegalArgumentException("Country '${locale.country}' not supported.")
                }

                voices.add(Voice(name, identifier, gender, age, locale))
            } catch (e: MissingResourceException) {
                // Android 4.3 throws this exception if the 3-letter language
                // (e.g. nci) or country (e.g. 021) code is missing for a locale.
                // Earlier versions return an empty string (handled above).
                Log.d(TAG, "getAvailableResources: skipping $name => ${e.message}")
            } catch (e: IllegalArgumentException) {
                Log.d(TAG, "getAvailableResources: skipping $name => ${e.message}")
            }
        }

        return voices
    }

    fun setVoice(voice: Voice, variant: VoiceVariant) {
        // NOTE: espeak_SetVoiceByProperties does not support specifying the
        // voice variant (e.g. klatt), but espeak_SetVoiceByName does.
        if (variant.variant == null) {
            nativeSetVoiceByProperties(voice.name, variant.gender, variant.age)
        } else {
            nativeSetVoiceByName(voice.identifier + "+" + variant.variant)
        }
    }

    fun setPunctuationCharacters(characters: String?) {
        nativeSetPunctuationCharacters(characters)
    }

    fun synthesize(text: String, isSsml: Boolean) {
        nativeSynthesize(text, isSsml)
    }

    fun stop() {
        nativeStop()
    }

    /** Called from native code (GetMethodID "nativeSynthCallback" "([B)V"). */
    private fun nativeSynthCallback(audioData: ByteArray?) {
        val cb = callback ?: return
        if (audioData == null) {
            cb.onSynthDataComplete()
        } else {
            cb.onSynthDataReady(audioData)
        }
    }

    private fun attemptInit() {
        if (initialized) {
            return
        }

        if (!VoiceDataInstaller.hasBaseResources(dataPath)) {
            Log.e(TAG, "Missing base resources")
            return
        }

        sampleRate = nativeCreate(dataPath.parentFile.path)
        if (sampleRate == 0) {
            Log.e(TAG, "Failed to initialize speech synthesis library")
            return
        }

        Log.i(TAG, "Initialized synthesis library with sample rate = $sampleRate")

        initialized = true
    }

    enum class UnitType {
        PERCENTAGE,
        WORDS_PER_MINUTE,
        /** One of the PUNCT_* constants. */
        PUNCTUATION,
    }

    inner class Parameter(
        private val id: Int,
        val minValue: Int,
        val maxValue: Int,
        val unitType: UnitType,
    ) {
        val defaultValue: Int
            get() = nativeGetParameter(id, 0)

        val value: Int
            get() = nativeGetParameter(id, 1)

        fun setValue(value: Int, scale: Int) {
            setValue((value * scale) / 100)
        }

        fun setValue(value: Int) {
            nativeSetParameter(id, value)
        }
    }

    /** Speech rate. */
    val rate: Parameter = Parameter(1, 80, 450, UnitType.WORDS_PER_MINUTE)

    /** Audio volume. */
    val volume: Parameter = Parameter(2, 0, 200, UnitType.PERCENTAGE)

    /** Base pitch. */
    val pitch: Parameter = Parameter(3, 0, 100, UnitType.PERCENTAGE)

    /** Pitch range (monotone = 0). */
    val pitchRange: Parameter = Parameter(4, 0, 100, UnitType.PERCENTAGE)

    /** Which punctuation characters to announce. */
    val punctuation: Parameter = Parameter(5, 0, 2, UnitType.PUNCTUATION)

    interface SynthReadyCallback {
        fun onSynthDataReady(audioData: ByteArray)
        fun onSynthDataComplete()
    }

    companion object {
        private const val TAG = "SpeechSynthesis"

        const val GENDER_UNSPECIFIED = 0
        const val GENDER_MALE = 1
        const val GENDER_FEMALE = 2

        const val AGE_ANY = 0
        const val AGE_YOUNG = 12
        const val AGE_OLD = 60

        const val CHANNEL_COUNT_MONO = 1
        const val FORMAT_PCM_S16 = 2

        /** Don't announce any punctuation characters. */
        const val PUNCT_NONE = 0

        /** Announce every punctuation character. */
        const val PUNCT_ALL = 1

        /** Announce some of the punctuation characters. */
        const val PUNCT_SOME = 2

        init {
            System.loadLibrary("ttsespeak")
            nativeClassInit()
        }

        @Volatile
        private var voiceCount = 0

        @JvmStatic
        fun getVersion(): String = nativeGetVersion()

        @JvmStatic
        fun getVoiceCount(): Int = voiceCount

        @JvmStatic
        fun getSampleText(context: Context, locale: Locale): String {
            val metrics: DisplayMetrics = context.resources.displayMetrics
            val config: Configuration = context.resources.configuration

            val language = getIanaLanguageCode(locale.language)
            val country = getIanaCountryCode(locale.country)
            @Suppress("DEPRECATION")
            config.locale = Locale(language, country, locale.variant)

            @Suppress("DEPRECATION")
            val res = Resources(context.assets, metrics, config)
            @Suppress("DEPRECATION")
            return res.getString(R.string.sample_text, config.locale.getDisplayName(config.locale))
        }

        @JvmStatic
        fun getIanaLanguageCode(code: String): String =
            getIanaLocaleCode(code, mJavaToIanaLanguageCode)

        @JvmStatic
        fun getIanaCountryCode(code: String): String =
            getIanaLocaleCode(code, mJavaToIanaCountryCode)

        private fun getIanaLocaleCode(code: String, javaToIana: Map<String, String>): String =
            javaToIana[code] ?: code

        // NOTE: These JNI symbols are statically registered in eSpeakService.c.
        @JvmStatic
        private external fun nativeClassInit(): Boolean

        private external fun nativeCreate(path: String): Int

        @JvmStatic
        private external fun nativeGetVersion(): String

        private external fun nativeGetAvailableVoices(): Array<String>

        private external fun nativeSetVoiceByName(name: String): Boolean

        private external fun nativeSetVoiceByProperties(language: String, gender: Int, age: Int): Boolean

        private external fun nativeSetParameter(parameter: Int, value: Int): Boolean

        private external fun nativeGetParameter(parameter: Int, current: Int): Int

        private external fun nativeSetPunctuationCharacters(characters: String?): Boolean

        private external fun nativeSynthesize(text: String, isSsml: Boolean): Boolean

        private external fun nativeStop(): Boolean

        private val mJavaToIanaLanguageCode = mapOf(
            "afr" to "af",
            "amh" to "am",
            "ara" to "ar",
            "arg" to "an",
            "asm" to "as",
            "aze" to "az",
            "bul" to "bg",
            "ben" to "bn",
            "bos" to "bs",
            "cat" to "ca",
            "ces" to "cs",
            "cym" to "cy",
            "dan" to "da",
            "deu" to "de",
            "ell" to "el",
            "eng" to "en",
            "epo" to "eo",
            "spa" to "es",
            "est" to "et",
            "eus" to "eu",
            "fas" to "fa",
            "fin" to "fi",
            "fra" to "fr",
            "gle" to "ga",
            "gla" to "gd",
            "grn" to "gn",
            "guj" to "gu",
            "hin" to "hi",
            "hrv" to "hr",
            "hun" to "hu",
            "hye" to "hy",
            "ina" to "ia",
            "ind" to "in", // NOTE: The deprecated 'in' code is used by Java/Android.
            "isl" to "is",
            "ita" to "it",
            "jpn" to "ja",
            "kat" to "ka",
            "kal" to "kl",
            "kan" to "kn",
            "kir" to "ky",
            "kor" to "ko",
            "kur" to "ku",
            "lat" to "la",
            "lit" to "lt",
            "lav" to "lv",
            "mkd" to "mk",
            "mal" to "ml",
            "mar" to "mr",
            "mlt" to "mt",
            "mri" to "mi",
            "msa" to "ms",
            "mya" to "my",
            "nep" to "ne",
            "nld" to "nl",
            "nob" to "nb",
            "nor" to "no",
            "ori" to "or",
            "orm" to "om",
            "pan" to "pa",
            "pol" to "pl",
            "por" to "pt",
            "ron" to "ro",
            "rus" to "ru",
            "sin" to "si",
            "slk" to "sk",
            "slv" to "sl",
            "snd" to "sd",
            "sqi" to "sq",
            "srp" to "sr",
            "swe" to "sv",
            "swa" to "sw",
            "tam" to "ta",
            "tel" to "te",
            "tat" to "tt",
            "tsn" to "tn",
            "tur" to "tr",
            "urd" to "ur",
            "vie" to "vi",
            "zho" to "zh",
        )

        private val mJavaToIanaCountryCode = mapOf(
            "ARM" to "AM",
            "BEL" to "BE",
            "BRA" to "BR",
            "CHE" to "CH",
            "FRA" to "FR",
            "GBR" to "GB",
            "HKG" to "HK",
            "JAM" to "JM",
            "MEX" to "MX",
            "PRT" to "PT",
            "USA" to "US",
            "VNM" to "VN",
        )

        // Fix up BCP47 locales not handled correctly by Android:
        private val localeFixes = mapOf(
            "cmn" to Locale("zh"),
            "en-029" to Locale("en", "JM"),
            "es-419" to Locale("es", "MX"),
            "hy-arevmda" to Locale("hy", "AM", "arevmda"), // hy-arevmda crashes on Android 5.0
            "yue" to Locale("zh", "HK"),
        )
    }
}
