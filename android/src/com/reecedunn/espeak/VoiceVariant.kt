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

package com.reecedunn.espeak

/**
 * A voice variant, e.g. "male", "m3", "klatt", "male-young".
 *
 * The parsed form distinguishes the gender-only variants ("male"/"female",
 * where [variant] is null and [gender] is set) from named variants
 * (e.g. "klatt", where [variant] holds the name and [gender] is unspecified).
 */
class VoiceVariant private constructor(
    variantArg: String,
    val age: Int,
) {
    val variant: String?
    val gender: Int

    init {
        when (variantArg) {
            MALE -> {
                variant = null
                gender = SpeechSynthesis.GENDER_MALE
            }
            FEMALE -> {
                variant = null
                gender = SpeechSynthesis.GENDER_FEMALE
            }
            else -> {
                variant = variantArg
                gender = SpeechSynthesis.GENDER_UNSPECIFIED
            }
        }
    }

    override fun toString(): String {
        val ret = when (gender) {
            SpeechSynthesis.GENDER_MALE -> MALE
            SpeechSynthesis.GENDER_FEMALE -> FEMALE
            else -> variant ?: ""
        }
        return when (age) {
            SpeechSynthesis.AGE_YOUNG -> "$ret-young"
            SpeechSynthesis.AGE_OLD -> "$ret-old"
            else -> ret
        }
    }

    override fun equals(other: Any?): Boolean {
        if (other !is VoiceVariant) return false
        if (variant == null || other.variant == null) {
            return other.variant == null && variant == null &&
                other.gender == gender && other.age == age
        }
        return other.variant == variant && other.gender == gender && other.age == age
    }

    override fun hashCode(): Int {
        var result = variant?.hashCode() ?: 0
        result = 31 * result + gender
        result = 31 * result + age
        return result
    }

    companion object {
        const val MALE = "male"
        const val FEMALE = "female"

        /** Parse a variant string such as "m3", "female-young" or "klatt". */
        fun parse(value: String): VoiceVariant? {
            val parts = value.split('-')
            val age = when (parts.size) {
                1 -> SpeechSynthesis.AGE_ANY
                2 -> if (parts[1] == "young") SpeechSynthesis.AGE_YOUNG else SpeechSynthesis.AGE_OLD
                else -> return null
            }
            return VoiceVariant(parts[0], age)
        }

        fun male(): VoiceVariant = VoiceVariant(MALE, SpeechSynthesis.AGE_ANY)
        fun female(): VoiceVariant = VoiceVariant(FEMALE, SpeechSynthesis.AGE_ANY)
    }
}
