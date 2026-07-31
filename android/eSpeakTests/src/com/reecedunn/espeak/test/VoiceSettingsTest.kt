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

package com.reecedunn.espeak.test

import android.content.SharedPreferences
import android.preference.PreferenceManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.reecedunn.espeak.SpeechSynthesis
import com.reecedunn.espeak.VoiceSettings
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.`is`
import org.hamcrest.Matchers.instanceOf
import org.hamcrest.Matchers.nullValue
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VoiceSettingsTest : TextToSpeechTestCase() {
    private val callback = object : SpeechSynthesis.SynthReadyCallback {
        override fun onSynthDataReady(audioData: ByteArray) {
        }

        override fun onSynthDataComplete() {
        }
    }

    private fun createSynth(): SpeechSynthesis = SpeechSynthesis(getContext(), callback)

    private fun clearPreferences() {
        val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(getContext())
        val editor = prefs.edit()
        editor.clear()
        editor.commit()
    }

    private fun setPreference(key: String, value: String) {
        val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(getContext())
        val editor = prefs.edit()
        editor.putString(key, value)
        editor.commit()
    }

    private fun assertJson(
        json: JSONObject,
        variant: String,
        rate: Int,
        pitch: Int,
        pitchRange: Int,
        volume: Int,
        punctuationLevel: String?,
        punctuationCharacters: String?,
    ) {
        assertThat(json.opt(VoiceSettings.PRESET_VARIANT), `is`(instanceOf(String::class.java)))
        assertThat(json.optString(VoiceSettings.PRESET_VARIANT), `is`(variant))
        assertThat(json.opt(VoiceSettings.PRESET_RATE), `is`(instanceOf(Int::class.java)))
        assertThat(json.optInt(VoiceSettings.PRESET_RATE), `is`(rate))
        assertThat(json.opt(VoiceSettings.PRESET_PITCH), `is`(instanceOf(Int::class.java)))
        assertThat(json.optInt(VoiceSettings.PRESET_PITCH), `is`(pitch))
        assertThat(json.opt(VoiceSettings.PRESET_PITCH_RANGE), `is`(instanceOf(Int::class.java)))
        assertThat(json.optInt(VoiceSettings.PRESET_PITCH_RANGE), `is`(pitchRange))
        assertThat(json.opt(VoiceSettings.PRESET_VOLUME), `is`(instanceOf(Int::class.java)))
        assertThat(json.optInt(VoiceSettings.PRESET_VOLUME), `is`(volume))
        assertThat(json.opt(VoiceSettings.PRESET_PUNCTUATION_LEVEL), `is`(instanceOf(String::class.java)))
        assertThat(json.optString(VoiceSettings.PRESET_PUNCTUATION_LEVEL), `is`(punctuationLevel))
        assertThat(json.opt(VoiceSettings.PRESET_PUNCTUATION_CHARACTERS), `is`(punctuationCharacters))
    }

    private fun assertSettings(
        settings: VoiceSettings,
        synth: SpeechSynthesis,
        variant: String,
        rate: Int? = null,
        pitch: Int? = null,
        pitchRange: Int? = null,
        volume: Int? = null,
        punctuationLevel: Int? = null,
        punctuationCharacters: String? = null,
    ) {
        assertThat(settings.voiceVariant.toString(), `is`(variant))
        assertThat(settings.rate, `is`(rate ?: synth.rate.defaultValue))
        assertThat(settings.pitch, `is`(pitch ?: synth.pitch.defaultValue))
        assertThat(settings.pitchRange, `is`(pitchRange ?: synth.pitchRange.defaultValue))
        assertThat(settings.volume, `is`(volume ?: synth.volume.defaultValue))
        assertThat(settings.punctuationLevel, `is`(punctuationLevel ?: SpeechSynthesis.PUNCT_NONE))
        assertThat(settings.punctuationCharacters, `is`(punctuationCharacters))
    }

    private fun assertJsonDefaults(
        settings: VoiceSettings,
        synth: SpeechSynthesis,
        variant: String,
        rate: Int? = null,
        pitch: Int? = null,
        pitchRange: Int? = null,
        volume: Int? = null,
        punctuationLevel: String = "none",
        punctuationCharacters: String? = null,
    ) {
        assertJson(
            settings.toJSON(),
            variant,
            rate ?: synth.rate.defaultValue,
            pitch ?: synth.pitch.defaultValue,
            pitchRange ?: synth.pitchRange.defaultValue,
            volume ?: synth.volume.defaultValue,
            punctuationLevel,
            punctuationCharacters,
        )
    }

    // No Settings (New Install)

    @Test
    fun testNoPreferences() {
        clearPreferences()

        val synth = createSynth()
        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "male")
        assertJsonDefaults(settings, synth, "male")
    }

    // Old Settings

    @Test
    fun testDefaultGenderMale() {
        clearPreferences()
        setPreference("default_gender", SpeechSynthesis.GENDER_MALE.toString())

        val synth = createSynth()
        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "male")
        assertJsonDefaults(settings, synth, "male")
    }

    @Test
    fun testDefaultGenderFemale() {
        clearPreferences()
        setPreference("default_gender", SpeechSynthesis.GENDER_FEMALE.toString())

        val synth = createSynth()
        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "female")
        assertJsonDefaults(settings, synth, "female")
    }

    private fun defaultRateTest(prefValue: Int, settingValue: Int, synth: SpeechSynthesis) {
        clearPreferences()
        setPreference("default_rate", prefValue.toString())

        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "male", rate = settingValue)
        assertJsonDefaults(settings, synth, "male", rate = settingValue)
    }

    @Test
    fun testDefaultRate() {
        val synth = createSynth()
        defaultRateTest(300, 450, synth) // clamped to maximum value
        defaultRateTest(200, 350, synth)
        defaultRateTest(100, 175, synth) // default value
        defaultRateTest(50, 87, synth)
        defaultRateTest(25, 80, synth) // clamped to minimum value
    }

    private fun defaultPitchTest(prefValue: Int, settingValue: Int, synth: SpeechSynthesis) {
        clearPreferences()
        setPreference("default_pitch", prefValue.toString())

        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "male", pitch = settingValue)
        assertJsonDefaults(settings, synth, "male", pitch = settingValue)
    }

    @Test
    fun testDefaultPitch() {
        val synth = createSynth()
        defaultPitchTest(250, 100, synth) // clamped to maximum value
        defaultPitchTest(200, 100, synth)
        defaultPitchTest(100, 50, synth) // default value
        defaultPitchTest(50, 25, synth)
        defaultPitchTest(0, 0, synth)
        defaultPitchTest(-5, 0, synth) // clamped to minimum value
    }

    // New Settings

    @Test
    fun testEspeakVariant() {
        clearPreferences()
        setPreference("espeak_variant", "klatt2-old")

        val synth = createSynth()
        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "klatt2-old")
        assertJsonDefaults(settings, synth, "klatt2-old")
    }

    private fun espeakRateTest(prefValue: Int, settingValue: Int, synth: SpeechSynthesis) {
        clearPreferences()
        setPreference("espeak_rate", prefValue.toString())

        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "male", rate = settingValue)
        assertJsonDefaults(settings, synth, "male", rate = settingValue)
    }

    @Test
    fun testEspeakRate() {
        val synth = createSynth()
        espeakRateTest(500, 450, synth) // clamped to maximum value
        espeakRateTest(400, 400, synth)
        espeakRateTest(200, 200, synth)
        espeakRateTest(175, 175, synth) // default value
        espeakRateTest(150, 150, synth)
        espeakRateTest(70, 80, synth) // clamped to minimum value
    }

    private fun espeakPitchTest(prefValue: Int, settingValue: Int, synth: SpeechSynthesis) {
        clearPreferences()
        setPreference("espeak_pitch", prefValue.toString())

        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "male", pitch = settingValue)
        assertJsonDefaults(settings, synth, "male", pitch = settingValue)
    }

    @Test
    fun testEspeakPitch() {
        val synth = createSynth()
        espeakPitchTest(110, 100, synth) // clamped to maximum value
        espeakPitchTest(100, 100, synth)
        espeakPitchTest(50, 50, synth) // default value
        espeakPitchTest(10, 10, synth)
        espeakPitchTest(-5, 0, synth) // clamped to minimum value
    }

    private fun espeakPitchRangeTest(prefValue: Int, settingValue: Int, synth: SpeechSynthesis) {
        clearPreferences()
        setPreference("espeak_pitch_range", prefValue.toString())

        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "male", pitchRange = settingValue)
        assertJsonDefaults(settings, synth, "male", pitchRange = settingValue)
    }

    @Test
    fun testEspeakPitchRange() {
        val synth = createSynth()
        espeakPitchRangeTest(110, 100, synth) // clamped to maximum value
        espeakPitchRangeTest(100, 100, synth)
        espeakPitchRangeTest(50, 50, synth) // default value
        espeakPitchRangeTest(10, 10, synth)
        espeakPitchRangeTest(-5, 0, synth) // clamped to minimum value
    }

    private fun espeakVolumeTest(prefValue: Int, settingValue: Int, synth: SpeechSynthesis) {
        clearPreferences()
        setPreference("espeak_volume", prefValue.toString())

        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "male", volume = settingValue)
        assertJsonDefaults(settings, synth, "male", volume = settingValue)
    }

    @Test
    fun testEspeakVolume() {
        val synth = createSynth()
        espeakVolumeTest(210, 200, synth) // clamped to maximum value
        espeakVolumeTest(150, 150, synth)
        espeakVolumeTest(100, 100, synth) // default value
        espeakVolumeTest(50, 50, synth)
        espeakVolumeTest(-5, 0, synth) // clamped to minimum value
    }

    private fun espeakPunctuationLevelTest(
        prefValue: Int,
        settingValue: Int,
        jsonValue: String,
        synth: SpeechSynthesis,
    ) {
        clearPreferences()
        setPreference("espeak_punctuation_level", prefValue.toString())

        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "male", punctuationLevel = settingValue)
        assertJsonDefaults(settings, synth, "male", punctuationLevel = jsonValue)
    }

    @Test
    fun testEspeakPunctuationLevel() {
        val synth = createSynth()
        espeakPunctuationLevelTest(3, SpeechSynthesis.PUNCT_SOME, "some", synth) // clamped to maximum value
        espeakPunctuationLevelTest(2, SpeechSynthesis.PUNCT_SOME, "some", synth)
        espeakPunctuationLevelTest(1, SpeechSynthesis.PUNCT_ALL, "all", synth)
        espeakPunctuationLevelTest(0, SpeechSynthesis.PUNCT_NONE, "none", synth)
        espeakPunctuationLevelTest(-1, SpeechSynthesis.PUNCT_NONE, "none", synth) // clamped to minimum value
    }

    @Test
    fun testEspeakPunctuationCharacters() {
        clearPreferences()
        setPreference("espeak_punctuation_characters", ".?!")

        val synth = createSynth()
        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "male", punctuationCharacters = ".?!")
        assertJsonDefaults(settings, synth, "male", punctuationCharacters = ".?!")
    }

    // Mixed (Old and New) Settings

    @Test
    fun testEspeakVariantWithDefaultGenderFemale() {
        clearPreferences()
        setPreference("default_gender", SpeechSynthesis.GENDER_FEMALE.toString())
        setPreference("espeak_variant", "klatt4")

        val synth = createSynth()
        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "klatt4")
        assertJsonDefaults(settings, synth, "klatt4")
    }

    @Test
    fun testEspeakRateWithDefaultRate() {
        clearPreferences()
        setPreference("default_rate", "50")
        setPreference("espeak_rate", "200")

        val synth = createSynth()
        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "male", rate = 200)
        assertJsonDefaults(settings, synth, "male", rate = 200)
    }

    @Test
    fun testEspeakPitchWithDefaultPitch() {
        clearPreferences()
        setPreference("default_pitch", "50")
        setPreference("espeak_pitch", "75")

        val synth = createSynth()
        val settings = VoiceSettings(PreferenceManager.getDefaultSharedPreferences(getContext()), synth)
        assertSettings(settings, synth, "male", pitch = 75)
        assertJsonDefaults(settings, synth, "male", pitch = 75)
    }
}
