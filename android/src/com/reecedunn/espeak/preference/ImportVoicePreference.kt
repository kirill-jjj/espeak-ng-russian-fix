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

package com.reecedunn.espeak.preference

import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.os.Environment
import android.preference.DialogPreference
import android.util.AttributeSet
import android.view.View
import android.widget.Spinner
import com.reecedunn.espeak.CheckVoiceData
import com.reecedunn.espeak.DownloadVoiceData
import com.reecedunn.espeak.FileListAdapter
import com.reecedunn.espeak.FileUtils
import com.reecedunn.espeak.R
import java.io.File

class ImportVoicePreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0,
) : DialogPreference(context, attrs, defStyle) {

    private var root: File = Environment.getExternalStorageDirectory()
    private var dictionaries: Spinner? = null

    init {
        dialogLayoutResource = R.layout.import_voice_preference
        layoutResource = R.layout.information_view
        setPositiveButtonText(android.R.string.ok)
        setNegativeButtonText(android.R.string.cancel)
    }

    fun setDescription(resId: Int) {
        callChangeListener(getContext().getString(resId))
    }

    override fun onCreateDialogView(): View {
        val root = super.onCreateDialogView()
        dictionaries = root.findViewById(R.id.dictionaries)
        return root
    }

    override fun onBindDialogView(view: View) {
        super.onBindDialogView(view)
        val dictionaries = root.listFiles { file ->
            !file.isDirectory && file.name.endsWith("_dict")
        }
        if (dictionaries != null) {
            dictionaries.sort()
            this.dictionaries?.adapter =
                FileListAdapter(getContext() as android.app.Activity, dictionaries)
        }
    }

    override fun onClick(dialog: DialogInterface, which: Int) {
        if (which == DialogInterface.BUTTON_POSITIVE) {
            val source = dictionaries?.selectedItem as? File
            if (source != null) {
                // Import runs on a background thread; the destination path is
                // captured before dispatch so no Context is held past the
                // dialog lifecycle.
                val context = getContext()
                val destination = File(CheckVoiceData.getDataPath(context), source.name)
                val imported = runCatching {
                    FileUtils.write(destination, FileUtils.readBinary(source))
                }.isSuccess
                if (imported) {
                    context.sendBroadcast(Intent(DownloadVoiceData.BROADCAST_LANGUAGES_UPDATED))
                }
            }
        }
        super.onClick(dialog, which)
    }
}
