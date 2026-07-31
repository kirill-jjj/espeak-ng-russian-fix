/*
 * Copyright (C) 2022 Beka Gozalishvili
 * Copyright (C) 2013 Reece H. Dunn
 * Copyright (C) 2011 The Android Open Source Project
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

package com.reecedunn.espeak

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.preference.ListPreference
import android.preference.MultiSelectListPreference
import android.preference.Preference
import android.preference.Preference.OnPreferenceChangeListener
import android.preference.PreferenceActivity
import android.preference.PreferenceFragment
import android.preference.PreferenceGroup
import android.preference.PreferenceManager
import android.util.Log
import com.reecedunn.espeak.preference.ImportVoicePreference
import com.reecedunn.espeak.preference.SeekBarPreference
import com.reecedunn.espeak.preference.SpeakPunctuationPreference
import com.reecedunn.espeak.preference.SupportedLanguagesPreference
import com.reecedunn.espeak.preference.VoiceVariantPreference
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.util.Stack

@Suppress("DEPRECATION")
class TtsSettingsActivity : PreferenceActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            preferenceManager.setStorageDeviceProtected()
        }
        // Migrate old eyes-free settings to the new settings:

        storageContext = EspeakApp.getStorageContext() ?: applicationContext
        val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(storageContext)
        val editor = prefs.edit()

        var pitch = prefs.getString(VoiceSettings.PREF_PITCH, null)
        if (pitch == null) {
            // Try the old eyes-free setting:
            val oldPitch = prefs.getString(VoiceSettings.PREF_DEFAULT_PITCH, "100") ?: "100"
            val pitchValue = oldPitch.toInt() / 2
            editor.putString(VoiceSettings.PREF_PITCH, pitchValue.toString())
        }

        var rate = prefs.getString(VoiceSettings.PREF_RATE, null)
        if (rate == null) {
            // Try the old eyes-free setting:
            val engine = SpeechSynthesis(storageContext, null)
            val defaultValue = engine.rate.defaultValue
            val maxValue = engine.rate.maxValue

            val oldRate = prefs.getString(VoiceSettings.PREF_DEFAULT_RATE, "100") ?: "100"
            var rateValue = (oldRate.toInt() / 100) * defaultValue
            if (rateValue < defaultValue) rateValue = defaultValue
            if (rateValue > maxValue) rateValue = maxValue
            editor.putString(VoiceSettings.PREF_RATE, rateValue.toString())
        }

        val variant = prefs.getString(VoiceSettings.PREF_VARIANT, null)
        if (variant == null) {
            val gender = prefs.getString(VoiceSettings.PREF_DEFAULT_GENDER, "0")
            if (gender == "2") {
                editor.putString(VoiceSettings.PREF_VARIANT, VoiceVariant.FEMALE)
            } else {
                editor.putString(VoiceSettings.PREF_VARIANT, VoiceVariant.MALE)
            }
        }

        editor.commit()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.HONEYCOMB) {
            fragmentManager.beginTransaction().replace(
                android.R.id.content,
                PrefsEspeakFragment(),
            ).commit()
        } else {
            addPreferencesFromResource(R.xml.preferences)
            createPreferences(this, preferenceScreen)
        }
    }

    inner class PrefsEspeakFragment : PreferenceFragment() {
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)

            addPreferencesFromResource(R.xml.preferences)
            val act = activity ?: return
            createPreferences(act, preferenceScreen)
        }
    }

    private fun createImportVoicePreference(context: Context): Preference {
        val title = context.getString(R.string.import_voice_title)

        val pref = ImportVoicePreference(context)
        pref.title = title
        pref.dialogTitle = title
        pref.onPreferenceChangeListener = mOnPreferenceChanged
        pref.setDescription(R.string.import_voice_description)
        return pref
    }

    private fun createVoiceVariantPreference(
        context: Context,
        settings: VoiceSettings,
        titleRes: Int,
    ): Preference {
        val title = context.getString(titleRes)

        val pref = VoiceVariantPreference(context)
        pref.title = title
        pref.dialogTitle = title
        pref.onPreferenceChangeListener = mOnPreferenceChanged
        pref.isPersistent = true
        pref.setVoiceVariant(settings.voiceVariant)
        return pref
    }

    private fun createSpeakPunctuationPreference(
        context: Context,
        settings: VoiceSettings,
        titleRes: Int,
    ): Preference {
        val title = context.getString(titleRes)

        val pref = SpeakPunctuationPreference(context)
        pref.title = title
        pref.dialogTitle = title
        pref.onPreferenceChangeListener = mOnPreferenceChanged
        pref.isPersistent = true
        pref.setVoiceSettings(settings)
        return pref
    }

    private fun createSeekBarPreference(
        context: Context,
        parameter: SpeechSynthesis.Parameter,
        key: String,
        titleRes: Int,
    ): Preference {
        val title = context.getString(titleRes)
        val defaultValue = parameter.defaultValue

        val pref = SeekBarPreference(context)
        pref.title = title
        pref.dialogTitle = title
        pref.key = key
        pref.onPreferenceChangeListener = mOnPreferenceChanged
        pref.isPersistent = true

        if (VoiceSettings.PREF_RATE == key) {
            pref.enableRateBoost(VoiceSettings.PREF_RATE_BOOST)
        }

        when (parameter.unitType) {
            SpeechSynthesis.UnitType.PERCENTAGE ->
                pref.setFormatter(context.getString(R.string.formatter_percentage))
            SpeechSynthesis.UnitType.WORDS_PER_MINUTE ->
                pref.setFormatter(context.getString(R.string.formatter_wpm))
            else ->
                throw IllegalStateException("Unsupported unit type for the parameter.")
        }

        pref.setMin(parameter.minValue)
        pref.setMax(parameter.maxValue)
        pref.setDefaultValue(defaultValue)

        val prefs = PreferenceManager.getDefaultSharedPreferences(storageContext)
        val prefString = prefs.getString(key, null)
        pref.seekBarProgress = if (prefString == null) {
            defaultValue
        } else {
            prefString.toInt()
        }

        return pref
    }

    private fun createSupportedLanguagesPreference(
        context: Context,
        voices: List<Voice>,
    ): Preference {
        val sortedVoices = voices.sortedWith(
            compareBy { getDisplayName(it).lowercase() }
        )

        val pref = SupportedLanguagesPreference(context)
        pref.setTitle(R.string.espeak_supported_languages)
        pref.setDialogTitle(R.string.espeak_supported_languages)

        val entries = Array(sortedVoices.size) { i -> getVoiceLabel(sortedVoices[i]) }
        val entryValues = Array(sortedVoices.size) { i -> sortedVoices[i].toString() }
        pref.entries = entries
        pref.entryValues = entryValues

        val prefs = PreferenceManager.getDefaultSharedPreferences(storageContext)
        var selected = LanguageSettings.getSelectedLanguages(prefs)
        if (selected == null) {
            selected = sortedVoices.mapTo(mutableSetOf()) { it.toString() }
        }
        pref.values = selected
        pref.setSummary(getSupportedLanguagesSummary(context, selected, entries.size))
        pref.onPreferenceChangeListener = mOnPreferenceChanged
        return pref
    }

    private fun getSupportedLanguagesSummary(
        context: Context,
        selected: Set<String>,
        total: Int,
    ): String {
        val enabled = if (selected.isEmpty()) total else selected.size
        return if (enabled >= total) {
            context.getString(R.string.espeak_supported_languages_all)
        } else {
            context.getString(R.string.espeak_supported_languages_summary, enabled, total)
        }
    }

    private fun getDisplayName(voice: Voice): String {
        val displayName = voice.locale.displayName
        return if (displayName.isNullOrEmpty()) voice.toString() else displayName
    }

    private fun getVoiceLabel(voice: Voice): String {
        val name = voice.name // eSpeak voice id (from engine data)
        val info = lookupLangInfo(voice)
        return if (info != null) {
            "${info.language} - ${info.displayName}"
        } else {
            "$name - $name"
        }
    }

    private class LangInfo(val language: String, val displayName: String)

    private fun lookupLangInfo(voice: Voice): LangInfo? {
        ensureLangInfoLoaded()
        val key1 = voice.name
        var key2: String? = null
        if (voice.identifier != null) {
            val slash = voice.identifier.lastIndexOf('/')
            key2 = if (slash >= 0 && slash < voice.identifier.length - 1) {
                voice.identifier.substring(slash + 1)
            } else {
                voice.identifier
            }
        }
        var info = sLangInfo[key1]
        if (info == null && key2 != null) {
            info = sLangInfo[key2]
        }
        return info
    }

    private fun ensureLangInfoLoaded() {
        if (sLangInfo.isNotEmpty()) return
        val root = File(CheckVoiceData.getDataPath(storageContext), "lang")
        if (!root.exists()) return
        val stack = Stack<File>()
        stack.push(root)
        while (stack.isNotEmpty()) {
            val dir = stack.pop()
            val list = dir.listFiles() ?: continue
            for (f in list) {
                if (f.isDirectory) {
                    stack.push(f)
                } else {
                    val info = parseLangFile(f)
                    if (info != null) {
                        sLangInfo[f.name] = info
                    }
                }
            }
        }
    }

    private fun parseLangFile(file: File): LangInfo? {
        return try {
            BufferedReader(InputStreamReader(FileInputStream(file), "UTF-8")).use { reader ->
                var language: String? = null
                var name: String? = null
                for (line in reader.lineSequence()) {
                    val trimmed = line.trim()
                    if (trimmed.startsWith("language")) {
                        language = trimmed.substring("language".length).trim()
                    } else if (trimmed.startsWith("name")) {
                        name = trimmed.substring("name".length).trim()
                    }
                    if (language != null && name != null) break
                }
                if (language == null && name == null) return null
                if (language == null) language = file.name
                if (name == null) name = file.name
                LangInfo(language, name)
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "Failed parsing lang file ${file.name}: ${e.message}")
            }
            null
        }
    }

    /**
     * Since the "%s" summary is currently broken, this sets the preference
     * change listener for all [ListPreference] views to fill in the
     * summary with the current entry value.
     */
    private fun createPreferences(context: Context, group: PreferenceGroup) {
        val engine = SpeechSynthesis(storageContext, null)
        val settings = VoiceSettings(
            PreferenceManager.getDefaultSharedPreferences(storageContext),
            engine,
        )
        val voices = engine.getAvailableVoices()

        val isWatch = context.packageManager.hasSystemFeature(PackageManager.FEATURE_WATCH)

        // The supported-languages multi-select and the file-picker-driven
        // voice import don't fit on a watch screen and have no meaningful
        // input affordance there, so omit them on Wear.
        if (!isWatch) {
            group.addPreference(createSupportedLanguagesPreference(context, voices))
            group.addPreference(createImportVoicePreference(context))
        }
        group.addPreference(createVoiceVariantPreference(context, settings, R.string.espeak_variant))
        group.addPreference(createSpeakPunctuationPreference(context, settings, R.string.espeak_speak_punctuation))
        group.addPreference(createSeekBarPreference(context, engine.rate, VoiceSettings.PREF_RATE, R.string.setting_default_rate))
        group.addPreference(createSeekBarPreference(context, engine.pitch, VoiceSettings.PREF_PITCH, R.string.setting_default_pitch))
        group.addPreference(createSeekBarPreference(context, engine.pitchRange, VoiceSettings.PREF_PITCH_RANGE, R.string.espeak_pitch_range))
        group.addPreference(createSeekBarPreference(context, engine.volume, VoiceSettings.PREF_VOLUME, R.string.espeak_volume))
    }

    private val mOnPreferenceChanged = OnPreferenceChangeListener { preference, newValue ->
        when (newValue) {
            is String -> {
                val summary = when {
                    preference is ListPreference -> {
                        val listPreference = preference
                        val index = listPreference.findIndexOfValue(newValue)
                        val entries = listPreference.entries
                        if (index >= 0 && index < entries.size) {
                            entries[index].toString()
                        } else {
                            ""
                        }
                    }
                    preference is SeekBarPreference -> {
                        String.format(preference.getFormatter(), newValue)
                    }
                    else -> newValue
                }
                preference.summary = summary
            }
            is Set<*> -> {
                if (preference is MultiSelectListPreference) {
                    @Suppress("UNCHECKED_CAST")
                    val values = HashSet(newValue as Set<String>)
                    val total = preference.entries.size
                    preference.summary = getSupportedLanguagesSummary(
                        preference.context,
                        values,
                        total,
                    )
                }
            }
        }
        true
    }

    companion object {
        private var storageContext: Context = contextPlaceholder()
        private const val TAG = "TtsSettingsActivity"
        private val sLangInfo = HashMap<String, LangInfo>()

        private fun contextPlaceholder(): Context = throw IllegalStateException(
            "TtsSettingsActivity.storageContext must be initialized in onCreate",
        )
    }
}
