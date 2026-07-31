/*
 * Copyright (C) 2013 Reece H. Dunn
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
import org.json.JSONObject

class VoiceSettings(
    private val preferences: SharedPreferences,
    private val engine: SpeechSynthesis,
) {
    val voiceVariant: VoiceVariant
        get() {
            val variant = preferences.getString(PREF_VARIANT, null)
            if (variant == null) {
                val gender = getPreferenceValue(PREF_DEFAULT_GENDER, SpeechSynthesis.GENDER_MALE)
                return if (gender == SpeechSynthesis.GENDER_FEMALE) {
                    VoiceVariant.female()
                } else {
                    VoiceVariant.male()
                }
            }
            return VoiceVariant.parse(variant) ?: VoiceVariant.male()
        }

    val rate: Int
        get() {
            val min = engine.rate.minValue
            val max = engine.rate.maxValue

            var rate = getPreferenceValue(PREF_RATE, Int.MIN_VALUE)
            if (rate == Int.MIN_VALUE) {
                rate = (getPreferenceValue(PREF_DEFAULT_RATE, 100) / 100f * engine.rate.defaultValue).toInt()
            }

            if (isRateBoostEnabled) {
                // Allow values beyond the normal espeakRATE_MAXIMUM so the native
                // engine can engage its Sonic fast path for very high rates.
                rate *= RATE_BOOST_MULTIPLIER
                val boostedMax = max * RATE_BOOST_MULTIPLIER // keep within a sensible upper bound
                if (rate > boostedMax) rate = boostedMax
            } else if (rate > max) {
                rate = max
            }

            if (rate < min) rate = min
            return rate
        }

    val pitch: Int
        get() {
            val min = engine.pitch.minValue
            val max = engine.pitch.maxValue

            var pitch = getPreferenceValue(PREF_PITCH, Int.MIN_VALUE)
            if (pitch == Int.MIN_VALUE) {
                pitch = getPreferenceValue(PREF_DEFAULT_PITCH, 100) / 2
            }

            if (pitch > max) pitch = max
            if (pitch < min) pitch = min
            return pitch
        }

    val pitchRange: Int
        get() {
            val min = engine.pitchRange.minValue
            val max = engine.pitchRange.maxValue

            var range = getPreferenceValue(PREF_PITCH_RANGE, engine.pitchRange.defaultValue)
            if (range > max) range = max
            if (range < min) range = min
            return range
        }

    val volume: Int
        get() {
            val min = engine.volume.minValue
            val max = engine.volume.maxValue

            var range = getPreferenceValue(PREF_VOLUME, engine.volume.defaultValue)
            if (range > max) range = max
            if (range < min) range = min
            return range
        }

    val punctuationLevel: Int
        get() {
            val min = engine.punctuation.minValue
            val max = engine.punctuation.maxValue

            var level = getPreferenceValue(PREF_PUNCTUATION_LEVEL, engine.punctuation.defaultValue)
            if (level > max) level = max
            if (level < min) level = min
            return level
        }

    val punctuationCharacters: String?
        get() = preferences.getString(PREF_PUNCTUATION_CHARACTERS, null)

    private fun getPreferenceValue(preference: String, defaultValue: Int): Int {
        val prefString = preferences.getString(preference, null) ?: return defaultValue
        return prefString.toInt()
    }

    fun toJSON(): JSONObject = JSONObject().apply {
        put(PRESET_VARIANT, voiceVariant.toString())
        put(PRESET_RATE, rate)
        put(PRESET_PITCH, pitch)
        put(PRESET_PITCH_RANGE, pitchRange)
        put(PRESET_VOLUME, volume)
        put(PRESET_PUNCTUATION_CHARACTERS, punctuationCharacters)
        when (punctuationLevel) {
            SpeechSynthesis.PUNCT_NONE -> put(PRESET_PUNCTUATION_LEVEL, PUNCTUATION_NONE)
            SpeechSynthesis.PUNCT_SOME -> put(PRESET_PUNCTUATION_LEVEL, PUNCTUATION_SOME)
            SpeechSynthesis.PUNCT_ALL -> put(PRESET_PUNCTUATION_LEVEL, PUNCTUATION_ALL)
        }
    }

    val isRateBoostEnabled: Boolean
        get() = preferences.getBoolean(PREF_RATE_BOOST, false)

    companion object {
        const val PREF_DEFAULT_GENDER = "default_gender"
        const val PREF_VARIANT = "espeak_variant"
        const val PREF_DEFAULT_RATE = "default_rate"
        const val PREF_RATE = "espeak_rate"
        const val PREF_DEFAULT_PITCH = "default_pitch"
        const val PREF_PITCH = "espeak_pitch"
        const val PREF_PITCH_RANGE = "espeak_pitch_range"
        const val PREF_VOLUME = "espeak_volume"
        const val PREF_PUNCTUATION_LEVEL = "espeak_punctuation_level"
        const val PREF_PUNCTUATION_CHARACTERS = "espeak_punctuation_characters"
        const val PREF_RATE_BOOST = "espeak_rate_boost"
        const val RATE_BOOST_MULTIPLIER = 3

        const val PRESET_VARIANT = "variant"
        const val PRESET_RATE = "rate"
        const val PRESET_PITCH = "pitch"
        const val PRESET_PITCH_RANGE = "pitch-range"
        const val PRESET_VOLUME = "volume"
        const val PRESET_PUNCTUATION_LEVEL = "punctuation-level"
        const val PRESET_PUNCTUATION_CHARACTERS = "punctuation-characters"

        const val PUNCTUATION_NONE = "none"
        const val PUNCTUATION_SOME = "some"
        const val PUNCTUATION_ALL = "all"
    }
}
