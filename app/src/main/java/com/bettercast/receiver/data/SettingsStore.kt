package com.bettercast.receiver.data

import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Which way the stream is held. AUTO follows the device and respects rotation lock. */
enum class StreamOrientation { AUTO, LANDSCAPE, PORTRAIT }

/**
 * Meta Quest 2 Touch controller behavior profile:
 * - DESKTOP: Right stick scrolls continuously (AXIS_Z/RZ), laser moves pointer.
 * - GAMEPAD: Left stick emulates WASD keys (AXIS_X/Y), right stick moves pointer (AXIS_Z/RZ).
 */
enum class QuestControllerMode { DESKTOP, GAMEPAD }

/**
 * Persisted receiver preferences, mirroring the iOS settings screen plus Quest 2 controller tuning.
 */
class SettingsStore(context: Context) {

    companion object {
        private const val PREFS = "bettercast.settings"
        private const val KEY_DEVICE_NAME = "deviceName"
        private const val KEY_ASPECT_FILL = "aspectFill"
        private const val KEY_AUDIO_ENABLED = "audioEnabled"
        private const val KEY_CURSOR_MODE = "cursorMode"
        private const val KEY_AUTO_PIP = "autoPipEnabled"
        private const val KEY_THEME = "themeMode"
        private const val KEY_STREAM_ORIENTATION = "streamOrientation"
        private const val KEY_DONATE_SILENCED = "donatePromptSilenced"
        private const val KEY_LAUNCH_COUNT = "donatePromptLaunchCount"

        // Quest 2 / Horizon OS controller tuning keys
        private const val KEY_QUEST_ENABLED = "questControllerEnabled"
        private const val KEY_QUEST_MODE = "questControllerMode"
        private const val KEY_QUEST_SCROLL_SPEED = "questScrollSpeed"
        private const val KEY_QUEST_MOUSE_SPEED = "questMouseSpeed"
        private const val KEY_QUEST_DEADZONE = "questStickDeadzone"
        private const val KEY_QUEST_INVERT_SCROLL_Y = "questInvertScrollY"

        const val DEFAULT_SCROLL_SPEED = 12f
        const val MIN_SCROLL_SPEED = 2f
        const val MAX_SCROLL_SPEED = 30f

        const val DEFAULT_MOUSE_SPEED = 0.015f
        const val MIN_MOUSE_SPEED = 0.004f
        const val MAX_MOUSE_SPEED = 0.045f

        const val DEFAULT_DEADZONE = 0.15f
        const val MIN_DEADZONE = 0.05f
        const val MAX_DEADZONE = 0.40f

        /** Where the donation prompt and the settings row both send people. */
        const val DONATE_URL = "https://whop.com/bettercast-vr/bettercast-vr-f6"

        /** Falls back to the phone's model, the way iOS falls back to UIDevice.name. */
        fun defaultDeviceName(): String = "${Build.MANUFACTURER} ${Build.MODEL}"
            .replaceFirstChar { it.uppercase() }
    }

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _deviceName = MutableStateFlow(
        prefs.getString(KEY_DEVICE_NAME, null)?.takeIf { it.isNotBlank() } ?: defaultDeviceName()
    )
    val deviceName: StateFlow<String> = _deviceName.asStateFlow()

    private val _aspectFill = MutableStateFlow(prefs.getBoolean(KEY_ASPECT_FILL, false))
    val aspectFill: StateFlow<Boolean> = _aspectFill.asStateFlow()

    private val _audioEnabled = MutableStateFlow(prefs.getBoolean(KEY_AUDIO_ENABLED, true))
    val audioEnabled: StateFlow<Boolean> = _audioEnabled.asStateFlow()

    /** False = touch (taps land where you touch), true = trackpad-style pointer. */
    private val _cursorMode = MutableStateFlow(prefs.getBoolean(KEY_CURSOR_MODE, false))
    val cursorMode: StateFlow<Boolean> = _cursorMode.asStateFlow()

