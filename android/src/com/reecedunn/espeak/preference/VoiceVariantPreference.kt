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

import android.app.Activity
import android.content.Context
import android.content.DialogInterface
import android.content.SharedPreferences
import android.os.Build
import android.preference.DialogPreference
import android.preference.PreferenceManager
import android.util.AttributeSet
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import com.reecedunn.espeak.R
import com.reecedunn.espeak.ResourceIdListAdapter
import com.reecedunn.espeak.VoiceSettings
import com.reecedunn.espeak.VoiceVariant

class VoiceVariantPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0,
) : DialogPreference(context, attrs, defStyle) {

    private var category: Spinner? = null
    private var variant: Spinner? = null

    private var categoryIndex = 0
    private var variantIndex = 0

    init {
        dialogLayoutResource = R.layout.voice_variant_preference
        layoutResource = R.layout.information_view
        setPositiveButtonText(android.R.string.ok)
        setNegativeButtonText(android.R.string.cancel)
    }

    private class VariantData(val name: Int, val arg: Any?, val variant: VoiceVariant) {
        constructor(name: Int, variant: String) : this(
            name, null, VoiceVariant.parse(variant) ?: VoiceVariant.male()
        )
        constructor(name: Int, arg: Any, variant: String) : this(
            name, arg, VoiceVariant.parse(variant) ?: VoiceVariant.male()
        )

        fun getDisplayName(context: Context): String {
            val text = context.getText(name).toString()
            return if (arg == null) text else String.format(text, arg)
        }
    }

    private inner class VariantDataListAdapter(
        context: Activity,
        resources: Array<VariantData>,
    ) : ArrayAdapter<VariantData>(context, android.R.layout.simple_list_item_1, resources) {
        private val activity: Activity = context

        override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
            val view = convertView ?: activity.layoutInflater.inflate(
                android.R.layout.simple_list_item_1, parent, false
            )
            val text = view.findViewById<TextView>(android.R.id.text1)
            text.text = getItem(position)?.getDisplayName(getContext())
            return view
        }

        override fun getDropDownView(position: Int, convertView: View?, parent: android.view.ViewGroup): View =
            getView(position, convertView, parent)
    }

    private val categories = arrayOf(
        R.string.variant_male,
        R.string.variant_female,
        R.string.variant_klatt,
        R.string.variant_nvda,
        R.string.variant_young,
        R.string.variant_old,
        R.string.variant_croak,
        R.string.variant_whisper,
    )

    @Suppress("SpellCheckingInspection")
    private val variants: Array<Array<VariantData>> = arrayOf(
        // Male
        arrayOf(
            VariantData(R.string.variant_default, "male"),
            VariantData(R.string.variant_n, 1, "m1"),
            VariantData(R.string.variant_n, 2, "m2"),
            VariantData(R.string.variant_n, 3, "m3"),
            VariantData(R.string.variant_n, 4, "m4"),
            VariantData(R.string.variant_n, 5, "m5"),
            VariantData(R.string.variant_n, 6, "m6"),
            VariantData(R.string.variant_n, 7, "m7"),
            VariantData(R.string.variant_n, 8, "m8"),
        ),
        // Female
        arrayOf(
            VariantData(R.string.variant_default, "female"),
            VariantData(R.string.variant_n, 1, "f1"),
            VariantData(R.string.variant_n, 2, "f2"),
            VariantData(R.string.variant_n, 3, "f3"),
            VariantData(R.string.variant_n, 4, "f4"),
            VariantData(R.string.variant_n, 5, "f5"),
        ),
        // Klatt
        arrayOf(
            VariantData(R.string.variant_n, 1, "klatt"),
            VariantData(R.string.variant_n, 2, "klatt2"),
            VariantData(R.string.variant_n, 3, "klatt3"),
            VariantData(R.string.variant_n, 4, "klatt4"),
            VariantData(R.string.variant_n, 5, "klatt5"),
            VariantData(R.string.variant_n, 6, "klatt6"),
        ),
        // NVDA
        arrayOf(
            VariantData(R.string.variant_adam, "adam"),
            VariantData(R.string.variant_alex, "Alex"),
            VariantData(R.string.variant_alicia, "Alicia"),
            VariantData(R.string.variant_andy, "Andy"),
            VariantData(R.string.variant_andrea, "Andrea"),
            VariantData(R.string.variant_anika, "anika"),
            VariantData(R.string.variant_anika_robot, "anikaRobot"),
            VariantData(R.string.variant_annie, "Annie"),
            VariantData(R.string.variant_anouncer, "anouncer"),
            VariantData(R.string.variant_antonio, "antonio"),
            VariantData(R.string.variant_anxious_andy, "AnxiousAndy"),
            VariantData(R.string.variant_aunty, "aunty"),
            VariantData(R.string.variant_belinda, "belinda"),
            VariantData(R.string.variant_benjamin, "benjamin"),
            VariantData(R.string.variant_boris, "boris"),
            VariantData(R.string.variant_caleb, "caleb"),
            VariantData(R.string.variant_david, "david"),
            VariantData(R.string.variant_demonic, "Demonic"),
            VariantData(R.string.variant_denis, "Denis"),
            VariantData(R.string.variant_diogo, "Diogo"),
            VariantData(R.string.variant_ed, "ed"),
            VariantData(R.string.variant_edward, "edward"),
            VariantData(R.string.variant_edward2, "edward2"),
            VariantData(R.string.variant_gene, "Gene"),
            VariantData(R.string.variant_gene2, "Gene2"),
            VariantData(R.string.variant_grandma, "grandma"),
            VariantData(R.string.variant_grandpa, "grandpa"),
            VariantData(R.string.variant_gustave, "gustave"),
            VariantData(R.string.variant_henrique, "Henrique"),
            VariantData(R.string.variant_hugo, "Hugo"),
            VariantData(R.string.variant_iven, "iven"),
            VariantData(R.string.variant_iven2, "iven2"),
            VariantData(R.string.variant_iven3, "iven3"),
            VariantData(R.string.variant_iven4, "iven4"),
            VariantData(R.string.variant_jacky, "Jacky"),
            VariantData(R.string.variant_john, "john"),
            VariantData(R.string.variant_kaukovalta, "kaukovalta"),
            VariantData(R.string.variant_lee, "Lee"),
            VariantData(R.string.variant_linda, "linda"),
            VariantData(R.string.variant_marcelo, "Marcelo"),
            VariantData(R.string.variant_marco, "Marco"),
            VariantData(R.string.variant_mario, "Mario"),
            VariantData(R.string.variant_max, "max"),
            VariantData(R.string.variant_miguel, "miguel"),
            VariantData(R.string.variant_michael, "Michael"),
            VariantData(R.string.variant_michel, "michel"),
            VariantData(R.string.variant_mike, "Mike"),
            VariantData(R.string.variant_mr_serious, "Mr serious"),
            VariantData(R.string.variant_nguyen, "Nguyen"),
            VariantData(R.string.variant_norbert, "norbert"),
            VariantData(R.string.variant_pablo, "pablo"),
            VariantData(R.string.variant_paul, "paul"),
            VariantData(R.string.variant_pedro, "pedro"),
            VariantData(R.string.variant_quincy, "quincy"),
            VariantData(R.string.variant_ricishay_max, "RicishayMax"),
            VariantData(R.string.variant_ricishay_max2, "RicishayMax2"),
            VariantData(R.string.variant_ricishay_max3, "RicishayMax3"),
            VariantData(R.string.variant_rob, "rob"),
            VariantData(R.string.variant_robert, "robert"),
            VariantData(R.string.variant_robosoft, "robosoft"),
            VariantData(R.string.variant_robosoft2, "robosoft2"),
            VariantData(R.string.variant_robosoft3, "robosoft3"),
            VariantData(R.string.variant_robosoft4, "robosoft4"),
            VariantData(R.string.variant_robosoft5, "robosoft5"),
            VariantData(R.string.variant_robosoft6, "robosoft6"),
            VariantData(R.string.variant_robosoft7, "robosoft7"),
            VariantData(R.string.variant_robosoft8, "robosoft8"),
            VariantData(R.string.variant_sandro, "sandro"),
            VariantData(R.string.variant_shelby, "shelby"),
            VariantData(R.string.variant_steph, "steph"),
            VariantData(R.string.variant_steph2, "steph2"),
            VariantData(R.string.variant_steph3, "steph3"),
            VariantData(R.string.variant_storm, "Storm"),
            VariantData(R.string.variant_travis, "travis"),
            VariantData(R.string.variant_tweaky, "Tweaky"),
            VariantData(R.string.variant_unirobot, "UniRobot"),
            VariantData(R.string.variant_victor, "victor"),
            VariantData(R.string.variant_zac, "zac"),
        ),
        // Young
        arrayOf(
            VariantData(R.string.variant_male, "male-young"),
            VariantData(R.string.variant_female, "female-young"),
        ),
        // Old
        arrayOf(
            VariantData(R.string.variant_male, "male-old"),
            VariantData(R.string.variant_female, "female-old"),
        ),
        // Croak
        arrayOf(
            VariantData(R.string.variant_male, "croak"),
        ),
        // Whisper
        arrayOf(
            VariantData(R.string.variant_male, "whisper"),
            VariantData(R.string.variant_female, "whisperf"),
        ),
    )

    fun setVoiceVariant(variant: VoiceVariant) {
        for (i in variants.indices) {
            val items = variants[i]
            for (j in items.indices) {
                if (items[j].variant == variant) {
                    categoryIndex = i
                    variantIndex = j
                    onDataChanged()
                    return
                }
            }
        }
        onDataChanged()
    }

    override fun onCreateDialogView(): View {
        val root = super.onCreateDialogView()
        category = root.findViewById(R.id.category)
        variant = root.findViewById(R.id.variant)
        return root
    }

    override fun onBindDialogView(view: View) {
        super.onBindDialogView(view)

        // Cache the indices so they don't get overwritten by the OnItemSelectedListener handlers.
        val category = categoryIndex
        val variant = variantIndex

        this.category?.adapter = ResourceIdListAdapter(getContext() as Activity, categories)
        this.category?.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var initializing = true

            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                this@VoiceVariantPreference.variant?.adapter =
                    VariantDataListAdapter(getContext() as Activity, variants[position])
                if (initializing) {
                    this@VoiceVariantPreference.variant?.setSelection(variant)
                    initializing = false
                }
                categoryIndex = position
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
            }
        }
        this.variant?.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                variantIndex = position
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
            }
        }

        this.category?.setSelection(category)
    }

    override fun onClick(dialog: DialogInterface, which: Int) {
        if (which == DialogInterface.BUTTON_POSITIVE) {
            onDataChanged()
            if (shouldCommit()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    preferenceManager.setStorageDeviceProtected()
                }
                val editor: SharedPreferences.Editor? = editor
                if (editor != null) {
                    val variant = variants[categoryIndex][variantIndex].variant
                    editor.putString(VoiceSettings.PREF_VARIANT, variant.toString())
                    editor.commit()
                }
            }
        }
        super.onClick(dialog, which)
    }

    private fun onDataChanged() {
        val context = getContext()
        val category = context.getText(categories[categoryIndex])
        val variant = variants[categoryIndex][variantIndex].getDisplayName(context)
        callChangeListener(String.format("%s (%s)", category, variant))
    }
}
