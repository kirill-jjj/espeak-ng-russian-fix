/*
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

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream

/**
 * File helpers. All streams are closed via [use] to guarantee resource release.
 */
object FileUtils {
    fun read(file: File): String =
        FileInputStream(file).use { read(it, file.length().toInt()) }

    fun read(stream: InputStream): String =
        read(stream, stream.available())

    fun read(stream: InputStream, length: Int): String =
        readByteArray(stream, length).toString()

    fun readBinary(file: File): ByteArray =
        FileInputStream(file).use { readBinary(it, file.length().toInt()) }

    fun readBinary(stream: InputStream): ByteArray =
        readBinary(stream, stream.available())

    fun readBinary(stream: InputStream, length: Int): ByteArray =
        readByteArray(stream, length).toByteArray()

    private fun readByteArray(stream: InputStream, length: Int): ByteArrayOutputStream {
        val content = ByteArrayOutputStream(length)
        var c = stream.read()
        while (c != -1) {
            content.write(c)
            c = stream.read()
        }
        return content
    }

    fun write(outputFile: File, contents: String) {
        write(outputFile, contents.toByteArray())
    }

    fun write(outputFile: File, contents: ByteArray) {
        FileOutputStream(outputFile).use { it.write(contents, 0, contents.size) }
    }

    fun rmdir(directory: File) {
        directory.deleteRecursively()
    }
}
