/*
 * Copyright (C) 2025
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

import android.content.SharedPreferences

object LanguageSettings {
    const val PREF_SUPPORTED_LANGUAGES = "espeak_supported_languages"

    /**
     * @return the selected languages, or null to treat as "all".
     */
    fun getSelectedLanguages(preferences: SharedPreferences): Set<String>? {
        if (!preferences.contains(PREF_SUPPORTED_LANGUAGES)) {
            return null // treat as "all"
        }
        val selected = preferences.getStringSet(PREF_SUPPORTED_LANGUAGES, null)
        if (selected.isNullOrEmpty()) {
            return null // missing or empty means all
        }
        return selected.toSet()
    }

    fun isVoiceEnabled(voice: Voice, preferences: SharedPreferences): Boolean {
        val selected = getSelectedLanguages(preferences)
        return selected == null || voice.toString() in selected
    }

    fun filterVoices(voices: List<Voice>, preferences: SharedPreferences): List<Voice> {
        val selected = getSelectedLanguages(preferences) ?: return voices
        return voices.filter { it.toString() in selected }
    }
}
