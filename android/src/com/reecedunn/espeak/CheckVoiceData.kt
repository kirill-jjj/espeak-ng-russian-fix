/*
 * Copyright (C) 2022 Beka Gozalishvili
 * Copyright (C) 2012-2013 Reece H. Dunn
 * Copyright (C) 2009 The Android Open Source Project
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
 * This Activity is used by Android to get the list of languages to display
 * to the user when selecting the text-to-speech language. This is by locale,
 * not voice name.
 */

package com.reecedunn.espeak

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.preference.PreferenceManager
import android.speech.tts.TextToSpeech.Engine
import android.util.Log
import com.reecedunn.espeak.SpeechSynthesis.SynthReadyCallback
import java.io.File
import java.util.Locale

class CheckVoiceData : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val storageContext = EspeakApp.getStorageContext() ?: return
        val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(storageContext)
        val availableLanguages = mutableListOf<String>()
        val unavailableLanguages = mutableListOf<String>()

        val haveBaseResources = VoiceDataInstaller.hasBaseResources(storageContext)
        if (!haveBaseResources || VoiceDataInstaller.canUpgradeResources(storageContext)) {
            if (!haveBaseResources) {
                unavailableLanguages.add(Locale.ENGLISH.toString())
            }
            returnResults(Engine.CHECK_VOICE_DATA_FAIL, availableLanguages, unavailableLanguages)
            return
        }

        val engine = SpeechSynthesis(storageContext, mSynthReadyCallback)
        val voices = LanguageSettings.filterVoices(engine.getAvailableVoices(), prefs)
        if (BuildConfig.DEBUG) {
            val selected = LanguageSettings.getSelectedLanguages(prefs)
            Log.i(TAG, "CheckVoiceData: selected=${selected?.size ?: "ALL"}, exposing=${voices.size}")
        }

        for (voice in voices) {
            availableLanguages.add(voice.toString())
        }

        returnResults(Engine.CHECK_VOICE_DATA_PASS, availableLanguages, unavailableLanguages)
    }

    private fun returnResults(
        result: Int,
        availableLanguages: List<String>,
        unavailableLanguages: List<String>,
    ) {
        val returnData = Intent()
        returnData.putStringArrayListExtra(Engine.EXTRA_AVAILABLE_VOICES, ArrayList(availableLanguages))
        returnData.putStringArrayListExtra(Engine.EXTRA_UNAVAILABLE_VOICES, ArrayList(unavailableLanguages))
        setResult(result, returnData)
        finish()
    }

    private val mSynthReadyCallback = object : SynthReadyCallback {
        override fun onSynthDataReady(audioData: ByteArray) {
            // Do nothing.
        }

        override fun onSynthDataComplete() {
            // Do nothing.
        }
    }

    companion object {
        private const val TAG = "eSpeakTTS"

        fun getDataPath(context: Context): File =
            File(context.getDir("voices", Context.MODE_PRIVATE), "espeak-ng-data")
    }
}