    private val _autoPipEnabled = MutableStateFlow(prefs.getBoolean(KEY_AUTO_PIP, true))
    val autoPipEnabled: StateFlow<Boolean> = _autoPipEnabled.asStateFlow()

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: "") }
            .getOrDefault(ThemeMode.SYSTEM)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _streamOrientation = MutableStateFlow(
        runCatching { StreamOrientation.valueOf(prefs.getString(KEY_STREAM_ORIENTATION, null) ?: "") }
            .getOrDefault(StreamOrientation.LANDSCAPE)
    )
    val streamOrientation: StateFlow<StreamOrientation> = _streamOrientation.asStateFlow()

    // ---- Quest 2 / Horizon OS controller state ------------------------------

    private val _questControllerEnabled = MutableStateFlow(prefs.getBoolean(KEY_QUEST_ENABLED, true))
    val questControllerEnabled: StateFlow<Boolean> = _questControllerEnabled.asStateFlow()

    private val _questControllerMode = MutableStateFlow(
        runCatching { QuestControllerMode.valueOf(prefs.getString(KEY_QUEST_MODE, null) ?: "") }
            .getOrDefault(QuestControllerMode.DESKTOP)
    )
    val questControllerMode: StateFlow<QuestControllerMode> = _questControllerMode.asStateFlow()

    private val _questScrollSpeed = MutableStateFlow(
        prefs.getFloat(KEY_QUEST_SCROLL_SPEED, DEFAULT_SCROLL_SPEED)
            .coerceIn(MIN_SCROLL_SPEED, MAX_SCROLL_SPEED)
    )
    val questScrollSpeed: StateFlow<Float> = _questScrollSpeed.asStateFlow()

    private val _questMouseSpeed = MutableStateFlow(
        prefs.getFloat(KEY_QUEST_MOUSE_SPEED, DEFAULT_MOUSE_SPEED)
            .coerceIn(MIN_MOUSE_SPEED, MAX_MOUSE_SPEED)
    )
    val questMouseSpeed: StateFlow<Float> = _questMouseSpeed.asStateFlow()

    private val _questStickDeadzone = MutableStateFlow(
        prefs.getFloat(KEY_QUEST_DEADZONE, DEFAULT_DEADZONE)
            .coerceIn(MIN_DEADZONE, MAX_DEADZONE)
    )
    val questStickDeadzone: StateFlow<Float> = _questStickDeadzone.asStateFlow()

    private val _questInvertScrollY = MutableStateFlow(prefs.getBoolean(KEY_QUEST_INVERT_SCROLL_Y, true))
    val questInvertScrollY: StateFlow<Boolean> = _questInvertScrollY.asStateFlow()

    fun setStreamOrientation(value: StreamOrientation) {
        _streamOrientation.value = value
        prefs.edit().putString(KEY_STREAM_ORIENTATION, value.name).apply()
    }

    fun setDeviceName(value: String) {
        val cleaned = value.trim().ifBlank { defaultDeviceName() }
        _deviceName.value = cleaned
        prefs.edit().putString(KEY_DEVICE_NAME, cleaned).apply()
    }

    fun setAspectFill(value: Boolean) {
        _aspectFill.value = value
        prefs.edit().putBoolean(KEY_ASPECT_FILL, value).apply()
    }

    fun setAudioEnabled(value: Boolean) {
        _audioEnabled.value = value
        prefs.edit().putBoolean(KEY_AUDIO_ENABLED, value).apply()
    }

    fun setCursorMode(value: Boolean) {
        _cursorMode.value = value
        prefs.edit().putBoolean(KEY_CURSOR_MODE, value).apply()
    }

    fun setAutoPipEnabled(value: Boolean) {
        _autoPipEnabled.value = value
        prefs.edit().putBoolean(KEY_AUTO_PIP, value).apply()
    }

    fun setThemeMode(value: ThemeMode) {
        _themeMode.value = value
        prefs.edit().putString(KEY_THEME, value.name).apply()
    }

    fun setQuestControllerEnabled(value: Boolean) {
        _questControllerEnabled.value = value
        prefs.edit().putBoolean(KEY_QUEST_ENABLED, value).apply()
    }

    fun setQuestControllerMode(value: QuestControllerMode) {
        _questControllerMode.value = value
        prefs.edit().putString(KEY_QUEST_MODE, value.name).apply()
    }

    fun setQuestScrollSpeed(value: Float) {
        val clamped = value.coerceIn(MIN_SCROLL_SPEED, MAX_SCROLL_SPEED)
        _questScrollSpeed.value = clamped
        prefs.edit().putFloat(KEY_QUEST_SCROLL_SPEED, clamped).apply()
    }

    fun setQuestMouseSpeed(value: Float) {
        val clamped = value.coerceIn(MIN_MOUSE_SPEED, MAX_MOUSE_SPEED)
        _questMouseSpeed.value = clamped
        prefs.edit().putFloat(KEY_QUEST_MOUSE_SPEED, clamped).apply()
    }

    fun setQuestStickDeadzone(value: Float) {
        val clamped = value.coerceIn(MIN_DEADZONE, MAX_DEADZONE)
        _questStickDeadzone.value = clamped
        prefs.edit().putFloat(KEY_QUEST_DEADZONE, clamped).apply()
    }

    fun setQuestInvertScrollY(value: Boolean) {
        _questInvertScrollY.value = value
        prefs.edit().putBoolean(KEY_QUEST_INVERT_SCROLL_Y, value).apply()
    }

    fun resetQuestDefaults() {
        setQuestScrollSpeed(DEFAULT_SCROLL_SPEED)
        setQuestMouseSpeed(DEFAULT_MOUSE_SPEED)
        setQuestStickDeadzone(DEFAULT_DEADZONE)
        setQuestInvertScrollY(true)
    }

    // ---- donation prompt ------------------------------------------------------

    fun shouldShowDonatePromptOnLaunch(): Boolean {
        val count = prefs.getInt(KEY_LAUNCH_COUNT, 0) + 1
        prefs.edit().putInt(KEY_LAUNCH_COUNT, count).apply()
        if (prefs.getBoolean(KEY_DONATE_SILENCED, false)) return false
        return count > 1
    }

    fun silenceDonatePrompt() {
        prefs.edit().putBoolean(KEY_DONATE_SILENCED, true).apply()
    }
}
