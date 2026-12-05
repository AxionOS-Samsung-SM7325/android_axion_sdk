/*
 * Copyright (C) 2025-2026 AxionOS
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

package com.android.systemui.qs.ax.tiles.flashlight

import androidx.compose.runtime.staticCompositionLocalOf
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.statusbar.policy.FlashlightController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import kotlin.math.roundToInt

val LocalAxFlashlightSliderViewModel = staticCompositionLocalOf<AxFlashlightSliderViewModel> {
    error("AxFlashlightSliderViewModel not provided")
}

data class FlashlightSliderState(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val strengthSupported: Boolean = false,
    val level: Int = 1,
    val maxLevel: Int = 1,
    val defaultLevel: Int = 1,
)

@SysUISingleton
class AxFlashlightSliderViewModel @Inject constructor(
    private val flashlightController: FlashlightController,
) {
    private val _state = MutableStateFlow(readState())
    val state: StateFlow<FlashlightSliderState> = _state.asStateFlow()

    private val listener =
        object : FlashlightController.FlashlightListener {
            override fun onFlashlightChanged(enabled: Boolean) {
                refresh()
            }

            override fun onFlashlightError() {
                refresh()
            }

            override fun onFlashlightAvailabilityChanged(available: Boolean) {
                refresh()
            }

            override fun onFlashlightStrengthChanged(level: Int) {
                refresh()
            }
        }

    init {
        flashlightController.addCallback(listener)
    }

    fun toggle() {
        if (!flashlightController.isAvailable) return
        flashlightController.setFlashlight(!flashlightController.isEnabled)
        refresh()
    }

    fun setLevel(rawLevel: Float) {
        if (!flashlightController.isAvailable) return
        val maxLevel = flashlightController.maxLevel
        if (!flashlightController.isStrengthControlSupported || maxLevel <= 1) {
            val targetEnabled = rawLevel >= 0.5f
            if (flashlightController.isEnabled != targetEnabled) {
                flashlightController.setFlashlight(targetEnabled)
                refresh()
            }
            return
        }

        val target = rawLevel.roundToInt().coerceIn(0, maxLevel)
        if (target == 0) {
            if (flashlightController.isEnabled) {
                flashlightController.setFlashlight(false)
                refresh()
            }
            return
        }

        if (!flashlightController.isEnabled) {
            flashlightController.setFlashlight(true)
        }
        flashlightController.setFlashlightStrengthLevel(target)
        refresh()
    }

    private fun refresh() {
        _state.value = readState()
    }

    private fun readState(): FlashlightSliderState {
        val hasFlash = flashlightController.hasFlashlight()
        val available = hasFlash && flashlightController.isAvailable
        val maxLevel = flashlightController.maxLevel.coerceAtLeast(1)
        val strengthSupported =
            flashlightController.isStrengthControlSupported && maxLevel > 1
        val defaultLevel = flashlightController.defaultLevel.coerceIn(1, maxLevel)
        val level = flashlightController.currentLevel.coerceIn(1, maxLevel)
        return FlashlightSliderState(
            available = available,
            enabled = available && flashlightController.isEnabled,
            strengthSupported = strengthSupported,
            level = level,
            maxLevel = maxLevel,
            defaultLevel = defaultLevel,
        )
    }
}
