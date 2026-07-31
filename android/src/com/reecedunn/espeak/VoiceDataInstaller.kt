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

package com.reecedunn.espeak

import android.content.Context
import android.util.Log
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

/**
 * Installs and verifies the bundled eSpeak NG voice data
 * (res/raw/espeakdata.zip).
 */
object VoiceDataInstaller {
    private const val TAG = "eSpeakTTS"

    /** Resources required for eSpeak to run correctly. */
    private val BASE_RESOURCES = listOf(
        "version",
        "intonations",
        "phondata",
        "phonindex",
        "phontab",
        "en_dict",
    )

    private fun dataPath(context: Context): File =
        CheckVoiceData.getDataPath(context)

    fun hasBaseResources(context: Context): Boolean =
        hasBaseResources(dataPath(context))

    fun hasBaseResources(dataPath: File): Boolean {
        return BASE_RESOURCES.all { resource ->
            val resourceFile = File(dataPath, resource)
            if (resourceFile.exists()) {
                true
            } else {
                Log.e(TAG, "Missing base resource: ${resourceFile.path}")
                false
            }
        }
    }

    fun canUpgradeResources(context: Context): Boolean {
        return try {
            val version = FileUtils.read(context.resources.openRawResource(R.raw.espeakdata_version))
            val installedVersion = FileUtils.read(File(dataPath(context), "version"))
            version != installedVersion
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Extracts res/raw/espeakdata into the device-protected voices directory.
     *
     * Zip Slip protection: every entry must canonicalize inside the target
     * directory before it is written.
     */
    fun extractVoiceData(context: Context): Boolean {
        val dataPath = dataPath(context)
        FileUtils.rmdir(dataPath)

        val stream = context.resources.openRawResource(R.raw.espeakdata)
        val zipStream = ZipInputStream(BufferedInputStream(stream))
        val outputDir = dataPath.parentFile

        try {
            val canonicalOutputDirPath = outputDir.canonicalPath + File.separator
            val buffer = ByteArray(10240)

            while (true) {
                val entry = zipStream.nextEntry ?: break
                val file = File(outputDir, entry.name)
                if (!file.canonicalPath.startsWith(canonicalOutputDirPath)) {
                    throw SecurityException("Zip entry outside target dir: ${entry.name}")
                }
                if (entry.isDirectory) {
                    file.mkdirs()
                    continue
                }
                file.parentFile?.mkdirs()
                FileOutputStream(file).use { output ->
                    while (true) {
                        val bytesRead = zipStream.read(buffer)
                        if (bytesRead == -1) break
                        output.write(buffer, 0, bytesRead)
                    }
                }
                zipStream.closeEntry()
            }

            val version = FileUtils.read(context.resources.openRawResource(R.raw.espeakdata_version))
            FileUtils.write(File(dataPath, "version"), version)
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to extract voice data", e)
            return false
        } finally {
            try {
                zipStream.close()
            } catch (e: Exception) {
                // ignored
            }
        }
    }
}
