/*
 * Copyright 2025-2026 AxionOS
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

package com.android.systemui.qs.ax.ui.controls

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.systemui.qs.ax.res.R
import com.android.systemui.qs.ax.shared.model.AxQsVerticalSliderStyle
import com.android.systemui.qs.ax.tiles.flashlight.AxFlashlightSliderViewModel
import com.android.systemui.qs.ax.tiles.flashlight.LocalAxFlashlightSliderViewModel
import com.android.systemui.res.R as SysuiR

@Composable
internal fun AxQsFlashlightControl(
    verticalStyle: AxQsVerticalSliderStyle,
    entranceProgress: () -> Float,
    interactive: Boolean = true,
    viewModel: AxFlashlightSliderViewModel = LocalAxFlashlightSliderViewModel.current,
    modifier: Modifier = Modifier,
) {
    AxQsSliderControl(
        verticalStyle = verticalStyle,
        entranceProgress = entranceProgress,
        modifier = modifier,
    ) { sliderHeight ->
        AxFlashlightSlider(
            viewModel = viewModel,
            sliderHeight = sliderHeight,
            verticalStyle = verticalStyle,
            interactive = interactive,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
internal fun AxFlashlightSlider(
    viewModel: AxFlashlightSliderViewModel,
    sliderHeight: Dp,
    verticalStyle: AxQsVerticalSliderStyle,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val maxLevel = if (state.strengthSupported && state.maxLevel > 1) state.maxLevel else 1
    val valueRange = 0f..maxLevel.toFloat()
    val targetValue =
        when {
            !interactive -> (maxLevel * 0.6f).coerceAtLeast(1f)
            !state.enabled -> 0f
            state.strengthSupported && state.maxLevel > 1 -> state.level.toFloat()
            else -> 1f
        }
    val animatedValue by
        animateFloatAsState(targetValue = targetValue, label = "AxFlashlightSliderValue")
    val interactionSource = remember { MutableInteractionSource() }
    val label = stringResource(R.string.ax_qs_flashlight_vertical)
    val stateDesc =
        when {
            !state.available -> stringResource(SysuiR.string.quick_settings_flashlight_camera_in_use)
            !state.enabled -> stringResource(SysuiR.string.switch_bar_off)
            state.strengthSupported && state.maxLevel > 1 ->
                stringResource(R.string.ax_qs_flashlight_level, state.level, state.maxLevel)
            else -> stringResource(SysuiR.string.switch_bar_on)
        }
    val iconRes =
        if (!interactive || state.enabled) {
            SysuiR.drawable.vd_flashlight_on
        } else {
            SysuiR.drawable.vd_flashlight_off
        }

    AxQsSlider(
        value = animatedValue,
        onValueChange = { newValue ->
            if (interactive && state.available) {
                viewModel.setLevel(newValue)
            }
        },
        onValueChangeFinished = null,
        valueRange = valueRange,
        enabled = interactive && state.available,
        interactionSource = interactionSource,
        sliderHeight = sliderHeight,
        verticalStyle = verticalStyle,
        onIconClick = {
            if (interactive && state.available) {
                viewModel.toggle()
            }
        },
        icon = { iconModifier ->
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = iconModifier,
            )
        },
        modifier =
            modifier
                .fillMaxSize()
                .clearAndSetSemantics {
                    contentDescription = label
                    stateDescription = stateDesc
                    progressBarRangeInfo = ProgressBarRangeInfo(targetValue, valueRange)
                    if (interactive && state.available) {
                        setProgress { requested ->
                            viewModel.setLevel(requested.coerceIn(valueRange))
                            true
                        }
                    }
                },
    )
}
