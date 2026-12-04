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

package com.android.systemui.qs.ax.ui.panels

import android.content.Intent
import android.database.ContentObserver
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import android.widget.ImageView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.android.compose.animation.Expandable
import com.android.compose.animation.scene.ContentScope
import com.android.compose.gesture.gesturesDisabled
import com.android.internal.util.android.OmniJawsClient
import com.android.systemui.animation.Expandable as SystemUiExpandable
import com.android.systemui.common.ui.compose.Icon as SystemUiIcon
import com.android.systemui.common.ui.compose.PagerDots
import com.android.systemui.compose.modifiers.sysuiResTag
import com.android.systemui.development.ui.compose.QsDataUsage
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.qs.ax.res.R
import com.android.systemui.qs.ax.shared.model.AxQsTokens
import com.android.systemui.qs.ax.ui.grid.LocalAxQsCellConfig
import com.android.systemui.qs.ax.ui.header.AxQuickSettingsDate
import com.android.systemui.qs.footer.ui.viewmodel.FooterActionsButtonViewModel
import com.android.systemui.qs.footer.ui.viewmodel.FooterActionsForegroundServicesButtonViewModel
import com.android.systemui.qs.panels.ui.viewmodel.toolbar.ToolbarViewModel
import com.android.systemui.res.R as SysuiR
import com.android.systemui.shade.ui.viewmodel.ShadeHeaderViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ContentScope.AxQsDateHeader(
    toolbarViewModel: ToolbarViewModel,
    shadeHeaderViewModel: ShadeHeaderViewModel,
    showEdit: Boolean,
    showDate: Boolean = true,
    isFullyVisible: () -> Boolean,
    editButtonProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (showDate) {
                AxQuickSettingsDate(viewModel = shadeHeaderViewModel)
            }
            QsDataUsage(
                textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                compact = true,
            )
            AxQsWeather()
        }
        AxQsHeaderActions(
            viewModel = toolbarViewModel,
            isFullyVisible = isFullyVisible,
            editButtonProgress = editButtonProgress,
            showEdit = showEdit,
            modifier = Modifier.offset(x = 6.dp),
        )
    }
}

@Composable
private fun AxQsWeather(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var weatherInfo by remember { mutableStateOf<OmniJawsClient.WeatherInfo?>(null) }
    var weatherIcon by remember { mutableStateOf<Drawable?>(null) }

    DisposableEffect(context) {
        val client = OmniJawsClient.get()
        val cr = context.contentResolver

        fun refreshWeather() {
            scope.launch {
                val result =
                    withContext(Dispatchers.IO) {
                        try {
                            val headerEnabled =
                                Settings.System.getIntForUser(
                                    cr,
                                    "qs_header_weather",
                                    1,
                                    UserHandle.USER_CURRENT,
                                ) != 0
                            if (!headerEnabled || !client.isOmniJawsEnabled(context)) {
                                null to null
                            } else {
                                client.queryWeather(context)
                                val info = client.weatherInfo
                                val icon =
                                    if (info != null) {
                                        client.getWeatherConditionImage(context, info.conditionCode)
                                    } else {
                                        null
                                    }
                                info to icon
                            }
                        } catch (e: Exception) {
                            Log.e("AxQsWeather", "Failed to update OmniJaws weather", e)
                            null to null
                        }
                    }
                weatherInfo = result.first
                weatherIcon = result.second
            }
        }

        val contentObserver =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean, uri: Uri?) {
                    refreshWeather()
                }
            }
        try {
            cr.registerContentObserver(OmniJawsClient.WEATHER_URI, true, contentObserver)
            cr.registerContentObserver(OmniJawsClient.SETTINGS_URI, true, contentObserver)
            cr.registerContentObserver(
                Settings.System.getUriFor("qs_header_weather"),
                false,
                contentObserver,
                UserHandle.USER_ALL,
            )
        } catch (e: Exception) {
            Log.e("AxQsWeather", "Failed to register ContentObserver", e)
        }

        refreshWeather()

        onDispose {
            try {
                cr.unregisterContentObserver(contentObserver)
            } catch (_: Exception) {}
        }
    }

    val info = weatherInfo ?: return
    if (info.temp.isNullOrEmpty() || info.temp == "-") return

    val tempUnits = info.tempUnits ?: "°C"
    val condition = info.condition?.takeIf { it.isNotEmpty() }
    val weatherText =
        if (condition != null) "${info.temp}$tempUnits • $condition" else "${info.temp}$tempUnits"

    Row(
        modifier =
            modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                    try {
                        val intent =
                            Intent(Intent.ACTION_MAIN).apply {
                                setClassName(
                                    OmniJawsClient.SERVICE_PACKAGE,
                                    OmniJawsClient.SERVICE_PACKAGE + ".WeatherActivity",
                                )
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        try {
                            val fallback =
                                Intent(Intent.ACTION_MAIN).apply {
                                    setClassName(
                                        OmniJawsClient.SERVICE_PACKAGE,
                                        OmniJawsClient.SERVICE_PACKAGE + ".SettingsActivity",
                                    )
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                            context.startActivity(fallback)
                        } catch (_: Exception) {}
                    }
                }
                .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        weatherIcon?.let { icon ->
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
                },
                update = { view -> view.setImageDrawable(icon) },
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = weatherText,
            style =
                MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ContentScope.AxQsHeaderActions(
    viewModel: ToolbarViewModel,
    isFullyVisible: () -> Boolean,
    editButtonProgress: () -> Float,
    showEdit: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (showEdit) {
            AxEditButton(viewModel, isFullyVisible, editButtonProgress)
        }
        FooterIconButton(
            model = viewModel.settingsButtonViewModel,
            containerColor = LocalAxQsCellConfig.current.backgroundColor(),
            modifier =
                Modifier.sysuiResTag("settings_button_container").minimumInteractiveComponentSize(),
        )
        AxFooterOverflowMenu(viewModel)
    }
}

@Composable
internal fun AxQsPagerIndicator(pagerState: PagerState, modifier: Modifier = Modifier) {
    if (pagerState.pageCount > 1) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            PagerDots(
                pagerState = pagerState,
                activeColor = MaterialTheme.colorScheme.primary,
                nonActiveColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                showArrows = false,
            )
        }
    }
}

