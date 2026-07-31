/*
 * Copyright (C) 2022 Beka Gozalishvili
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
 * This file implements the Android Text-to-Speech engine for eSpeak.
 *
 * Android Version: 4.0 (Ice Cream Sandwich)
 * API Version:     14
 */

package com.reecedunn.espeak

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.preference.PreferenceManager
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.util.Log
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Implements the eSpeak engine as a [TextToSpeechService].
 */
@SuppressLint("NewApi")
open class TtsService : TextToSpeechService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var engine: SpeechSynthesis? = null
    private var callback: SynthesisCallback? = null

    private var allVoices: List<Voice> = emptyList()
    private val availableVoices = HashMap<String, Voice>()
    protected var matchingVoice: Voice? = null

    private var preferences: SharedPreferences? = null

    private val onPreferencesChanged =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (LanguageSettings.PREF_SUPPORTED_LANGUAGES == key) {
                rebuildAvailableVoices()
            }
        }

    override fun onCreate() {
        storageContext = EspeakApp.getStorageContext() ?: this
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            storageContext?.moveSharedPreferencesFrom(this, "$packageName" + "_preferences")
        }
        preferences = PreferenceManager.getDefaultSharedPreferences(storageContext)
        preferences?.registerOnSharedPreferenceChangeListener(onPreferencesChanged)

        // Voice data extraction is moved off the main thread. Until it
        // completes, synthesis requests fall back to on-demand initialization
        // (which is a no-op while the base resources are missing).
        val ctx = storageContext ?: return
        scope.launch {
            val needExtract =
                !VoiceDataInstaller.hasBaseResources(ctx) || VoiceDataInstaller.canUpgradeResources(ctx)
            if (needExtract) {
                withContext(Dispatchers.IO) {
                    VoiceDataInstaller.extractVoiceData(ctx)
                }
            }
            initializeTtsEngine()
        }
        super.onCreate()
    }

    override fun onDestroy() {
        super.onDestroy()
        preferences?.unregisterOnSharedPreferenceChangeListener(onPreferencesChanged)
        scope.cancel()
    }

    /**
     * Sets up the native eSpeak engine.
     */
    private fun initializeTtsEngine() {
        engine?.stop()
        val ctx = storageContext ?: return
        engine = SpeechSynthesis(ctx, mSynthCallback)
        matchingVoice = null
        val voices = engine?.getAvailableVoices() ?: emptyList()
        synchronized(availableVoices) {
            allVoices = voices
            if (DEBUG) Log.i(TAG, "initializeTtsEngine(): loaded voices=${allVoices.size}")
        }
        rebuildAvailableVoices()
    }

    override fun onGetLanguage(): Array<String> {
        // This is used to specify the language requested from GetSampleText.
        val voice = synchronized(availableVoices) { matchingVoice }
        if (voice == null) {
            return arrayOf("eng", "GBR", "")
        }
        return arrayOf(
            voice.locale.getISO3Language(),
            voice.locale.getISO3Country(),
            voice.locale.variant,
        )
    }

    private fun findVoice(language: String, country: String, variant: String): VoiceMatch {
        val ctx = storageContext ?: return VoiceMatch(null, TextToSpeech.LANG_MISSING_DATA)
        if (!VoiceDataInstaller.hasBaseResources(ctx)) {
            return VoiceMatch(null, TextToSpeech.LANG_MISSING_DATA)
        }

        val query = Locale(language, country, variant)

        var languageVoice: Voice? = null
        var countryVoice: Voice? = null

        synchronized(availableVoices) {
            for (voice in availableVoices.values) {
                when (voice.match(query)) {
                    TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE ->
                        return VoiceMatch(voice, TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE)
                    TextToSpeech.LANG_COUNTRY_AVAILABLE -> countryVoice = voice
                    TextToSpeech.LANG_AVAILABLE -> languageVoice = voice
                }
            }
        }

        return when {
            languageVoice == null -> VoiceMatch(null, TextToSpeech.LANG_NOT_SUPPORTED)
            countryVoice == null -> VoiceMatch(languageVoice, TextToSpeech.LANG_AVAILABLE)
            else -> VoiceMatch(countryVoice, TextToSpeech.LANG_COUNTRY_AVAILABLE)
        }
    }

    private fun getDefaultVoiceFor(language: String, country: String, variant: String): VoiceMatch {
        val match = findVoice(language, country, variant)
        return when (match.result) {
            TextToSpeech.LANG_AVAILABLE -> {
                if (language == "fr" || language == "fra") {
                    VoiceMatch(findVoice(language, "FRA", "").voice, match.result)
                } else if (language == "pt" || language == "por") {
                    VoiceMatch(findVoice(language, "PRT", "").voice, match.result)
                } else {
                    VoiceMatch(findVoice(language, "", "").voice, match.result)
                }
            }
            TextToSpeech.LANG_COUNTRY_AVAILABLE -> {
                if ((language == "vi" || language == "vie") && (country == "VN" || country == "VNM")) {
                    VoiceMatch(findVoice(language, country, "hue").voice, match.result)
                } else {
                    VoiceMatch(findVoice(language, country, "").voice, match.result)
                }
            }
            else -> match
        }
    }

    override fun onIsLanguageAvailable(language: String, country: String, variant: String): Int {
        val result = findVoice(language, country, variant).result
        if (result == TextToSpeech.LANG_NOT_SUPPORTED) {
            // When the requested language is filtered out but other voices are
            // available, report the language as available so that screen readers
            // (e.g. Jieshuo) don't skip this engine entirely.
            synchronized(availableVoices) {
                if (availableVoices.isNotEmpty()) {
                    return TextToSpeech.LANG_AVAILABLE
                }
            }
        }
        return result
    }

    override fun onLoadLanguage(language: String, country: String, variant: String): Int {
        val match = getDefaultVoiceFor(language, country, variant)
        if (match.voice != null) {
            synchronized(availableVoices) {
                matchingVoice = match.voice
            }
            return match.result
        }
        if (match.result == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Fall back to a previously selected or available voice so that
            // screen readers requesting the system language still get speech.
            synchronized(availableVoices) {
                if (matchingVoice != null) {
                    return TextToSpeech.LANG_AVAILABLE
                }
                if (availableVoices.isNotEmpty()) {
                    matchingVoice = availableVoices.values.iterator().next()
                    return TextToSpeech.LANG_AVAILABLE
                }
            }
        }
        return match.result
    }

    override fun onGetFeaturesForLanguage(lang: String, country: String, variant: String): Set<String> =
        emptySet()

    override fun onGetDefaultVoiceNameFor(language: String, country: String, variant: String): String? =
        getDefaultVoiceFor(language, country, variant).voice?.name

    override fun onGetVoices(): List<android.speech.tts.Voice> {
        rebuildAvailableVoices()
        val voices = mutableListOf<android.speech.tts.Voice>()
        synchronized(availableVoices) {
            for (voice in availableVoices.values) {
                val quality = android.speech.tts.Voice.QUALITY_NORMAL
                val latency = android.speech.tts.Voice.LATENCY_VERY_LOW
                val locale = Locale(voice.locale.getISO3Language(), voice.locale.getISO3Country(), voice.locale.variant)
                val features = onGetFeaturesForLanguage(locale.language, locale.country, locale.variant)
                voices.add(android.speech.tts.Voice(voice.name, voice.locale, quality, latency, false, features))
            }
        }
        return voices
    }

    override fun onIsValidVoiceName(name: String): Int {
        synchronized(availableVoices) {
            return if (availableVoices[name] == null) TextToSpeech.ERROR else TextToSpeech.SUCCESS
        }
    }

    override fun onLoadVoice(name: String): Int {
        synchronized(availableVoices) {
            val voice = availableVoices[name] ?: return TextToSpeech.ERROR
            matchingVoice = voice
            return TextToSpeech.SUCCESS
        }
    }

    override fun onStop() {
        Log.i(TAG, "Received stop request.")
        engine?.stop()
    }

    @Suppress("DEPRECATION")
    private fun getRequestString(request: SynthesisRequest): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            request.charSequenceText?.toString()
        } else {
            request.text
        }

    protected fun selectLanguageWithFallback(language: String, country: String, variant: String): Int {
        return when (val result = onLoadLanguage(language, country, variant)) {
            TextToSpeech.LANG_MISSING_DATA -> TextToSpeech.ERROR
            TextToSpeech.LANG_NOT_SUPPORTED -> {
                // fall back to a previously selected or available voice instead of failing.
                // This allows screen readers that request the system language (e.g. Jieshuo)
                // to still work when the user has selected only other languages.
                synchronized(availableVoices) {
                    // Prefer reusing the last matching voice if one is already selected.
                    if (matchingVoice != null) {
                        return TextToSpeech.SUCCESS
                    }
                    // Otherwise, pick an arbitrary available voice if any exist.
                    if (availableVoices.isNotEmpty()) {
                        matchingVoice = availableVoices.values.iterator().next()
                        return TextToSpeech.SUCCESS
                    }
                }
                // No previous voice and no available voices to fall back to.
                TextToSpeech.ERROR
            }
            else -> TextToSpeech.SUCCESS
        }
    }

    private fun selectVoice(request: SynthesisRequest): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val name = request.voiceName
            if (!name.isNullOrEmpty()) {
                return onLoadVoice(name)
            }
        }
        return selectLanguageWithFallback(request.language, request.country, request.variant)
    }

    override fun onSynthesizeText(request: SynthesisRequest, callback: SynthesisCallback) {
        val engine = engine ?: run {
            // Voice data may still be extracting on Dispatchers.IO. Try to
            // initialize on demand; this is a no-op until base resources exist.
            initializeTtsEngine()
            this.engine ?: return
        }

        if (selectVoice(request) == TextToSpeech.ERROR) {
            return
        }

        val voice = synchronized(availableVoices) { matchingVoice } ?: return

        var text = getRequestString(request) ?: return

        if (DEBUG) {
            Log.i(TAG, "Received synthesis request: {language=\"${voice.name}\"}")

            val params: Bundle = request.params
            for (key in params.keySet()) {
                Log.v(TAG, "Synthesis request contained param {$key, ${params.get(key)}}")
            }
        }

        if (text.startsWith("<?xml")) {
            // eSpeak does not recognise/skip "<?...?>" preprocessing tags,
            // so need to remove these before passing to synthesize.
            text = text.substring(text.indexOf("?>") + 2).trim()
        }

        this.callback = callback
        callback.start(engine.sampleRate, engine.audioFormat, engine.channelCount)

        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(storageContext), engine)
        engine.setVoice(voice, settings.voiceVariant)

        var rate = settings.rate
        var rateScale = request.speechRate
        if (rateScale <= 0) {
            rateScale = 100
        }
        rate = ((rate.toLong() * rateScale) / 100).toInt()
        engine.rate.setValue(rate)
        engine.pitch.setValue(settings.pitch, request.pitch)
        engine.pitchRange.setValue(settings.pitchRange)
        engine.volume.setValue(settings.volume)
        engine.punctuation.setValue(settings.punctuationLevel)
        engine.setPunctuationCharacters(settings.punctuationCharacters)
        engine.synthesize(text, text.startsWith("<speak"))
    }

    protected fun rebuildAvailableVoices() {
        synchronized(availableVoices) {
            availableVoices.clear()
            var voices: List<Voice> = allVoices
            val prefs = preferences
            if (prefs != null) {
                voices = LanguageSettings.filterVoices(allVoices, prefs)
            }
            for (voice in voices) {
                availableVoices[voice.name] = voice
            }
            if (DEBUG) {
                val selected = prefs?.let { LanguageSettings.getSelectedLanguages(it) }
                Log.i(TAG, "Rebuilt voices: selected=" + (selected?.size ?: "ALL") +
                        ", exposed=" + availableVoices.size)
            }
            if (matchingVoice != null && !availableVoices.containsKey(matchingVoice?.name)) {
                matchingVoice = null
            }
        }
    }

    /**
     * Pipes synthesizer output from native eSpeak to the synthesis callback.
     */
    private val mSynthCallback = object : SpeechSynthesis.SynthReadyCallback {
        override fun onSynthDataReady(audioData: ByteArray) {
            val cb = callback ?: run {
                onSynthDataComplete()
                return
            }
            if (audioData.isEmpty()) {
                onSynthDataComplete()
                return
            }

            val maxBytesToCopy = cb.maxBufferSize

            var offset = 0
            while (offset < audioData.size) {
                val bytesToWrite = minOf(maxBytesToCopy, audioData.size - offset)
                cb.audioAvailable(audioData, offset, bytesToWrite)
                offset += bytesToWrite
            }
        }

        override fun onSynthDataComplete() {
            callback?.done()
        }
    }

    private data class VoiceMatch(val voice: Voice?, val result: Int)

    companion object {
        private const val TAG = "TtsService"
        private val DEBUG = BuildConfig.DEBUG
        private var storageContext: Context? = null
    }
}
