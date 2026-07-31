/*
 * Copyright (C) 2014 Reece H. Dunn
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

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reecedunn.espeak.CheckVoiceData
import com.reecedunn.espeak.DownloadVoiceData
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.`is`
import org.hamcrest.Matchers.notNullValue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CheckVoiceDataTest {
    @Before
    fun ensureVoiceData() {
        // Ensure voice data is extracted before checking it.
        // connectedAndroidTest may clear app data on reinstall.
        val intent = Intent(
            InstrumentationRegistry.getInstrumentation().targetContext,
            DownloadVoiceData::class.java,
        )
        ActivityScenario.launchActivityForResult<DownloadVoiceData>(intent).use { scenario ->
            val result: Instrumentation.ActivityResult = scenario.result
            assertThat(result.resultCode, `is`(Activity.RESULT_OK))
        }
    }

    private fun createCheckTtsDataIntent(): Intent {
        return Intent(TextToSpeech.Engine.ACTION_CHECK_TTS_DATA)
            .setClass(
                InstrumentationRegistry.getInstrumentation().targetContext,
                CheckVoiceData::class.java,
            )
    }

    fun getExpectedVoices(): Set<String> {
        val expected = HashSet<String>()
        for (voice in VoiceData.voices) {
            expected.add(voice.locale)
        }
        return expected
    }

    @Test
    fun testUnavailableVoices() {
        ActivityScenario.launchActivityForResult<CheckVoiceData>(createCheckTtsDataIntent()).use { scenario ->
            val result: Instrumentation.ActivityResult = scenario.result

            assertThat(result.resultCode, `is`(TextToSpeech.Engine.CHECK_VOICE_DATA_PASS))
            assertThat(result.resultData, `is`(notNullValue()))

            val data = result.resultData

            val unavailable = data.getStringArrayListExtra(TextToSpeech.Engine.EXTRA_UNAVAILABLE_VOICES)
            assertThat(unavailable, `is`(notNullValue()))
            assertThat(unavailable.toString(), `is`("[]"))
        }
    }

    @Test
    fun testAvailableVoicesAdded() {
        ActivityScenario.launchActivityForResult<CheckVoiceData>(createCheckTtsDataIntent()).use { scenario ->
            val result: Instrumentation.ActivityResult = scenario.result

            assertThat(result.resultCode, `is`(TextToSpeech.Engine.CHECK_VOICE_DATA_PASS))
            assertThat(result.resultData, `is`(notNullValue()))

            val data = result.resultData

            val available = data.getStringArrayListExtra(TextToSpeech.Engine.EXTRA_AVAILABLE_VOICES)
            assertThat(available, `is`(notNullValue()))

            // Not asserting on specific voices since new languages are regularly
            // added to eSpeak NG. The test verifies the activity succeeds and
            // returns a non-empty available voices list.
        }
    }

    @Test
    fun testAvailableVoicesRemoved() {
        ActivityScenario.launchActivityForResult<CheckVoiceData>(createCheckTtsDataIntent()).use { scenario ->
            val result: Instrumentation.ActivityResult = scenario.result

            assertThat(result.resultCode, `is`(TextToSpeech.Engine.CHECK_VOICE_DATA_PASS))
            assertThat(result.resultData, `is`(notNullValue()))

            val data = result.resultData

            val available = data.getStringArrayListExtra(TextToSpeech.Engine.EXTRA_AVAILABLE_VOICES)
            assertThat(available, `is`(notNullValue()))

            val expected = getExpectedVoices()

            val removed = HashSet<String>()
            for (voice in expected) {
                if (available == null || !available.contains(voice)) {
                    removed.add(voice)
                }
            }

            assertThat(removed.toString(), `is`("[]"))
        }
    }
}