@Composable
private fun AxEditButton(
    viewModel: ToolbarViewModel,
    isFullyVisible: () -> Boolean,
    editButtonProgress: () -> Float,
) {
    val editModeButtonViewModel =
        rememberViewModel("AxQsActions") { viewModel.editModeButtonViewModelFactory.create() }
    if (!editModeButtonViewModel.isEditButtonVisible) return
    val editEnabled by remember(editButtonProgress, isFullyVisible) {
        derivedStateOf {
            editButtonProgress() >= EDIT_BUTTON_ENABLE_THRESHOLD && isFullyVisible()
        }
    }
    Box(
        modifier =
            Modifier.graphicsLayer {
                val progress = editButtonProgress().coerceIn(0f, 1f)
                val minScale = AxQsTokens.Animation.TILE_REVEAL_MIN_SCALE
                val scale = minScale + (1f - minScale) * progress
                alpha = progress
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
                .then(
                    if (editEnabled) {
                        Modifier
                    } else {
                        Modifier.gesturesDisabled().clearAndSetSemantics {}
                    }
                )
    ) {
        Expandable(
            color = LocalAxQsCellConfig.current.backgroundColor(),
            shape = CircleShape,
            onClick = { editModeButtonViewModel.onButtonClick() },
            modifier =
                Modifier.sysuiResTag("qs_edit_mode_button").minimumInteractiveComponentSize(),
            useModifierBasedImplementation = true,
        ) {
            Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = stringResource(
                        SysuiR.string.accessibility_quick_settings_edit
                    ),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun AxFooterOverflowMenu(viewModel: ToolbarViewModel) {
    var expanded by remember { mutableStateOf(false) }
    var expandable by remember { mutableStateOf<SystemUiExpandable?>(null) }
    val context = LocalContext.current
    val menuColor =
        LocalAxQsCellConfig.current.backgroundColor().compositeOver(
            MaterialTheme.colorScheme.surface
        )
    Box {
        Expandable(
            color = LocalAxQsCellConfig.current.backgroundColor(),
            shape = CircleShape,
            onClick = {
                expandable = it
                expanded = true
            },
            modifier = Modifier.minimumInteractiveComponentSize(),
            useModifierBasedImplementation = true,
        ) {
            Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(
                        SysuiR.string.qs_edit_menu_content_description
                    ),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = DpOffset(0.dp, (-12).dp),
            shape = RoundedCornerShape(24.dp),
            containerColor = menuColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            viewModel.foregroundServicesViewModel?.let { model ->
                AxForegroundServicesMenuItem(model) {
                    val source = expandable ?: return@AxForegroundServicesMenuItem
                    expanded = false
                    model.onClick(context, source)
                }
            }
            AxPowerMenuItem(viewModel.powerButtonViewModel) {
                val source = expandable ?: return@AxPowerMenuItem
                expanded = false
                viewModel.powerButtonViewModel.onClick(source)
            }
        }
    }
}

@Composable
private fun AxForegroundServicesMenuItem(
    model: FooterActionsForegroundServicesButtonViewModel,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = stringResource(R.string.ax_qs_running_services),
                style = MaterialTheme.typography.labelLarge,
            )
        },
        leadingIcon = {
            SystemUiIcon(
                icon = model.icon,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        },
        trailingIcon = {
            Text(
                text = model.foregroundServicesCount.toString(),
                style = MaterialTheme.typography.labelMedium,
            )
        },
        onClick = onClick,
        modifier = Modifier.heightIn(min = 52.dp),
    )
}

@Composable
private fun AxPowerMenuItem(model: FooterActionsButtonViewModel, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(
                text = stringResource(SysuiR.string.accessibility_quick_settings_power_menu),
                style = MaterialTheme.typography.labelLarge,
            )
        },
        leadingIcon = {
            SystemUiIcon(
                icon = model.icon,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        },
        onClick = onClick,
        modifier = Modifier.heightIn(min = 52.dp),
    )
}

@Composable
private fun FooterIconButton(
    model: FooterActionsButtonViewModel?,
    containerColor: Color,
    modifier: Modifier = Modifier,
) {
    if (model == null) return
    Expandable(
        color = containerColor,
        shape = CircleShape,
        onClick = model.onClick,
        modifier = modifier,
        useModifierBasedImplementation = true,
    ) {
        Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            SystemUiIcon(
                icon = model.icon,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private const val EDIT_BUTTON_ENABLE_THRESHOLD = 0.99f
