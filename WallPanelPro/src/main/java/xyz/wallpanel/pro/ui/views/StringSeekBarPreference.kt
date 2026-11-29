/*
 * Copyright (c) 2026 WallPanel
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed
 * under the License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR
 * CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package xyz.wallpanel.pro.ui.views

import android.content.Context
import android.util.AttributeSet
import androidx.preference.SeekBarPreference

/**
 * A seek bar that stores its number as text, the way every other numeric
 * setting in the app is stored, so Configuration's string-based getters and
 * settings import/export keep working. Picking the value on the row itself
 * also avoids the edit dialog and the keyboard, which is awkward on a
 * landscape kiosk screen.
 */
class StringSeekBarPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : SeekBarPreference(context, attrs) {

    override fun persistInt(value: Int): Boolean = persistString(value.toString())

    override fun getPersistedInt(defaultReturnValue: Int): Int =
        getPersistedString(defaultReturnValue.toString())?.toIntOrNull() ?: defaultReturnValue
}
