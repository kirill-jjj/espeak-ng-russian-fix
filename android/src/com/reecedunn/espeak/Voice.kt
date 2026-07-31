/*
 * Copyright (C) 2012-2013 Reece H. Dunn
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

package com.reecedunn.espeak

import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.MissingResourceException

/**
 * A voice available from the eSpeak NG engine.
 */
data class Voice(
    val name: String,
    val identifier: String,
    val gender: Int,
    val age: Int,
    val locale: Locale,
) {
    /**
     * Attempts a partial match against a query locale.
     *
     * @return A text-to-speech availability code. One of:
     *         [TextToSpeech.LANG_NOT_SUPPORTED], [TextToSpeech.LANG_AVAILABLE],
     *         [TextToSpeech.LANG_COUNTRY_AVAILABLE] or
     *         [TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE].
     */
    fun match(query: Locale): Int {
        if (locale.getISO3Language() != query.getISO3Language()) {
            return TextToSpeech.LANG_NOT_SUPPORTED
        }
        return try {
            if (locale.getISO3Country() != query.getISO3Country()) {
                TextToSpeech.LANG_AVAILABLE
            } else if (locale.variant != query.variant) {
                TextToSpeech.LANG_COUNTRY_AVAILABLE
            } else {
                TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
            }
        } catch (e: MissingResourceException) {
            TextToSpeech.LANG_AVAILABLE
        }
    }

    override fun toString(): String = buildString {
        append(locale.getISO3Language())
        if (locale.getISO3Country().isNotEmpty()) {
            append('-')
            append(locale.getISO3Country())
        }
        if (locale.variant.isNotEmpty()) {
            append('-')
            append(locale.variant)
        }
    }
}
