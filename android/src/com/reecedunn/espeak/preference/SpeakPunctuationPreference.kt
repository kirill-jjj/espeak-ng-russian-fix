/*
 * Copyright (C) 2022 Beka Gozalishvili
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

package com.reecedunn.espeak.preference

import android.content.Context
import android.content.DialogInterface
import android.content.SharedPreferences
import android.os.Build
import android.preference.DialogPreference
import android.preference.PreferenceManager
import android.text.Editable
import android.util.AttributeSet
import android.view.View
import android.widget.EditText
import android.widget.RadioButton
import com.reecedunn.espeak.R
import com.reecedunn.espeak.SpeechSynthesis
import com.reecedunn.espeak.VoiceSettings

class SpeakPunctuationPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0,
) : DialogPreference(context, attrs, defStyle) {

    private var all: RadioButton? = null
    private var custom: RadioButton? = null
    private var none: RadioButton? = null
    private var punctuationCharacters: EditText? = null

    private var settings: VoiceSettings? = null

    init {
        dialogLayoutResource = R.layout.speak_punctuation_preference
        layoutResource = R.layout.information_view
        setPositiveButtonText(android.R.string.ok)
        setNegativeButtonText(android.R.string.cancel)
    }

    fun setVoiceSettings(settings: VoiceSettings) {
        this.settings = settings
        onDataChanged(settings.punctuationLevel, settings.punctuationCharacters)
    }

    private fun onDataChanged(level: Int, characters: String?) {
        when (level) {
            SpeechSynthesis.PUNCT_ALL ->
                callChangeListener(getContext().getText(R.string.punctuation_all))
            SpeechSynthesis.PUNCT_SOME ->
                if (characters.isNullOrEmpty()) {
                    callChangeListener(getContext().getText(R.string.punctuation_none))
                } else {
                    callChangeListener(
                        String.format(
                            getContext().getText(R.string.punctuation_custom_fmt).toString(),
                            characters,
                        )
                    )
                }
            SpeechSynthesis.PUNCT_NONE ->
                callChangeListener(getContext().getText(R.string.punctuation_none))
        }
    }

    override fun onCreateDialogView(): View {
        val root = super.onCreateDialogView()
        all = root.findViewById(R.id.all)
        custom = root.findViewById(R.id.custom)
        none = root.findViewById(R.id.none)
        punctuationCharacters = root.findViewById(R.id.punctuation_characters)
        return root
    }

    override fun onBindDialogView(view: View) {
        super.onBindDialogView(view)

        val settings = settings ?: return

        when (settings.punctuationLevel) {
            SpeechSynthesis.PUNCT_ALL -> all?.toggle()
            SpeechSynthesis.PUNCT_SOME -> custom?.toggle()
            SpeechSynthesis.PUNCT_NONE -> none?.toggle()
        }

        punctuationCharacters?.setText(settings.punctuationCharacters)
    }

    override fun onClick(dialog: DialogInterface, which: Int) {
        if (which == DialogInterface.BUTTON_POSITIVE) {
            val text: Editable? = punctuationCharacters?.text
            val characters = text?.toString()

            val level = when {
                none?.isChecked == true -> SpeechSynthesis.PUNCT_NONE
                characters.isNullOrEmpty() ->
                    if (all?.isChecked == true) SpeechSynthesis.PUNCT_ALL else SpeechSynthesis.PUNCT_NONE
                else ->
                    if (all?.isChecked == true) SpeechSynthesis.PUNCT_ALL else SpeechSynthesis.PUNCT_SOME
            }

            onDataChanged(level, characters)

            if (shouldCommit()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    preferenceManager.setStorageDeviceProtected()
                }
                val editor: SharedPreferences.Editor? = editor
                if (editor != null) {
                    editor.putString(VoiceSettings.PREF_PUNCTUATION_CHARACTERS, characters)
                    editor.putString(VoiceSettings.PREF_PUNCTUATION_LEVEL, level.toString())
                    editor.commit()
                }
            }
        }
        super.onClick(dialog, which)
    }
}
