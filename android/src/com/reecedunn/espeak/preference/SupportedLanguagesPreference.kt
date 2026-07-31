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

package com.reecedunn.espeak.preference

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.preference.MultiSelectListPreference
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.Toast
import com.reecedunn.espeak.EspeakApp
import com.reecedunn.espeak.LanguageSettings
import com.reecedunn.espeak.R

/**
 * Multi-select preference with a custom dialog that includes explicit
 * Select All / Deselect All buttons alongside OK/Cancel.
 */
class SupportedLanguagesPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : MultiSelectListPreference(context, attrs) {

    private var dialogEntryValues: Array<CharSequence>? = null
    private var dialogView: View? = null
    private var listView: ListView? = null
    private var buttonSelectAll: Button? = null
    private var buttonDeselectAll: Button? = null
    private var entryCount = 0

    init {
        key = LanguageSettings.PREF_SUPPORTED_LANGUAGES
        isPersistent = true
    }

    override fun onPrepareDialogBuilder(builder: AlertDialog.Builder) {
        builder.setPositiveButton(android.R.string.ok, null)
        builder.setNegativeButton(android.R.string.cancel, null)

        if (entries == null || entryValues == null) {
            throw IllegalStateException("SupportedLanguagesPreference requires entries and entryValues.")
        }

        dialogEntryValues = entryValues
        entryCount = dialogEntryValues?.size ?: 0

        val values = values

        val inflater = LayoutInflater.from(getContext())
        dialogView = inflater.inflate(R.layout.supported_languages_dialog, null)

        listView = dialogView?.findViewById(R.id.supported_languages_list)
        listView?.choiceMode = ListView.CHOICE_MODE_MULTIPLE
        val adapter = ArrayAdapter<CharSequence>(
            getContext(),
            android.R.layout.simple_list_item_multiple_choice,
            entries,
        )
        listView?.adapter = adapter

        for (i in 0 until (dialogEntryValues?.size ?: 0)) {
            listView?.setItemChecked(i, values.contains(dialogEntryValues?.get(i).toString()))
        }

        buttonSelectAll = dialogView?.findViewById(R.id.button_select_all)
        buttonDeselectAll = dialogView?.findViewById(R.id.button_deselect_all)

        buttonSelectAll?.setOnClickListener { setAll(true) }
        buttonDeselectAll?.setOnClickListener { setAll(false) }

        builder.setView(dialogView)
        builder.setTitle(dialogTitle)
        builder.setIcon(dialogIcon)
        builder.setCancelable(true)
    }

    private fun setAll(checked: Boolean) {
        val listView = listView ?: return
        for (i in 0 until (dialogEntryValues?.size ?: 0)) {
            listView.setItemChecked(i, checked)
        }
    }

    private fun collectSelections(): Set<String> {
        val listView = listView ?: return emptySet()
        val dialogEntryValues = dialogEntryValues ?: return emptySet()
        val selections = mutableSetOf<String>()
        for (i in dialogEntryValues.indices) {
            if (listView.isItemChecked(i)) {
                selections.add(dialogEntryValues[i].toString())
            }
        }
        return selections
    }

    override fun showDialog(state: Bundle?) {
        super.showDialog(state)

        val dialog = dialog as? AlertDialog ?: return

        // Wire default dialog buttons.
        val positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        val negative = dialog.getButton(AlertDialog.BUTTON_NEGATIVE)

        positive?.setOnClickListener {
            val selections = collectSelections()
            if (selections.isEmpty()) {
                Toast.makeText(
                    getContext(),
                    R.string.espeak_supported_languages_guard,
                    Toast.LENGTH_SHORT,
                ).show()
                return@setOnClickListener
            }
            if (callChangeListener(selections)) {
                setValues(selections)
            }
            dialog.dismiss()
        }

        negative?.setOnClickListener { dialog.cancel() }
    }

    // Persist using device-protected storage to stay in sync with TtsService.
    override fun persistStringSet(values: Set<String>?): Boolean {
        if (!shouldPersist()) return false
        val total = if (entryCount > 0) {
            entryCount
        } else {
            entryValues?.size ?: 0
        }

        val editor = android.preference.PreferenceManager
            .getDefaultSharedPreferences(EspeakApp.getStorageContext())
            .edit()

        if (values == null || (total > 0 && values.size >= total)) {
            // Treat as "all": remove the preference key so TtsService exposes everything.
            editor.remove(key)
            editor.apply()
            return true
        }

        editor.putStringSet(key, values.toSet())
        editor.apply()
        return true
    }

    override fun getPersistedStringSet(defaultReturnValue: Set<String>?): Set<String>? {
        if (!shouldPersist()) return defaultReturnValue
        val stored = android.preference.PreferenceManager
            .getDefaultSharedPreferences(EspeakApp.getStorageContext())
            .getStringSet(key, defaultReturnValue)
        return stored ?: defaultReturnValue
    }
}
