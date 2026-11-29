/*
 * Copyright (c) 2022 WallPanel
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed
 * under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package xyz.wallpanel.pro.ui.fragments

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.Settings
import android.text.InputType
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.widget.CheckBox
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ShareCompat
import androidx.core.content.FileProvider
import androidx.core.view.MenuProvider
import androidx.lifecycle.Lifecycle
import androidx.navigation.Navigation
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreference
import org.json.JSONObject
import java.io.File
import xyz.wallpanel.pro.BuildConfig
import xyz.wallpanel.pro.R
import xyz.wallpanel.pro.network.HomeAssistantSpeech
import xyz.wallpanel.pro.persistence.SettingsBackup
import xyz.wallpanel.pro.persistence.Configuration
import xyz.wallpanel.pro.persistence.Configuration.Companion.PREF_SCREENSAVER_DIM_VALUE
import xyz.wallpanel.pro.persistence.Configuration.Companion.PREF_SCREEN_BRIGHTNESS
import xyz.wallpanel.pro.ui.activities.SettingsActivity.Companion.PERMISSIONS_REQUEST_WRITE_SETTINGS
import xyz.wallpanel.pro.ui.views.GeckoViewWrapper
import xyz.wallpanel.pro.ui.views.SettingsCodeView
import xyz.wallpanel.pro.ui.views.StringSeekBarPreference
import xyz.wallpanel.pro.utils.AppExit
import xyz.wallpanel.pro.utils.Lockdown
import xyz.wallpanel.pro.utils.AppRestartHelper
import xyz.wallpanel.pro.utils.DashboardLogin
import xyz.wallpanel.pro.utils.DiagnosticLog
import xyz.wallpanel.pro.utils.DateUtils
import xyz.wallpanel.pro.utils.DateUtils.SECONDS_VALUE
import xyz.wallpanel.pro.utils.OverlayPermission
import xyz.wallpanel.pro.utils.PhotoFolder
import xyz.wallpanel.pro.utils.RemoteDebugging
import xyz.wallpanel.pro.utils.ScreenUtils
import dagger.android.support.AndroidSupportInjection
import timber.log.Timber
import javax.inject.Inject


class SettingsFragment : BaseSettingsFragment() {

    @Inject
    lateinit var screenUtils: ScreenUtils

    private var defaultCode: String = ""
    private var tempCode: String = ""
    private var confirmCode = false

    private var openOnBootPreference: SwitchPreference? = null
    private var hardwareAcceleration: SwitchPreference? = null
    private var preventSleepPreference: SwitchPreference? = null
    private var browserActivityPreference: SwitchPreference? = null
    private var ignoreSSLErrorsPreference: SwitchPreference? = null
    private var browserHeaderPreference: EditTextPreference? = null
    private var dashboardPreference: EditTextPreference? = null
    private var cameraPreference: Preference? = null
    private var mqttPreference: Preference? = null
    private var httpPreference: Preference? = null
    private var sensorsPreference: Preference? = null
    private var scheduledTasksPreference: Preference? = null
    private var aboutPreference: Preference? = null
    private var brightnessPreference: Preference? = null
    private var clearCachePreference: Preference? = null
    private var overlayPermissionPreference: Preference? = null
    private var browserRefreshPreference: SwitchPreference? = null

    private var clockSaverPreference: SwitchPreference? = null
    private var inactivityPreference: ListPreference? = null
    private var screenBrightness: SwitchPreference? = null
    private var dimPreference: ListPreference? = null
    private var rotationPreference: EditTextPreference? = null
    private var geckoSuspendPreference: EditTextPreference? = null
    private var idleReturnPreference: EditTextPreference? = null
    private var navButtonSizePreference: StringSeekBarPreference? = null
    private var reloadIntervalPreference: EditTextPreference? = null
    private var returnMinutesPreference: EditTextPreference? = null

    private val fullScreenPreference: SwitchPreference by lazy {
        findPreference<SwitchPreference>(PREF_SETTINGS_FULL_SCREEN) as SwitchPreference
    }

    private val settingsTransparentPreference: SwitchPreference by lazy {
        findPreference<SwitchPreference>(PREF_SETTINGS_BUTTON_TRANSPARENT) as SwitchPreference
    }

    private val browserRefreshOnDisconnect: SwitchPreference by lazy {
        findPreference<SwitchPreference>(PREF_SETTINGS_REFRESH_ON_DISCONNECT) as SwitchPreference
    }

    private val settingsDisablePreference: SwitchPreference by lazy {
        findPreference<SwitchPreference>(PREF_SETTINGS_BUTTON_DISABLE) as SwitchPreference
    }

    private val settingsLocationPreference: ListPreference by lazy {
        findPreference<ListPreference>(PREF_SETTINGS_BUTTON_LOCATION) as ListPreference
    }

    private val useDarkThemeSettings: SwitchPreference by lazy {
        findPreference<SwitchPreference>(PREF_SETTINGS_THEME) as SwitchPreference
    }

    private val codePreference: Preference by lazy {
        findPreference<Preference>("button_alarm_code") as Preference
    }

    private val resetHomeApp: Preference by lazy {
        findPreference<Preference>("button_reset_home_app") as Preference
    }

    private val userAgentPreference: EditTextPreference by lazy {
        findPreference<EditTextPreference>(PREF_SETTINGS_USER_AGENT) as EditTextPreference
    }

    private val dimScreensaver: SwitchPreference by lazy {
        findPreference<SwitchPreference>(PREF_SETTINGS_SCREENSAVER_DIM) as SwitchPreference
    }

    private val wallpaperSaverPreference: SwitchPreference by lazy {
        findPreference<SwitchPreference>("settings_wallpaper_screensaver") as SwitchPreference
    }

    private val webScreenSaver: SwitchPreference by lazy {
        findPreference<SwitchPreference>(PREF_SETTINGS_WEB_SCREENSAVER) as SwitchPreference
    }

    private val webScreenSaverUrl: EditTextPreference by lazy {
        findPreference<EditTextPreference>(PREF_SETTINGS_WEB_SCREENSAVER_URL) as EditTextPreference
    }

    // Whether the export being saved carries the passwords, chosen before the file is
    private var exportSecrets = false
    private var importKeepIdentity = true

    private val exportFile = registerForActivityResult(ActivityResultContracts.CreateDocument(SETTINGS_FILE_TYPE)) { uri ->
        uri?.let { writeSettingsFile(it) }
    }

    private val importFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { readSettingsFile(it) }
    }

    private val logFile = registerForActivityResult(ActivityResultContracts.CreateDocument(LOG_FILE_TYPE)) { uri ->
        uri?.let { saveLog(it) }
    }

    private val photoFolderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { setPhotoFolder(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Modern MenuProvider API
        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.menu_dashboard, menu)
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                return when (menuItem.itemId) {
                    R.id.action_help -> {
                        showSupport()
                        true
                    }
                    else -> false
                }
            }
        }, this, Lifecycle.State.RESUMED)
    }

    override fun onAttach(context: Context) {
        AndroidSupportInjection.inject(this)
        super.onAttach(context)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, intent: Intent?) {
        super.onActivityResult(requestCode, resultCode, intent)
        if (requestCode == PERMISSIONS_REQUEST_WRITE_SETTINGS) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (Settings.System.canWrite(requireActivity().applicationContext)) {
                    screenBrightness?.isChecked = true
                    configuration.useScreenBrightness = true
                    Toast.makeText(requireContext(), getString(R.string.toast_screen_brightness_captured), Toast.LENGTH_SHORT).show()
                    screenUtils.setScreenBrightnessLevels()
                } else {
                    denyScreenBrightness()
                }
            }
        }
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.pref_general)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {

        super.onViewCreated(view, savedInstanceState)

        dashboardPreference = findPreference<EditTextPreference>(getString(R.string.key_setting_app_launchurl)) as EditTextPreference
        browserHeaderPreference = findPreference<EditTextPreference>(PREF_SETTINGS_USER_AGENT) as EditTextPreference
        preventSleepPreference = findPreference<SwitchPreference>(getString(R.string.key_setting_app_preventsleep)) as SwitchPreference
        browserActivityPreference = findPreference<SwitchPreference>(getString(R.string.key_setting_app_showactivity)) as SwitchPreference
        openOnBootPreference = findPreference<SwitchPreference>(getString(R.string.key_setting_android_startonboot)) as SwitchPreference
        hardwareAcceleration = findPreference<SwitchPreference>(getString(R.string.key_hadware_accelerated_enabled)) as SwitchPreference
        browserRefreshPreference = findPreference<SwitchPreference>(getString(R.string.key_pref_browser_refresh)) as SwitchPreference
        clockSaverPreference = findPreference<SwitchPreference>(getString(R.string.key_screensaver)) as SwitchPreference
        inactivityPreference = findPreference<ListPreference>(PREF_SCREEN_INACTIVITY_TIME) as ListPreference
        dimPreference = findPreference<ListPreference>(PREF_SCREENSAVER_DIM_VALUE) as ListPreference
        screenBrightness = findPreference<SwitchPreference>(PREF_SCREEN_BRIGHTNESS) as SwitchPreference
        ignoreSSLErrorsPreference = findPreference<SwitchPreference>(getString(R.string.key_setting_ignore_ssl_errors)) as SwitchPreference

        browserRefreshOnDisconnect.isChecked = configuration.browserRefreshDisconnect
        fullScreenPreference.isChecked = configuration.fullScreen
        settingsTransparentPreference.isChecked = configuration.settingsTransparent
        settingsDisablePreference.isChecked = configuration.settingsDisabled
        // Launcher shortcuts arrived in Android 7.1, so before it there is no shortcut to mention
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            settingsDisablePreference.setSummary(R.string.preference_summary_settings_button_disable_shortcut)
            findPreference<Preference>(getString(R.string.key_setting_settings_code_required))
                ?.setSummary(R.string.preference_summary_settings_code_required_shortcut)
        }
        settingsDisablePreference.setOnPreferenceChangeListener { _, newValue ->
            if (newValue == true) {
                confirmDisableSettingsButton()
                false
            } else {
                true
            }
        }
        useDarkThemeSettings.isChecked = configuration.useDarkTheme
        userAgentPreference.text = configuration.browserUserAgent
        dashboardPreference?.text = configuration.appLaunchUrl

        if(configuration.appLaunchUrl.isNotEmpty()) {
            dashboardPreference?.summary = configuration.appLaunchUrl
        }

        val code = configuration.settingsCode.toString()
        if (code.isNotEmpty()) {
            codePreference.summary = toStars(code)
        }

        // TODO deprecate this
        bindPreferenceSummaryToValue(preventSleepPreference!!)
        bindPreferenceSummaryToValue(browserActivityPreference!!)
        bindPreferenceSummaryToValue(openOnBootPreference!!)
        bindPreferenceSummaryToValue(hardwareAcceleration!!)
        bindPreferenceSummaryToValue(browserHeaderPreference!!)
        bindPreferenceSummaryToValue(clockSaverPreference!!)
        bindPreferenceSummaryToValue(ignoreSSLErrorsPreference!!)

        inactivityPreference?.setDefaultValue(configuration.inactivityTime)
        inactivityPreference?.value = configuration.inactivityTime.toString()

        if (configuration.inactivityTime < SECONDS_VALUE) {
            inactivityPreference?.summary = getString(R.string.preference_summary_inactivity_seconds,
                    DateUtils.convertInactivityTime(configuration.inactivityTime))
        } else {
            inactivityPreference?.summary = getString(R.string.preference_summary_inactivity_minutes,
                    DateUtils.convertInactivityTime(configuration.inactivityTime))
        }

        settingsLocationPreference.setDefaultValue(configuration.settingsLocation)
        settingsLocationPreference.value = configuration.settingsLocation.toString()
        settingsLocationPreference.summary = settingsLocationPreference.entry

        dimPreference?.setDefaultValue(configuration.screenSaverDimValue)
        dimPreference?.value = configuration.screenSaverDimValue.toString()
        dimPreference?.summary = getString(R.string.preference_summary_dim_screensaver, configuration.screenSaverDimValue.toString())

        cameraPreference = findPreference("button_key_camera")
        mqttPreference = findPreference("button_key_mqtt")
        httpPreference = findPreference("button_key_http")
        sensorsPreference = findPreference("button_key_sensors")
        scheduledTasksPreference = findPreference("button_key_scheduled_tasks")
        aboutPreference = findPreference("button_key_about")
        brightnessPreference = findPreference("button_key_brightness")
        clearCachePreference = findPreference("button_clear_cache")
        overlayPermissionPreference = findPreference("button_overlay_permission")
        overlayPermissionPreference?.isVisible = OverlayPermission.isNeeded()

        rotationPreference = findPreference("pref_settings_image_rotation")
        rotationPreference?.text = configuration.imageRotation.toString()
        rotationPreference?.summary = getString(R.string.preference_summary_image_rotation, configuration.imageRotation.toString())
        rotationPreference?.setDefaultValue(configuration.imageRotation.toString())

        geckoSuspendPreference = findPreference(getString(R.string.key_use_geckoview_suspend_seconds))
        geckoSuspendPreference?.text = configuration.geckoViewSuspendSeconds.toString()
        geckoSuspendPreference?.summary = getString(R.string.summary_use_geckoview_suspend_seconds, configuration.geckoViewSuspendSeconds.toString())
        geckoSuspendPreference?.setDefaultValue(configuration.geckoViewSuspendSeconds.toString())

        idleReturnPreference = findPreference(getString(R.string.key_setting_browser_idle_return))
        idleReturnPreference?.text = configuration.browserIdleReturnMinutes.toString()
        idleReturnPreference?.summary = getString(R.string.summary_setting_browser_idle_return, configuration.browserIdleReturnMinutes.toString())
        navButtonSizePreference = findPreference(getString(R.string.key_setting_browser_nav_button_size))
        navButtonSizePreference?.value = configuration.browserNavButtonSizeDp
        navButtonSizePreference?.min = Configuration.NAV_BUTTON_SIZE_MIN_DP
        navButtonSizePreference?.max = Configuration.NAV_BUTTON_SIZE_MAX_DP
        navButtonSizePreference?.showSeekBarValue = true
        navButtonSizePreference?.updatesContinuously = true
        navButtonSizePreference?.summary = getString(R.string.summary_setting_browser_nav_button_size, configuration.browserNavButtonSizeDp.toString())
        navButtonSizePreference?.setOnPreferenceChangeListener { preference, newValue ->
            preference.summary = getString(R.string.summary_setting_browser_nav_button_size, newValue.toString())
            true
        }
        reloadIntervalPreference = findPreference(getString(R.string.key_setting_browser_reload_interval))
        reloadIntervalPreference?.text = configuration.browserReloadIntervalMinutes.toString()
        reloadIntervalPreference?.summary = getString(R.string.summary_setting_browser_reload_interval, configuration.browserReloadIntervalMinutes.toString())
        returnMinutesPreference = findPreference(getString(R.string.key_setting_app_return_minutes))
        returnMinutesPreference?.text = configuration.appReturnMinutes.toString()
        returnMinutesPreference?.summary = getString(R.string.summary_setting_app_return_minutes, configuration.appReturnMinutes.toString())
        listOf(R.string.key_setting_speech_ha_token, R.string.key_setting_browser_login_password).forEach { key ->
            findPreference<EditTextPreference>(getString(key))?.setOnBindEditTextListener { editText ->
                editText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
        }
        updateSpeechSummaries()
        updateLoginSummaries()

        // Setup additional screensaver options
        webScreenSaver.isChecked = configuration.webScreenSaver
        dimScreensaver.isChecked = configuration.hasDimScreenSaver
        wallpaperSaverPreference.isChecked = configuration.hasScreenSaverWallpaper

        if( wallpaperSaverPreference.isChecked) {
            setWallPaperScreensaver(true)
        } else if (webScreenSaver.isChecked) {
            setWebScreensaver(true)
        }

        showPhotoFolder()

        val webScreensaverUrlValue = configuration.webScreenSaverUrl
        if(webScreensaverUrlValue.isNotEmpty()) {
            webScreenSaverUrl.text = webScreensaverUrlValue
        }

        try {
            cameraPreference?.onPreferenceClickListener = Preference.OnPreferenceClickListener { preference ->
                view.let { Navigation.findNavController(it).navigate(R.id.camera_action) }
                false
            }
            mqttPreference?.onPreferenceClickListener = Preference.OnPreferenceClickListener { preference ->
                view.let { Navigation.findNavController(it).navigate(R.id.mqtt_action) }
                false
            }
            httpPreference?.onPreferenceClickListener = Preference.OnPreferenceClickListener { preference ->
                view.let { Navigation.findNavController(it).navigate(R.id.http_action) }
                false
            }
            sensorsPreference?.onPreferenceClickListener = Preference.OnPreferenceClickListener { preference ->
                view.let { Navigation.findNavController(it).navigate(R.id.sensors_action) }
                false
            }
            scheduledTasksPreference?.onPreferenceClickListener = Preference.OnPreferenceClickListener { preference ->
                view.let { Navigation.findNavController(it).navigate(R.id.scheduled_tasks_action) }
                false
            }
            codePreference.onPreferenceClickListener = Preference.OnPreferenceClickListener {
                showCodeDialog()
                true
            }
            resetHomeApp.onPreferenceClickListener = Preference.OnPreferenceClickListener {
                resetHomeApp()
                true
            }
            aboutPreference?.onPreferenceClickListener = Preference.OnPreferenceClickListener { preference ->
                view.let { Navigation.findNavController(it).navigate(R.id.about_action) }
                false
            }

            brightnessPreference?.onPreferenceClickListener = Preference.OnPreferenceClickListener { preference ->
                screenUtils.setScreenBrightnessLevels()
                Toast.makeText(requireContext(), getString(R.string.toast_screen_brightness_captured), Toast.LENGTH_SHORT).show()
                false
            }
            
            clearCachePreference?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
                clearBrowserCache()
                true
            }

            overlayPermissionPreference?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
                OverlayPermission.openSettings(requireContext())
                true
            }

            findPreference<Preference>(PREF_DEVICE_ADMIN)?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
                onDeviceAdminClicked()
                true
            }

            findPreference<Preference>(PREF_SCREENSAVER_PHOTO_FOLDER)?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
                onPhotoFolderClicked()
                true
            }

            findPreference<Preference>("button_exit")?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
                confirmExit()
                true
            }

            findPreference<Preference>("button_settings_export")?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
                confirmExport()
                true
            }

            findPreference<Preference>("button_settings_import")?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
                confirmImport()
                true
            }

            findPreference<Preference>("button_share_log")?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
                confirmShareLog()
                true
            }
        }  catch (e: IllegalArgumentException) {
            // Add debug if required
            // Timber.d(e.message)
        }
    }

    override fun onResume() {
        super.onResume()
        // Device admin is granted on a system screen, and device owner over adb
        updateLockdownSummaries()
        // The permission is granted on a system screen, so it is read again on the way back.
        overlayPermissionPreference?.summary = getString(
            if (OverlayPermission.isGranted(requireContext())) {
                R.string.pref_overlay_permission_granted
            } else {
                R.string.pref_overlay_permission_denied
            }
        )
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        when (key) {
            PREF_SCREEN_BRIGHTNESS -> {
                val useBright = screenBrightness?.isChecked
                if (useBright != null) {
                    configuration.useScreenBrightness = useBright
                    if (useBright) {
                        checkWriteSettings()
                    } else {
                        screenUtils.restoreDeviceBrightnessControl()
                    }
                }
            }
            PREF_SCREEN_INACTIVITY_TIME -> {
                val inactivity = inactivityPreference?.value?.toLongOrNull()
                if (inactivity != null) {
                    configuration.inactivityTime = inactivity
                    if (inactivity < SECONDS_VALUE) {
                        inactivityPreference?.summary = getString(R.string.preference_summary_inactivity_seconds, DateUtils.convertInactivityTime(inactivity))
                    } else {
                        inactivityPreference?.summary = getString(R.string.preference_summary_inactivity_minutes, DateUtils.convertInactivityTime(inactivity))
                    }
                }
            }
            PREF_SCREENSAVER_DIM_VALUE -> {
                val dim = dimPreference?.value?.toIntOrNull()
                if (dim != null) {
                    configuration.screenSaverDimValue = dim
                    screenUtils.setScreenBrightnessLevels()
                    dimPreference?.summary = getString(R.string.preference_summary_dim_screensaver, dim.toString())
                } else {
                    Toast.makeText(requireContext(), getString(R.string.toast_error_face_size), Toast.LENGTH_SHORT).show()
                }
            }
            getString(R.string.key_setting_browser_remote_debugging) -> {
                val enabled = configuration.browserRemoteDebugging
                RemoteDebugging.apply(enabled)
                if (enabled) {
                    val message = if (configuration.useGeckoView) {
                        R.string.toast_remote_debugging_on_gecko
                    } else {
                        R.string.toast_remote_debugging_on
                    }
                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                }
            }
            PREF_SETTINGS_FULL_SCREEN -> {
                configuration.fullScreen = fullScreenPreference.isChecked
            }
            PREF_SETTINGS_BUTTON_TRANSPARENT -> {
                configuration.settingsTransparent = settingsTransparentPreference.isChecked
            }
            PREF_SETTINGS_BUTTON_DISABLE -> {
                configuration.settingsDisabled = settingsDisablePreference.isChecked
            }
            PREF_SETTINGS_THEME -> {
                configuration.useDarkTheme = useDarkThemeSettings.isChecked
                if (configuration.useDarkTheme) {
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
                    requireActivity().recreate()
                } else {
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
                    requireActivity().recreate()
                }
            }
            PREF_SETTINGS_BUTTON_LOCATION -> {
                val value = settingsLocationPreference.value?.toIntOrNull()
                if (value != null) {
                    configuration.settingsLocation = value
                    settingsLocationPreference.summary = settingsLocationPreference.entry
                }
            }
            PREF_SETTINGS_USER_AGENT -> {
                val value = userAgentPreference.text.orEmpty()
                configuration.browserUserAgent = value
                userAgentPreference.summary = value
            }
            getString(R.string.key_setting_app_launchurl) -> {
                val value = dashboardPreference?.text.orEmpty()
                if (value.isNotEmpty()) {
                    configuration.appLaunchUrl = value
                    dashboardPreference?.summary = value
                }
                updateLoginSummaries()
            }
            PREF_SETTINGS_WEB_SCREENSAVER_URL -> {
                val value = webScreenSaverUrl.text.orEmpty()
                if (value.isNotEmpty()) {
                    configuration.webScreenSaverUrl = value
                    webScreenSaverUrl.summary = value
                }
            }
            "settings_wallpaper_screensaver" -> {
                val value = wallpaperSaverPreference.isChecked
                configuration.hasScreenSaverWallpaper = value
                setWallPaperScreensaver(value)
            }
            PREF_SETTINGS_REFRESH_ON_DISCONNECT -> {
                val value = browserRefreshOnDisconnect.isChecked
                configuration.browserRefreshDisconnect = value
            }
            PREF_SETTINGS_WEB_SCREENSAVER -> {
                val value = webScreenSaver.isChecked
                configuration.webScreenSaver = value
                setWebScreensaver(value)
            }
            PREF_SETTINGS_SCREENSAVER_DIM -> {
                val value = dimScreensaver.isChecked
                configuration.hasDimScreenSaver = value
                if(value) {
                    setWallPaperScreensaver(false)
                    setWebScreensaver(false)
                }
            }

            "pref_settings_image_rotation" -> {
                rotationPreference?.text?.let {
                    val rotation = it.toIntOrNull()
                    if (rotation != null) {
                        configuration.imageRotation = rotation
                        rotationPreference?.summary = getString(R.string.preference_summary_image_rotation, rotation.toString())
                    } else {
                        Toast.makeText(requireContext(), getString(R.string.toast_error_bad_decimal), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            getString(R.string.key_setting_browser_idle_return) -> {
                val minutes = idleReturnPreference?.text?.trim()?.toIntOrNull()
                if (minutes != null && minutes >= 0) {
                    idleReturnPreference?.summary = getString(R.string.summary_setting_browser_idle_return, minutes.toString())
                } else {
                    Toast.makeText(requireContext(), getString(R.string.toast_error_bad_decimal), Toast.LENGTH_SHORT).show()
                }
            }
            getString(R.string.key_setting_app_return_minutes) -> {
                val minutes = returnMinutesPreference?.text?.trim()?.toIntOrNull()
                if (minutes != null && minutes >= 0) {
                    returnMinutesPreference?.summary = getString(R.string.summary_setting_app_return_minutes, minutes.toString())
                } else {
                    Toast.makeText(requireContext(), getString(R.string.toast_error_bad_decimal), Toast.LENGTH_SHORT).show()
                }
            }
            getString(R.string.key_setting_speech_ha_url),
            getString(R.string.key_setting_speech_ha_token),
            getString(R.string.key_setting_speech_ha_engine),
            getString(R.string.key_setting_speech_ha_language),
            getString(R.string.key_setting_voice_pipeline) -> updateSpeechSummaries()
            getString(R.string.key_setting_browser_login_username),
            getString(R.string.key_setting_browser_login_password) -> updateLoginSummaries()
            getString(R.string.key_setting_app_lockdown_apps) -> updateLockdownSummaries()
            getString(R.string.key_setting_browser_reload_interval) -> {
                val minutes = reloadIntervalPreference?.text?.trim()?.toIntOrNull()
                if (minutes != null && minutes >= 0) {
                    reloadIntervalPreference?.summary = getString(R.string.summary_setting_browser_reload_interval, minutes.toString())
                } else {
                    Toast.makeText(requireContext(), getString(R.string.toast_error_bad_decimal), Toast.LENGTH_SHORT).show()
                }
            }
            getString(R.string.key_use_geckoview_suspend_seconds) -> {
                geckoSuspendPreference?.text?.let {
                    val seconds = it.toIntOrNull()
                    if (seconds != null && seconds >= 0) {
                        geckoSuspendPreference?.summary = getString(R.string.summary_use_geckoview_suspend_seconds, seconds.toString())
                    } else {
                        Toast.makeText(requireContext(), getString(R.string.toast_error_bad_decimal), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    /** Shows what each speech field holds, or what an empty one falls back to. The token stays hidden. */
    private fun updateSpeechSummaries() {
        findPreference<Preference>(getString(R.string.key_setting_speech_ha_url))?.summary =
            configuration.speechHaUrl.ifEmpty {
                getString(R.string.summary_setting_speech_ha_url_default,
                    HomeAssistantSpeech.baseUrl("", configuration.appLaunchUrl).orEmpty())
            }
        findPreference<Preference>(getString(R.string.key_setting_speech_ha_token))?.setSummary(
            if (configuration.speechHaToken.isEmpty()) R.string.summary_setting_speech_ha_token_off
            else R.string.summary_setting_speech_ha_token_on
        )
        findPreference<Preference>(getString(R.string.key_setting_speech_ha_engine))?.summary =
            configuration.speechHaEngine.ifEmpty { getString(R.string.summary_setting_speech_ha_engine_default) }
        findPreference<Preference>(getString(R.string.key_setting_speech_ha_language))?.summary =
            configuration.speechHaLanguage.ifEmpty { getString(R.string.summary_setting_speech_ha_language_default) }
        findPreference<Preference>(getString(R.string.key_setting_voice_pipeline))?.summary =
            configuration.voicePipeline.ifEmpty { getString(R.string.summary_setting_voice_pipeline_default) }
    }

    /** What lockdown does on this device, which depends on whether WallPanel is its owner. */
    private fun updateLockdownSummaries() {
        val context = context ?: return
        val owner = Lockdown.isDeviceOwner(context)
        findPreference<Preference>(getString(R.string.key_setting_app_lockdown))?.setSummary(
            if (owner) R.string.summary_setting_app_lockdown_owner else R.string.summary_setting_app_lockdown
        )
        val apps = Lockdown.parseApps(configuration.appLockdownApps)
        findPreference<Preference>(getString(R.string.key_setting_app_lockdown_apps))?.summary =
            if (apps.isEmpty()) getString(R.string.summary_setting_app_lockdown_apps_off)
            else getString(R.string.summary_setting_app_lockdown_apps_on, apps.joinToString(", "))
        val component = Lockdown.admin(context).flattenToShortString()
        findPreference<Preference>(PREF_DEVICE_ADMIN)?.summary = when {
            owner -> getString(R.string.summary_device_admin_owner)
            Lockdown.isAdminActive(context) -> getString(R.string.summary_device_admin_on, component)
            else -> getString(R.string.summary_device_admin_off, component)
        }
    }

    /**
     * Asks Android to make WallPanel a device admin, or gives that up, or the device owner
     * along with it. Device owner can only be given over adb, so it is not offered here.
     */
    private fun onDeviceAdminClicked() {
        val context = requireContext()
        if (!Lockdown.isAdminActive(context)) {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, Lockdown.admin(context))
                .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, getString(R.string.device_admin_explanation))
            try {
                startActivity(intent)
            } catch (e: Exception) {
                Timber.w(e, "No screen to add a device admin")
                Toast.makeText(context, R.string.toast_device_admin_failed, Toast.LENGTH_SHORT).show()
            }
            return
        }
        val owner = Lockdown.isDeviceOwner(context)
        AlertDialog.Builder(context)
            .setTitle(if (owner) R.string.dialog_device_owner_remove_title else R.string.dialog_device_admin_remove_title)
            .setMessage(if (owner) R.string.dialog_device_owner_remove_message else R.string.dialog_device_admin_remove_message)
            .setPositiveButton(R.string.button_remove) { _, _ ->
                // The full lock would otherwise outlive the owner that allowed it. A screen
                // pin is no business of the device admin's and stays.
                if (owner) {
                    activity?.let { Lockdown.release(it) }
                }
                if (!Lockdown.removeAdmin(context)) {
                    Toast.makeText(context, R.string.toast_device_admin_failed, Toast.LENGTH_SHORT).show()
                }
                // Android lets go of a device admin a moment after it is asked to
                view?.postDelayed({ updateLockdownSummaries() }, ADMIN_REMOVAL_MS)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /** The username, with the servers it is given to. The password stays hidden. */
    private fun updateLoginSummaries() {
        val username = configuration.browserLoginUsername
        findPreference<Preference>(getString(R.string.key_setting_browser_login_username))?.summary =
            if (username.isEmpty()) {
                getString(R.string.summary_setting_browser_login_username_off)
            } else {
                getString(
                    R.string.summary_setting_browser_login_username_on, username,
                    DashboardLogin.hostsOf(configuration.appLaunchUrl).sorted().joinToString(", ")
                )
            }
        findPreference<Preference>(getString(R.string.key_setting_browser_login_password))?.setSummary(
            if (configuration.browserLoginPassword.isEmpty()) R.string.summary_setting_browser_login_password_off
            else R.string.summary_setting_browser_login_password_on
        )
    }

    private fun confirmExport() {
        val secrets = CheckBox(requireContext()).apply {
            setText(R.string.settings_export_secrets)
            isChecked = false
        }
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.title_settings_export)
            .setView(dialogContent(secrets))
            .setPositiveButton(R.string.button_export) { _, _ ->
                exportSecrets = secrets.isChecked
                try {
                    exportFile.launch(SETTINGS_FILE_NAME)
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(requireContext(), R.string.toast_no_file_picker, Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun writeSettingsFile(uri: Uri) {
        val context = requireContext()
        try {
            val json = SettingsBackup.forApp(context).export(configuration.allSettings(), exportSecrets, BuildConfig.VERSION_NAME)
            val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw java.io.IOException("No stream for $uri")
            stream.use { it.write(json.toString(2).toByteArray(Charsets.UTF_8)) }
            Toast.makeText(context, R.string.toast_settings_exported, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Timber.e(e, "Could not export the settings")
            Toast.makeText(context, R.string.toast_settings_export_failed, Toast.LENGTH_LONG).show()
        }
    }

    private fun confirmImport() {
        val keepIdentity = CheckBox(requireContext()).apply {
            setText(R.string.settings_import_keep_identity)
            isChecked = true
        }
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.title_settings_import)
            .setMessage(R.string.settings_import_message)
            .setView(dialogContent(keepIdentity))
            .setPositiveButton(R.string.button_import) { _, _ ->
                importKeepIdentity = keepIdentity.isChecked
                try {
                    // Some document providers label JSON as plain text or as nothing in particular
                    importFile.launch(arrayOf(SETTINGS_FILE_TYPE, "text/plain", "application/octet-stream"))
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(requireContext(), R.string.toast_no_file_picker, Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /**
     * Writes the file's settings and restarts, which is what makes every part of the
     * application, the service and the browser included, read them again.
     */
    private fun readSettingsFile(uri: Uri) {
        val context = requireContext()
        val values = try {
            val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                // A settings file is a few kilobytes; anything far bigger is not one
                String(stream.readBytes(), Charsets.UTF_8).also {
                    require(it.length <= MAX_SETTINGS_FILE_CHARS) { "Too big for a settings file" }
                }
            } ?: throw java.io.IOException("No stream for $uri")
            SettingsBackup.forApp(context).read(JSONObject(text), importKeepIdentity)
        } catch (e: Exception) {
            Timber.w(e, "Could not import the settings from $uri")
            Toast.makeText(context, R.string.toast_settings_import_failed, Toast.LENGTH_LONG).show()
            return
        }
        // The changes are not this screen's to react to one by one: everything starts again
        val preferences = preferenceScreen.sharedPreferences
        preferences?.unregisterOnSharedPreferenceChangeListener(this)
        val skipped = configuration.importSettings(values)
        if (skipped == null) {
            preferences?.registerOnSharedPreferenceChangeListener(this)
            Toast.makeText(context, R.string.toast_settings_import_write_failed, Toast.LENGTH_LONG).show()
            return
        }
        Timber.i("Imported the settings, left out ${skipped.size}, restarting")
        val message = if (skipped.isEmpty()) {
            getString(R.string.toast_settings_imported)
        } else {
            resources.getQuantityString(R.plurals.toast_settings_imported_skipped, skipped.size, skipped.size)
        }
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        AppRestartHelper.restartApplication(context.applicationContext, RESTART_AFTER_IMPORT_MS)
    }

    private fun confirmShareLog() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.title_share_log)
            .setMessage(R.string.message_share_log)
            .setPositiveButton(R.string.button_share_log) { _, _ -> shareLog() }
            .setNeutralButton(R.string.button_save_log) { _, _ ->
                try {
                    logFile.launch(DiagnosticLog.fileName())
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(requireContext(), R.string.toast_no_file_picker, Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun shareLog() {
        val activity = requireActivity()
        DiagnosticLog.inBackground {
            val file = try {
                DiagnosticLog.writeShareFile()
            } catch (e: Exception) {
                Timber.e(e, "Could not write the log to share")
                null
            }
            activity.runOnUiThread {
                if (file == null) {
                    Toast.makeText(activity, R.string.toast_log_failed, Toast.LENGTH_LONG).show()
                } else if (!activity.isFinishing) {
                    sendLogFile(activity, file)
                }
            }
        }
    }

    private fun sendLogFile(activity: Activity, file: File) {
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}$LOG_PROVIDER_SUFFIX", file)
        val intent = ShareCompat.IntentBuilder(activity)
            .setType(LOG_FILE_TYPE)
            .setStream(uri)
            .setSubject(file.name)
            .setChooserTitle(R.string.title_share_log)
            .createChooserIntent()
        try {
            activity.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(activity, R.string.toast_log_no_app, Toast.LENGTH_LONG).show()
        }
    }

    private fun saveLog(uri: Uri) {
        val context = requireContext().applicationContext
        DiagnosticLog.inBackground {
            val saved = try {
                val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw java.io.IOException("No stream for $uri")
                stream.use { DiagnosticLog.writeReport(it) }
                true
            } catch (e: Exception) {
                Timber.e(e, "Could not save the log")
                false
            }
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, if (saved) R.string.toast_log_saved else R.string.toast_log_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun dialogContent(view: View): View {
        val padding = (20 * resources.displayMetrics.density).toInt()
        return android.widget.FrameLayout(requireContext()).apply {
            setPadding(padding, padding / 2, padding, 0)
            addView(view)
        }
    }

    private fun showPhotoFolder() {
        val folder = configuration.screenSaverPhotoFolder
        findPreference<Preference>(PREF_SCREENSAVER_PHOTO_FOLDER)?.summary = if (folder.isEmpty()) {
            getString(R.string.summary_screensaver_photo_folder_none)
        } else {
            try {
                PhotoFolder.displayName(DocumentsContract.getTreeDocumentId(Uri.parse(folder)))
            } catch (e: IllegalArgumentException) {
                folder
            }
        }
    }

    private fun onPhotoFolderClicked() {
        if (configuration.screenSaverPhotoFolder.isEmpty()) {
            pickPhotoFolder()
            return
        }
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.title_screensaver_photo_folder)
            .setPositiveButton(R.string.button_screensaver_photo_folder_change) { _, _ -> pickPhotoFolder() }
            .setNeutralButton(R.string.button_screensaver_photo_folder_clear) { _, _ -> setPhotoFolder(null) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun pickPhotoFolder() {
        try {
            photoFolderPicker.launch(null)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(requireContext(), R.string.toast_no_file_picker, Toast.LENGTH_LONG).show()
        }
    }

    // Android keeps a limited number of folder grants for an application, so the old one goes
    private fun setPhotoFolder(folder: Uri?) {
        val resolver = requireContext().contentResolver
        val previous = configuration.screenSaverPhotoFolder
        try {
            folder?.let { resolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        } catch (e: SecurityException) {
            Timber.w(e, "Could not keep access to the photo folder")
            Toast.makeText(requireContext(), R.string.toast_screensaver_photo_folder_failed, Toast.LENGTH_LONG).show()
            return
        }
        try {
            if (previous.isNotEmpty() && previous != folder?.toString()) {
                resolver.releasePersistableUriPermission(Uri.parse(previous), Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (e: SecurityException) {
            Timber.w(e, "The previous photo folder had no grant to release")
        }
        configuration.screenSaverPhotoFolder = folder?.toString().orEmpty()
        showPhotoFolder()
    }

    private fun setWebScreensaver(value: Boolean) {
        configuration.webScreenSaver = value
        webScreenSaver.isChecked = value
        if(value) {
            configuration.hasScreenSaverWallpaper = false
            wallpaperSaverPreference.isChecked = false
            setDimScreensaver(false)
        }
    }

    private fun setWallPaperScreensaver(value: Boolean) {
        configuration.hasScreenSaverWallpaper = value
        wallpaperSaverPreference.isChecked = value
        if(value) {
            configuration.webScreenSaver = false
            webScreenSaver.isChecked = false
            setDimScreensaver(false)
        }
    }

    private fun setDimScreensaver(value: Boolean) {
        configuration.hasDimScreenSaver = value
        dimScreensaver.isChecked = value
    }


    /**
     * Runs when the user switches screen brightness control on. Writing the system
     * brightness needs a permission that is granted from a system settings screen rather
     * than a runtime dialog, so the only moment worth asking is this one -- somebody is
     * holding the device and just asked for the feature.
     *
     * The prompt is not suppressed after the first refusal. It used to be, and because the
     * flag was set before the user had answered, cancelling once left the setting switched
     * on, the permission missing, and no way to be asked again short of clearing app data.
     */
    private fun checkWriteSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || screenUtils.canWriteScreenSetting()) {
            screenUtils.setScreenBrightnessLevels()
            Toast.makeText(requireContext(), getString(R.string.toast_screen_brightness_captured), Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(requireActivity())
                .setMessage(getString(R.string.dialog_write_permissions_description))
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    launchWriteSettings()
                }
                .setNegativeButton(android.R.string.cancel) { _, _ ->
                    // The setting can't work without the permission, so leaving it switched
                    // on would just be a control that quietly does nothing.
                    denyScreenBrightness()
                }
                .setOnCancelListener { denyScreenBrightness() }
                .show()
    }

    private fun denyScreenBrightness() {
        Toast.makeText(requireActivity(), getString(R.string.toast_write_permissions_denied), Toast.LENGTH_LONG).show()
        configuration.useScreenBrightness = false
        screenBrightness?.isChecked = false
    }

    @RequiresApi(Build.VERSION_CODES.M)
    private fun launchWriteSettings() {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${requireActivity().applicationContext.packageName}"))
        startActivityForResult(intent, 200)
    }

    private fun showCodeDialog() {
        defaultCode = configuration.settingsCode
        if (activity != null && isAdded) {
            dialogUtils.showCodeDialog(requireActivity(), confirmCode, object : SettingsCodeView.ViewListener {
                override fun onComplete(code: String) {
                    if (code == defaultCode) {
                        confirmCode = false
                        dialogUtils.clearDialogs()
                        Toast.makeText(activity, R.string.toast_code_match, Toast.LENGTH_LONG).show()
                    } else if (!confirmCode) {
                        tempCode = code
                        confirmCode = true
                        dialogUtils.clearDialogs()
                        if (activity != null && isAdded) {
                            showCodeDialog()
                        }
                    } else if (code == tempCode) {
                        configuration.isFirstTime = false;
                        configuration.settingsCode = tempCode
                        tempCode = ""
                        confirmCode = false
                        dialogUtils.clearDialogs()
                        Toast.makeText(activity, R.string.toast_code_changed, Toast.LENGTH_LONG).show()
                    } else {
                        tempCode = ""
                        confirmCode = false
                        dialogUtils.clearDialogs()
                        Toast.makeText(activity, R.string.toast_code_not_match, Toast.LENGTH_LONG).show()
                    }
                }
                override fun onError() {}
                override fun onCancel() {
                    confirmCode = false
                    dialogUtils.clearDialogs()
                    Toast.makeText(activity, R.string.toast_code_unchanged, Toast.LENGTH_SHORT).show()
                }
            }, DialogInterface.OnCancelListener {
                confirmCode = false
                Toast.makeText(activity, R.string.toast_code_unchanged, Toast.LENGTH_SHORT).show()
            })
        }
    }

    private fun toStars(textToStars: String?): String {
        var text = textToStars
        val sb = StringBuilder()
        for (i in text.orEmpty().indices) {
            sb.append('*')
        }
        text = sb.toString()
        return text
    }

    private fun resetHomeApp() {
        val pm: PackageManager = requireActivity().packageManager
        pm.clearPackagePreferredActivities(requireActivity().packageName)
        requireActivity().recreate()
    }
    
    private fun clearBrowserCache() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.pref_clear_cache_title)
            .setMessage(R.string.pref_clear_cache_confirm)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                try {
                    if (configuration.useGeckoView) {
                        // Through Gecko itself: its cache lives under the application's cache
                        // directory, and deleting that under a running Gecko leaves it without one.
                        GeckoViewWrapper.initializeRuntime(
                            requireContext(), configuration.testZoomLevel, configuration.useDarkTheme,
                            RemoteDebugging.isEnabled(configuration.browserRemoteDebugging)
                        )
                        GeckoViewWrapper.clearRuntimeCaches()
                    } else {
                        android.webkit.WebView(requireContext()).apply {
                            clearCache(true)
                            clearHistory()
                            clearFormData()
                            // Left alive it would share the renderer's fate with no client to
                            // handle its death, and take the application down with it
                            destroy()
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            android.webkit.CookieManager.getInstance().removeAllCookies(null)
                            android.webkit.CookieManager.getInstance().flush()
                        }
                    }
                    // The dashboard loads again on the way back from the settings screen
                    configuration.requestBrowserReload()

                    Toast.makeText(requireContext(), R.string.toast_cache_cleared, Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Timber.e(e, "Error clearing cache")
                    Toast.makeText(requireContext(), "Error clearing cache: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /**
     * Leaving stops everything that lets the device be reached remotely, so it is confirmed
     * first. The settings code was already asked for on the way in.
     */
    private fun confirmExit() {
        val message = if (AppExit.isDefaultHome(requireContext())) {
            R.string.dialog_exit_message_home
        } else {
            R.string.dialog_exit_message
        }
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.dialog_exit_title)
            .setMessage(message)
            .setPositiveButton(R.string.button_exit) { _, _ ->
                activity?.let { AppExit.exit(it, it) }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /**
     * Hiding the button leaves nothing to tap on the dashboard, so it is confirmed first,
     * with the ways that are left to open the settings.
     */
    private fun confirmDisableSettingsButton() {
        val message = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            R.string.dialog_settings_button_disable_message_shortcut
        } else {
            R.string.dialog_settings_button_disable_message
        }
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.dialog_settings_button_disable_title)
            .setMessage(message)
            .setPositiveButton(R.string.button_settings_button_disable) { _, _ ->
                settingsDisablePreference.isChecked = true
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    companion object {
        const val PREF_SCREEN_INACTIVITY_TIME = "pref_screensaver_inactivity_time"
        const val PREF_SETTINGS_FULL_SCREEN = "pref_settings_fullscreen"
        const val PREF_SETTINGS_BUTTON_TRANSPARENT = "pref_settings_button_transparent"
        const val PREF_SETTINGS_REFRESH_ON_DISCONNECT = "pref_settings_refresh_on_disconnect"
        const val PREF_SETTINGS_BUTTON_DISABLE = "pref_settings_button_disable"
        const val PREF_SETTINGS_BUTTON_LOCATION = "pref_settings_button_location"
        const val PREF_SETTINGS_THEME = "pref_dark_theme"
        const val PREF_SETTINGS_USER_AGENT = "pref_settings_user_agent"
        const val PREF_SETTINGS_SCREENSAVER_DIM = "settings_screensaver_dim"
        const val PREF_SETTINGS_WEB_SCREENSAVER = "settings_screensaver_web"
        const val PREF_SCREENSAVER_PHOTO_FOLDER = "settings_screensaver_photo_folder"
        const val PREF_SETTINGS_WEB_SCREENSAVER_URL = "settings_screensaver_web_url"
        private const val PREF_DEVICE_ADMIN = "button_device_admin"
        private const val ADMIN_REMOVAL_MS = 1_000L
        private const val LOG_FILE_TYPE = "text/plain"
        private const val LOG_PROVIDER_SUFFIX = ".logs"
        private const val SETTINGS_FILE_TYPE = "application/json"
        private const val SETTINGS_FILE_NAME = "wallpanel-settings.json"
        private const val MAX_SETTINGS_FILE_CHARS = 1_000_000
        private const val RESTART_AFTER_IMPORT_MS = 1_500L
    }
}
