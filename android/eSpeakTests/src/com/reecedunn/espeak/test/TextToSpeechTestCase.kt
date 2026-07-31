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

import android.content.Context
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeech.OnInitListener
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.`is`
import org.junit.After
import org.junit.Before
import java.util.Locale

abstract class TextToSpeechTestCase {
    private var engine: TextToSpeech? = null
    private var initialised = false
    private var status = TextToSpeech.ERROR

    private val initCallback = OnInitListener { initStatus ->
        status = initStatus
        initialised = true
    }

    protected fun getContext(): Context {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.createDeviceProtectedStorageContext()
        } else {
            context
        }
    }

    @Before
    fun setUp() {
        try {
            // Wait until the text-to-speech engine is initialised (max: 20 seconds):
            engine = TextToSpeech(getContext(), initCallback)
            for (count in 0 until (4 * 20)) {
                if (initialised) break
                Thread.sleep(250)
            }

            assertThat(initialised, `is`(true))
            assertThat(status, `is`(TextToSpeech.SUCCESS))
            assertThat(engine?.defaultEngine, `is`("com.reecedunn.espeak"))

            // Ensure that the voice data is installed (max: 20 seconds):
            val en = Locale("en")
            var available = engine?.isLanguageAvailable(en) ?: TextToSpeech.ERROR
            for (count in 0 until (4 * 20)) {
                if (available >= TextToSpeech.LANG_AVAILABLE) break
                Thread.sleep(250)
                available = engine?.isLanguageAvailable(en) ?: TextToSpeech.ERROR
                Log.d("TextToSpeechTestCase", "setUp: available = $available")
            }

            assertThat(available, TtsMatcher.isTtsLangCode(TextToSpeech.LANG_AVAILABLE))
        } catch (e: Exception) {
            tearDown()
            throw e
        }
    }

    @After
    fun tearDown() {
        engine?.shutdown()
        engine = null
    }

    fun getEngine(): TextToSpeech? = engine

    @Suppress("DEPRECATION")
    companion object {
        fun getLanguage(engine: TextToSpeech?): Locale? = engine?.language
    }
}
