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
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.SeekBar
import android.widget.TextView
import com.reecedunn.espeak.R
import com.reecedunn.espeak.VoiceSettings

class SeekBarPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0,
) : DialogPreference(context, attrs, defStyle), SeekBar.OnSeekBarChangeListener {

    private var seekBar: SeekBar? = null
    private var valueText: TextView? = null
    private var rateBoost: CheckBox? = null

    private var oldProgress = 0
    private var progress = 0
    private var defaultValue = 0
    private var min = 0
    private var max = 100
    private var formatter = "%s"
    private var rateBoostEnabled = false
    private var rateBoostKey: String? = null
    private var oldRateBoost = false
    private var dialogAccepted = false

    init {
        dialogLayoutResource = R.layout.seekbar_preference
        layoutResource = R.layout.information_view
        setPositiveButtonText(android.R.string.ok)
        setNegativeButtonText(android.R.string.cancel)
    }

    var seekBarProgress: Int
        get() = progress
        set(value) {
            progress = value
            val text = progress.toString()
            callChangeListener(text)

            // Update the last saved value to the so it can be restored later if
            // the user cancels the dialog. This needs to be done here as well
            // as the onProgressChanged handler as the SeekBar will not be
            // initialized at this point.
            oldProgress = progress
        }

    fun setDefaultValue(defaultValue: Int) {
        this.defaultValue = defaultValue
    }

    fun setMin(min: Int) {
        this.min = min
    }

    fun getMin(): Int = min

    fun setMax(max: Int) {
        this.max = max
    }

    fun getMax(): Int = max

    fun setFormatter(formatter: String) {
        this.formatter = formatter
    }

    fun getFormatter(): String = formatter

    fun enableRateBoost(key: String) {
        rateBoostEnabled = true
        rateBoostKey = key
    }

    private fun persistSettings(progress: Int) {
        this.progress = progress
        val text = this.progress.toString()
        callChangeListener(text)
        if (shouldCommit()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                preferenceManager.setStorageDeviceProtected()
            }
            val editor = editor
            editor.putString(key, text)
            editor.commit()
        }
    }

    override fun onCreateDialogView(): View {
        val root = super.onCreateDialogView()
        seekBar = root.findViewById(R.id.seekBar)
        valueText = root.findViewById(R.id.valueText)
        rateBoost = root.findViewById(R.id.rateBoost)

        val reset = root.findViewById<Button>(R.id.resetToDefault)
        reset.setOnClickListener {
            val defaultValue = defaultValue
            seekBar?.progress = defaultValue - min

            // Persist the value here to ensure that eSpeak is using the
            // new value the next time e.g. TalkBack reads part of the UI.
            persistSettings(defaultValue)
        }

        rateBoost?.setOnCheckedChangeListener { _, isChecked ->
            updateValueText()
            persistRateBoost(isChecked)
        }
        return root
    }

    override fun onBindDialogView(view: View) {
        super.onBindDialogView(view)
        dialogAccepted = false
        seekBar?.setOnSeekBarChangeListener(this)
        seekBar?.max = max - min
        seekBar?.progress = progress - min
        attachRotaryEncoder(seekBar)

        rateBoost?.let {
            if (!rateBoostEnabled) {
                it.visibility = View.GONE
            } else {
                val enabled = getDeviceProtectedPreferences().getBoolean(rateBoostKey, false)
                it.isChecked = enabled
                oldRateBoost = enabled
            }
        }

        // Update the last saved value to the so it can be restored later if
        // the user cancels the dialog.
        oldProgress = progress
        updateValueText()
    }

    override fun onClick(dialog: DialogInterface, which: Int) {
        if (which == DialogInterface.BUTTON_POSITIVE) {
            // Update the last saved value so this will be persisted when
            // the dialog is dismissed.
            dialogAccepted = true
            oldProgress = (seekBar?.progress ?: 0) + min
        }
        super.onClick(dialog, which)
    }

    override fun onDismiss(dialog: DialogInterface) {
        // There are 3 ways to dismiss a dialog:
        //   1.  Pressing the OK (positive) button.
        //   2.  Pressing the Cancel (negative) button.
        //   3.  Pressing the Back button.
        //
        // For [1], the new value needs to be persisted. For [2] and [3], the
        // old value needs to be persisted (so the last saved value is
        // restored). As there is no easy way to override the Dialog's back
        // button pressed handler, the following approach is used:
        //
        // 1.  If the user presses the OK button, the last saved value is
        //     updated to be the new value (see the onClick handler).
        //
        // 2.  In all cases, the last saved value is persisted when the dialog
        //     is closed (in this onDismiss handler).
        persistSettings(oldProgress)
        if (rateBoostEnabled) {
            var rateBoostValue = oldRateBoost
            if (dialogAccepted && rateBoost != null) {
                rateBoostValue = rateBoost?.isChecked ?: oldRateBoost
            }
            persistRateBoost(rateBoostValue)
        }
    }

    override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
        // This callback gets called frequently when the user is moving the
        // slider, so constantly persisting the seeker value will be annoying.
        //
        // If the value is being set programatically, persisting the seeker
        // value here will cause the speech rate to be set to 80 WPM (via the
        // onBindDialogView handler).
        updateValueText()
    }

    override fun onStartTrackingTouch(seekBar: SeekBar) {
    }

    override fun onStopTrackingTouch(seekBar: SeekBar) {
        // After the user has let go of the slider, the new value is
        // persisted to ensure that eSpeak is using the new value the
        // next time e.g. TalkBack reads part of the UI.
        persistSettings((this.seekBar?.progress ?: 0) + min)
    }

    /**
     * Wire the Wear OS rotating crown to the SeekBar. Rotary input is
     * delivered as ACTION_SCROLL events on SOURCE_ROTARY_ENCODER and only
     * reaches the focused view, so the SeekBar has to take focus when the
     * dialog opens. The listener is a no-op on phones (no rotary device
     * ever fires it), so this code path stays harmless on non-watch builds.
     */
    private fun attachRotaryEncoder(seekBar: SeekBar?) {
        if (seekBar == null) return
        val range = max - min
        val step = maxOf(1, range / 40)
        seekBar.setOnGenericMotionListener { v, ev ->
            if (ev.action != MotionEvent.ACTION_SCROLL ||
                !ev.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)
            ) {
                return@setOnGenericMotionListener false
            }
            val scroll = ev.getAxisValue(MotionEvent.AXIS_SCROLL)
            if (scroll == 0f) return@setOnGenericMotionListener false
            val delta = (if (scroll > 0f) -1 else 1) * step
            val updated = (seekBar.progress + delta).coerceIn(0, range)
            if (updated != seekBar.progress) {
                seekBar.progress = updated
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            }
            true
        }
        seekBar.isFocusable = true
        seekBar.isFocusableInTouchMode = true
        seekBar.requestFocus()
    }

    private fun persistRateBoost(enabled: Boolean) {
        if (!rateBoostEnabled || rateBoostKey == null) return
        getDeviceProtectedPreferences().edit().putBoolean(rateBoostKey, enabled).apply()
    }

    private fun getDeviceProtectedPreferences(): SharedPreferences {
        var context: Context = context
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context = context.createDeviceProtectedStorageContext()
        }
        return PreferenceManager.getDefaultSharedPreferences(context)
    }

    private fun getDisplayValue(): Int {
        var value = min
        value = if (seekBar != null) {
            (seekBar?.progress ?: 0) + min
        } else {
            progress
        }
        if (rateBoostEnabled && rateBoost?.isChecked == true) {
            value *= VoiceSettings.RATE_BOOST_MULTIPLIER
            val boostedMax = max * VoiceSettings.RATE_BOOST_MULTIPLIER
            if (value > boostedMax) value = boostedMax
        }
        return value
    }

    private fun updateValueText() {
        if (valueText == null) return
        val displayValue = getDisplayValue()
        val text = String.format(getFormatter(), displayValue.toString())
        valueText?.text = text
        seekBar?.contentDescription = text
    }
}
