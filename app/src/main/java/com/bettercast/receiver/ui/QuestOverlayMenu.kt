package com.bettercast.receiver.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettercast.receiver.R
import com.bettercast.receiver.data.QuestControllerMode
import com.bettercast.receiver.data.SettingsStore
import com.bettercast.receiver.ui.components.BCBadge
import com.bettercast.receiver.ui.components.Segmented
import com.bettercast.receiver.ui.theme.BC
import com.bettercast.receiver.ui.theme.BCType
import com.bettercast.receiver.viewmodel.ReceiverViewModel
import kotlin.math.roundToInt

/**
 * Compact top-left HUD pills shown during a live stream for active Quest 2 Grip drag
 * and Gamepad WASD key emulation state.
 */
@Composable
fun QuestHudBadges(
    viewModel: ReceiverViewModel,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val questEnabled by viewModel.settings.questControllerEnabled.collectAsState()
    val questMode by viewModel.settings.questControllerMode.collectAsState()
    val isGripDragging by viewModel.isGripDragging.collectAsState()
    val activeWasd by viewModel.activeWasdKeys.collectAsState()

    AnimatedVisibility(
        visible = visible && questEnabled && (isGripDragging || questMode == QuestControllerMode.GAMEPAD),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isGripDragging) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xCC131314))
                        .border(BorderStroke(1.dp, BC.primary.copy(alpha = 0.65f)), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenWith,
                        contentDescription = null,
                        tint = BC.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.quest_drag_active),
                        style = BCType.label,
                        color = Color.White
                    )
                }
            }

            if (questMode == QuestControllerMode.GAMEPAD) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xCC131314))
                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Gamepad,
                        contentDescription = null,
                        tint = BC.primaryDim,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    listOf("W", "A", "S", "D").forEach { key ->
                        val active = activeWasd.contains(key)
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (active) BC.primary else Color.White.copy(alpha = 0.12f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = key,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Floating glass popover opened from the in-stream gear button.
 * Keeps sliders interactive without auto-closing so users can tune Quest 2 scroll/pointer
 * speed, deadzone, and Desktop/Gamepad mode live during a stream.
 */
@Composable
fun QuestStreamControlPanel(
    viewModel: ReceiverViewModel,
    aspectFill: Boolean,
    cursorMode: Boolean,
    navVisible: Boolean,
    pipSupported: Boolean,
    onToggleAspect: () -> Unit,
    onToggleCursorMode: () -> Unit,
    onToggleNav: () -> Unit,
    onToggleKeyboard: () -> Unit,
    onShowSetup: () -> Unit,
    onHideControls: () -> Unit,
    onEnterPip: () -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = viewModel.settings
    val questEnabled by settings.questControllerEnabled.collectAsState()
    val questMode by settings.questControllerMode.collectAsState()
    val scrollSpeed by settings.questScrollSpeed.collectAsState()
    val mouseSpeed by settings.questMouseSpeed.collectAsState()
    val deadzone by settings.questStickDeadzone.collectAsState()
    val invertScrollY by settings.questInvertScrollY.collectAsState()

    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .widthIn(min = 290.dp, max = 360.dp)
            .heightIn(max = 540.dp)
            .shadow(24.dp, shape, spotColor = Color.Black.copy(alpha = 0.65f))
            .clip(shape)
            .background(Color(0xEB1A1B1E))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)), shape)
            .padding(bottom = 12.dp)
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Tune,
                contentDescription = null,
                tint = BC.primaryDim,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.cd_display_options),
                style = BCType.cardTitle,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("stream_menu_close_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.quest_close_menu),
                    tint = Color.White.copy(alpha = 0.8f)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Quick view action chips
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverlayActionButton(
                    icon = Icons.Filled.AspectRatio,
                    label = stringResource(if (aspectFill) R.string.menu_fit_screen else R.string.menu_fill_screen),
                    onClick = onToggleAspect,
                    modifier = Modifier.weight(1f).testTag("menu_aspect_button")
                )
                OverlayActionButton(
                    icon = Icons.Filled.TouchApp,
                    label = stringResource(if (cursorMode) R.string.menu_touch_mode else R.string.menu_cursor_mode),
                    onClick = onToggleCursorMode,
                    modifier = Modifier.weight(1f).testTag("menu_cursor_mode_button")
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverlayActionButton(
                    icon = Icons.Filled.Keyboard,
                    label = stringResource(R.string.quest_open_keyboard),
                    onClick = onToggleKeyboard,
                    modifier = Modifier.weight(1f).testTag("menu_keyboard_button")
                )
                OverlayActionButton(
                    icon = Icons.Filled.VisibilityOff,
                    label = stringResource(R.string.menu_hide_controls),
                    onClick = onHideControls,
                    modifier = Modifier.weight(1f).testTag("menu_hide_controls_button")
                )
            }

            // Quest 2 Controller Live Tuning
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Gamepad,
                    contentDescription = null,
                    tint = BC.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.section_quest),
                    style = BCType.badge,
                    color = BC.primaryDim,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = questEnabled,
                    onCheckedChange = { settings.setQuestControllerEnabled(it) },
                    modifier = Modifier.testTag("stream_quest_enabled_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = BC.primary,
                        checkedBorderColor = BC.primary
                    )
                )
            }

            if (questEnabled) {
                Segmented(
                    options = listOf(
                        stringResource(R.string.quest_mode_desktop),
                        stringResource(R.string.quest_mode_gamepad)
                    ),
                    selectedIndex = if (questMode == QuestControllerMode.GAMEPAD) 1 else 0,
                    onSelect = { idx ->
                        settings.setQuestControllerMode(
                            if (idx == 1) QuestControllerMode.GAMEPAD else QuestControllerMode.DESKTOP
                        )
                    },
                    modifier = Modifier.testTag("stream_quest_mode_segment")
                )

                if (questMode == QuestControllerMode.DESKTOP) {
                    CompactSlider(
                        icon = Icons.Filled.SwapVert,
                        title = stringResource(R.string.quest_scroll_speed),
                        valueLabel = "${scrollSpeed.roundToInt()}×",
                        value = scrollSpeed,
                        valueRange = SettingsStore.MIN_SCROLL_SPEED..SettingsStore.MAX_SCROLL_SPEED,
                        onValueChange = { settings.setQuestScrollSpeed(it) },
                        testTag = "stream_scroll_speed_slider"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .clickable { settings.setQuestInvertScrollY(!invertScrollY) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.quest_invert_scroll_y),
                            style = BCType.bodySmall,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = invertScrollY,
                            onCheckedChange = { settings.setQuestInvertScrollY(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = BC.primary,
                                checkedBorderColor = BC.primary
                            )
                        )
                    }
                } else {
                    CompactSlider(
                        icon = Icons.Filled.Mouse,
                        title = stringResource(R.string.quest_mouse_speed),
                        valueLabel = "${(mouseSpeed * 1000f).roundToInt()}",
                        value = mouseSpeed,
                        valueRange = SettingsStore.MIN_MOUSE_SPEED..SettingsStore.MAX_MOUSE_SPEED,
                        onValueChange = { settings.setQuestMouseSpeed(it) },
                        testTag = "stream_mouse_speed_slider"
                    )
                }

                CompactSlider(
                    icon = Icons.Filled.Speed,
                    title = stringResource(R.string.quest_deadzone),
                    valueLabel = "${(deadzone * 100f).roundToInt()}%",
                    value = deadzone,
                    valueRange = SettingsStore.MIN_DEADZONE..SettingsStore.MAX_DEADZONE,
                    onValueChange = { settings.setQuestStickDeadzone(it) },
                    testTag = "stream_deadzone_slider"
                )

                // Legend pill
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(10.dp)
                ) {
                    BCBadge(
                        text = stringResource(
                            if (questMode == QuestControllerMode.GAMEPAD) R.string.quest_mode_gamepad
                            else R.string.quest_mode_desktop
                        ),
                        color = if (questMode == QuestControllerMode.GAMEPAD) BC.secondary else BC.primaryDim
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            if (questMode == QuestControllerMode.GAMEPAD) R.string.quest_legend_gamepad
                            else R.string.quest_legend_desktop
                        ),
                        style = BCType.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { settings.resetQuestDefaults() }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("stream_quest_reset_button"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = BC.primaryDim,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.quest_reset_defaults),
                            style = BCType.label,
                            color = BC.primaryDim
                        )
                    }
                }
            }

            // Secondary actions
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverlayActionButton(
                    icon = Icons.Outlined.HelpOutline,
                    label = stringResource(R.string.help_setup_guide),
                    onClick = onShowSetup,
                    modifier = Modifier.weight(1f).testTag("menu_setup_button")
                )
                OverlayActionButton(
                    icon = Icons.Filled.Tune,
                    label = stringResource(if (navVisible) R.string.menu_hide_nav else R.string.menu_show_nav),
                    onClick = onToggleNav,
                    modifier = Modifier.weight(1f).testTag("menu_nav_toggle_button")
                )
            }

            if (pipSupported) {
                OverlayActionButton(
                    icon = Icons.Filled.PictureInPicture,
                    label = stringResource(R.string.menu_picture_in_picture),
                    onClick = onEnterPip,
                    modifier = Modifier.fillMaxWidth().testTag("menu_pip_button")
                )
            }

            OverlayActionButton(
                icon = Icons.Filled.PowerSettingsNew,
                label = stringResource(R.string.action_disconnect),
                tint = Color(0xFFFF5252),
                onClick = onDisconnect,
                modifier = Modifier.fillMaxWidth().testTag("menu_disconnect_button")
            )
        }
    }
}

@Composable
private fun CompactSlider(
    icon: ImageVector,
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = BC.primaryDim, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(title, style = BCType.bodySmall, color = Color.White, modifier = Modifier.weight(1f))
            Text(valueLabel, style = BCType.label, color = BC.secondary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = BC.primary,
                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
            )
        )
    }
}

@Composable
private fun OverlayActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1
        )
    }
}
