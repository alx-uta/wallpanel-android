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

package xyz.wallpanel.pro.persistence

import android.content.Context
import android.content.SharedPreferences
import timber.log.Timber
import xyz.wallpanel.pro.R
import xyz.wallpanel.pro.modules.CameraProfile
import xyz.wallpanel.pro.modules.CameraResolution
import xyz.wallpanel.pro.network.DiscoveryCatalog
import org.xmlpull.v1.XmlPullParser
import javax.inject.Inject

class Configuration @Inject
constructor(private val context: Context, private val sharedPreferences: SharedPreferences) {

    // APP
    var isFirstTime: Boolean
        get() = this.sharedPreferences.getBoolean(PREF_FIRST_TIME, true)
        set(value) = this.sharedPreferences.edit().putBoolean(PREF_FIRST_TIME, value).apply()

    var appPreventSleep: Boolean
        get() = getBoolPref(R.string.key_setting_app_preventsleep,
                R.string.default_setting_app_preventsleep)
        set(value) {
            sharedPreferences.edit().putBoolean(context.getString(R.string.key_setting_app_preventsleep), value).apply()
        }

    /**
     * Minutes another app may stay in front before WallPanel brings itself back. 0 is off.
     */
    val appReturnMinutes: Int
        get() = getIntPref(R.string.key_setting_app_return_minutes, R.string.default_setting_app_return_minutes)
            .coerceAtLeast(0)

    // TODO we have to migrate this due to an error when entering codes with leading 0 value
    var settingsCode: String
        get() {
            val prev = this.sharedPreferences.getInt(PREF_SETTINGS_CODE, 0)
            val cur = this.sharedPreferences.getString(PREF_SETTINGS_CODE_STRING, "1234").orEmpty()
            return if(prev > 0) {
                val preStr = String.format("%04d", prev) // pad to 4 with 0's leading
                this.sharedPreferences.edit().putInt(PREF_SETTINGS_CODE, 0).apply()
                this.sharedPreferences.edit().putString(PREF_SETTINGS_CODE_STRING, preStr).apply()
                prev.toString()
            } else {
                cur
            }
        }
        set(value) = this.sharedPreferences.edit().putString(PREF_SETTINGS_CODE_STRING, value).apply()

    val settingsCodeRequired: Boolean
        get() = getBoolPref(
            R.string.key_setting_settings_code_required,
            R.string.default_setting_settings_code_required
        )

    var fullScreen: Boolean
        get() = this.sharedPreferences.getBoolean(PREF_FULL_SCREEN, true)
        set(value) = this.sharedPreferences.edit().putBoolean(PREF_FULL_SCREEN, value).apply()

    var useDarkTheme: Boolean
        get() = this.sharedPreferences.getBoolean(PREF_DARK_THEME, false)
        set(value) = this.sharedPreferences.edit().putBoolean(PREF_DARK_THEME, value).apply()

    var settingsTransparent: Boolean
        get() = this.sharedPreferences.getBoolean(PREF_SETTINGS_TRANSPARENT, false)
        set(value) = this.sharedPreferences.edit().putBoolean(PREF_SETTINGS_TRANSPARENT, value).apply()

    var settingsDisabled: Boolean
        get() = this.sharedPreferences.getBoolean(PREF_SETTINGS_DISABLE, false)
        set(value) = this.sharedPreferences.edit().putBoolean(PREF_SETTINGS_DISABLE, value).apply()

    var cameraPermissionsShown: Boolean
        get() = sharedPreferences.getBoolean(PREF_CAMERA_PERMISSIONS, false)
        set(value) {
            sharedPreferences.edit().putBoolean(PREF_CAMERA_PERMISSIONS, value).apply()
        }

    var shellPermissionsShown: Boolean
        get() = sharedPreferences.getBoolean(PREF_SHELL_PERMISSIONS, false)
        set(value) {
            sharedPreferences.edit().putBoolean(PREF_SHELL_PERMISSIONS, value).apply()
        }

    var notificationPermissionsShown: Boolean
        get() = sharedPreferences.getBoolean(PREF_NOTIFICATION_PERMISSIONS, false)
        set(value) {
            sharedPreferences.edit().putBoolean(PREF_NOTIFICATION_PERMISSIONS, value).apply()
        }

    var overlayPermissionShown: Boolean
        get() = sharedPreferences.getBoolean(PREF_OVERLAY_PERMISSION, false)
        set(value) {
            sharedPreferences.edit().putBoolean(PREF_OVERLAY_PERMISSION, value).apply()
        }

    var cameraRotate: Float
        get() = this.sharedPreferences.getString(PREF_CAMERA_ROTATE, "0f")?.trim()?.toFloatOrNull() ?: 0f
        set(value) = this.sharedPreferences.edit().putString(PREF_CAMERA_ROTATE, value.toString()).apply()

    /** Flips the streamed picture left to right, after it has been rotated. */
    val cameraMirror: Boolean
        get() = getBoolPref(R.string.key_setting_camera_mirror, R.string.default_setting_camera_mirror)

    var appLaunchUrl: String
        get() = getStringPref(R.string.key_setting_app_launchurl,
                R.string.default_setting_app_launchurl)
        set(value) {
            sharedPreferences.edit().putString(context.getString(R.string.key_setting_app_launchurl), value).apply()
            settingsUpdated()
        }

    val appShowActivity: Boolean
        get() = getBoolPref(R.string.key_setting_app_showactivity,
                R.string.default_setting_app_showactivity)

    var cameraEnabled: Boolean
        get() = getBoolPref(R.string.key_setting_camera_enabled, R.string.default_setting_camera_enabled)
        set(value) {
            sharedPreferences.edit().putBoolean(context.getString(R.string.key_setting_camera_enabled), value).apply()
        }

    var cameraId: Int
        get() = this.sharedPreferences.getInt(context.getString(R.string.setting_camera_cameraid), 0)
        set(value) {
            this.sharedPreferences.edit().putInt(context.getString(R.string.setting_camera_cameraid), value).apply()
        }

    var cameraMotionEnabled: Boolean
        get() = getBoolPref(R.string.key_setting_camera_motionenabled, R.string.default_setting_camera_motionenabled)
        set(value) {
            sharedPreferences.edit().putBoolean(context.getString(R.string.key_setting_camera_motionenabled), value).apply()
        }

    var cameraMotionLeniency: Int
        get() = sharedPreferences.getInt(PREF_CAMERA_MOTION_LATENCY, 20)
        set(value) {
            sharedPreferences.edit().putInt(PREF_CAMERA_MOTION_LATENCY, value).apply()
        }

    val cameraMotionMinLuma: Int
        get() = getIntPref(R.string.key_setting_camera_motionminluma, R.string.default_setting_camera_motionminluma)


    val cameraMotionWake: Boolean
        get() = getBoolPref(R.string.key_setting_camera_motionwake,
                R.string.default_setting_camera_motionwake)

    val cameraMotionBright: Boolean
        get() = getBoolPref(R.string.key_setting_camera_motionbright,
                R.string.default_setting_camera_motionbright)

    var cameraFaceEnabled: Boolean
        get() = getBoolPref(R.string.key_setting_camera_faceenabled,
                R.string.default_setting_camera_faceenabled)
        set(value) {
            sharedPreferences.edit().putBoolean(context.getString(R.string.key_setting_camera_faceenabled), value).apply()
        }

    val cameraFaceWake: Boolean
        get() = getBoolPref(R.string.key_setting_camera_facewake,
                R.string.default_setting_camera_facewake)

    var cameraFaceSize: Int
        get() = sharedPreferences.getInt(PREF_CAMERA_FACE_SIZE, 0)
        set(value) {
            sharedPreferences.edit().putInt(PREF_CAMERA_FACE_SIZE, value).apply()
        }

    val cameraFaceRotation: Boolean
        get() = getBoolPref(R.string.key_setting_camera_facerotation,
                R.string.default_setting_camera_facerotation)

    var cameraQRCodeEnabled: Boolean
        get() = getBoolPref(R.string.key_setting_camera_qrcodeenabled,
                R.string.default_setting_camera_qrcodeenabled)
        set(value) {
            sharedPreferences.edit().putBoolean(context.getString(R.string.key_setting_camera_qrcodeenabled), value).apply()
        }

    val motionResetTime: Int
        get() = getIntPref(R.string.key_setting_motion_clear, R.string.default_motion_clear)

    val httpEnabled: Boolean
        get() = httpRestEnabled || httpMJPEGEnabled

    val httpPort: Int
        get() = getIntPref(R.string.key_setting_http_port, R.string.default_setting_http_port)

    val httpRestEnabled: Boolean
        get() = getBoolPref(R.string.key_setting_http_restenabled,
                R.string.default_setting_http_restenabled)

    val httpShellEnabled: Boolean
        get() = getBoolPref(R.string.key_setting_http_shellenabled,
                R.string.default_setting_http_shellenabled)

    val httpMJPEGEnabled: Boolean
        get() = getBoolPref(R.string.key_setting_http_mjpegenabled,
                R.string.default_setting_http_mjpegenabled)

    /**
     * The access token every HTTP request has to carry, the stream as well as the REST API.
     * Empty leaves the server open, which is how it has always behaved. Surrounding spaces
     * are dropped: they are easy to paste in and impossible to see in the settings.
     */
    var httpToken: String
        get() = sharedPreferences.getString(context.getString(R.string.key_setting_http_token), null)?.trim().orEmpty()
        set(value) {
            sharedPreferences.edit().putString(context.getString(R.string.key_setting_http_token), value).apply()
        }

    fun setHttpMJPEGEnabled(value: Boolean?) {
        sharedPreferences.edit().putBoolean(context.getString(R.string.key_setting_http_mjpegenabled), value!!).apply()
    }

    val httpMJPEGMaxStreams: Int
        get() = getIntPref(R.string.key_setting_http_mjpegmaxstreams, R.string.default_setting_http_mjpegmaxstreams)

    /**
     * The most frames per second the stream sends. It never sends more than the camera takes.
     *
     * Until it is set, it follows the rate the stream used to be held to, which came from a
     * fixed pause after each frame picked by the camera FPS: about 2 frames a second at 10
     * or below, 3 at 15, 4 at 20, and no limit above that.
     */
    var httpMJPEGFps: Int
        get() {
            val stored = sharedPreferences.getString(context.getString(R.string.key_setting_http_mjpegfps), null)
                ?.trim()?.toIntOrNull()
            val fps = stored ?: when {
                cameraFPS <= 10 -> 2
                cameraFPS <= 15 -> 3
                cameraFPS <= 20 -> 4
                else -> CameraProfile.MAX_FPS
            }
            return fps.coerceIn(CameraProfile.MIN_FPS, CameraProfile.MAX_FPS)
        }
        set(value) {
            sharedPreferences.edit().putString(context.getString(R.string.key_setting_http_mjpegfps), value.toString()).apply()
        }

    var mqttEnabled: Boolean
        get() = getBoolPref(R.string.key_setting_mqtt_enabled, R.string.default_setting_mqtt_enabled)
        set(value) {
            sharedPreferences.edit().putBoolean(context.getString(R.string.key_setting_mqtt_enabled), value).apply()
        }

    var mqttVersion: String
        get() = getStringPref(R.string.key_setting_mqtt_version, R.string.default_setting_mqtt_version)
        set(value) {
            sharedPreferences.edit().putString(context.getString(R.string.key_setting_mqtt_version), value).apply()
        }

    var mqttTlsEnabled: Boolean
        get() = sharedPreferences.getBoolean(context.getString(R.string.key_setting_mqtt_tls_enabled), false)
        set(value) =
            sharedPreferences.edit().putBoolean(context.getString(R.string.key_setting_mqtt_tls_enabled), value).apply()

    var mqttBroker: String
        get() = getStringPref(R.string.key_setting_mqtt_servername, R.string.default_setting_mqtt_servername)
        set(value) =
            sharedPreferences.edit().putString(context.getString(R.string.key_setting_mqtt_servername), value).apply()

    var mqttServerPort: Int
        get() = getIntPref(R.string.key_setting_mqtt_serverport, R.string.default_setting_mqtt_serverport)
        set(value) {
            sharedPreferences.edit().putString(context.getString(R.string.key_setting_mqtt_serverport), value.toString()).apply()
        }

    /**
     * Every topic is the base topic with a suffix added straight on, so a base topic typed
     * without its closing slash is given one: `wallpanel/kitchen` would otherwise put the
     * commands on `wallpanel/kitchencommand`.
     */
    var mqttBaseTopic: String
        get() = normalizeBaseTopic(getStringPref(R.string.key_setting_mqtt_basetopic,
                R.string.default_setting_mqtt_basetopic))
        set(value) {
            sharedPreferences.edit().putString(context.getString(R.string.key_setting_mqtt_basetopic), value).apply()
        }

    var mqttClientId: String
        get() = getStringPref(R.string.key_setting_mqtt_clientid,
                R.string.default_setting_mqtt_clientid)
        set(value) {
            sharedPreferences.edit().putString(context.getString(R.string.key_setting_mqtt_clientid), value).apply()
        }

    var mqttUsername: String
        get() = getStringPref(R.string.key_setting_mqtt_username,
                R.string.default_setting_mqtt_username)
        set(value) =
            sharedPreferences.edit().putString(context.getString(R.string.key_setting_mqtt_username), value).apply()

    var mqttPassword: String
        get() = getStringPref(R.string.key_setting_mqtt_password,
                R.string.default_setting_mqtt_password)
        set(value) =
            sharedPreferences.edit().putString(context.getString(R.string.key_setting_mqtt_password), value).apply()

    val mqttSensorFrequency: Int
        get() = getIntPref(R.string.key_setting_mqtt_sensorfrequency, R.string.default_setting_mqtt_sensorfrequency)

    val mqttDiscovery: Boolean
        get() = getBoolPref(R.string.key_setting_mqtt_discovery, R.string.default_setting_mqtt_home_assistant_discovery)

    val mqttDiscoveryTopic: String
        get() = getStringPref(R.string.key_setting_mqtt_discovery_topic, R.string.default_setting_mqtt_discovery_topic)

    val mqttDiscoveryDeviceName: String
        get() = getStringPref(R.string.key_setting_mqtt_discovery_name, R.string.default_setting_mqtt_home_assistant_name)

    val mqttLegacyDiscoveryEntities: Boolean
        get() = getBoolPref(R.string.key_setting_mqtt_discovery_legacy_entities, R.string.default_setting_mqtt_discovery_legacy_entities)

    /**
     * The discovery topics that held a config after the last publish. The configs are
     * retained, so this is what lets the application clear them after discovery is switched
     * off, or after the client id or discovery topic they were published under has changed.
     */
    var mqttDiscoveryAdvertisedTopics: Set<String>
        get() = sharedPreferences.getStringSet(PREF_MQTT_DISCOVERY_ADVERTISED_TOPICS, null)?.toSet().orEmpty()
        set(value) = sharedPreferences.edit().putStringSet(PREF_MQTT_DISCOVERY_ADVERTISED_TOPICS, value.toSet()).apply()

    /**
     * True until the first publish records what went to the broker. An upgrade from a
     * version that did not keep this list arrives here, and whatever that version left
     * retained is unknown, which is what [mqttDiscoveryAdvertisedTopics] being empty
     * cannot distinguish on its own.
     */
    val mqttDiscoveryUnrecorded: Boolean
        get() = !sharedPreferences.contains(PREF_MQTT_DISCOVERY_ADVERTISED_TOPICS)

    /**
     * Which controls and sensors may be advertised. Both read and write the set the user
     * ticked; what is stored underneath is the complement, the ids they unticked.
     *
     * Storing the exclusions is what lets an entity added to [DiscoveryCatalog] in a later
     * version reach devices that are already configured. An id nobody has ever unticked is
     * published, so the catalogue can grow without every existing device having to visit
     * the settings screen again.
     */
    var mqttDiscoveryControlIds: Set<String>
        get() = DiscoveryCatalog.ALL_CONTROL_IDS - excludedIds(R.string.key_setting_mqtt_discovery_control_ids_excluded)
        set(value) = setExcludedIds(
            R.string.key_setting_mqtt_discovery_control_ids_excluded,
            DiscoveryCatalog.ALL_CONTROL_IDS - value
        )

    var mqttDiscoverySensorIds: Set<String>
        get() = DiscoveryCatalog.ALL_SENSOR_IDS - excludedIds(R.string.key_setting_mqtt_discovery_sensor_ids_excluded)
        set(value) = setExcludedIds(
            R.string.key_setting_mqtt_discovery_sensor_ids_excluded,
            DiscoveryCatalog.ALL_SENSOR_IDS - value
        )

    val mqttDiscoveryControls: Boolean
        get() = getBoolPref(R.string.key_setting_mqtt_discovery_controls, R.string.default_setting_mqtt_discovery_controls)

    val sensorsEnabled: Boolean
        get() = getBoolPref(R.string.key_setting_sensors_enabled,
                R.string.default_setting_sensors_value)

    /** Something coming close to the proximity sensor turns the screen on. */
    val sensorsProximityWake: Boolean
        get() = getBoolPref(R.string.key_setting_sensors_proximity_wake, R.string.default_setting_sensors_proximity_wake)

    /** The speak command goes through Home Assistant's text to speech. */
    val speechHaEnabled: Boolean
        get() = getBoolPref(R.string.key_setting_speech_ha_enabled, R.string.default_setting_speech_ha_enabled)

    /** Where Home Assistant is, as typed. Empty means the dashboard's own address. */
    val speechHaUrl: String
        get() = sharedPreferences.getString(context.getString(R.string.key_setting_speech_ha_url), null)?.trim().orEmpty()

    /** A long-lived access token. Surrounding spaces are dropped, see [httpToken]. */
    val speechHaToken: String
        get() = sharedPreferences.getString(context.getString(R.string.key_setting_speech_ha_token), null)?.trim().orEmpty()

    /** The `tts.` entity to speak with. Empty picks the first one Home Assistant has. */
    val speechHaEngine: String
        get() = sharedPreferences.getString(context.getString(R.string.key_setting_speech_ha_engine), null)?.trim().orEmpty()

    /** The language to ask the engine for. Empty leaves it to the engine. */
    val speechHaLanguage: String
        get() = sharedPreferences.getString(context.getString(R.string.key_setting_speech_ha_language), null)?.trim().orEmpty()

    /** A microphone button on the dashboard talks to Home Assistant's Assist. */
    val voiceEnabled: Boolean
        get() = getBoolPref(R.string.key_setting_voice_enabled, R.string.default_setting_voice_enabled)

    /** The Assist pipeline, by id or name. Empty means Home Assistant's preferred one. */
    val voicePipeline: String
        get() = sharedPreferences.getString(context.getString(R.string.key_setting_voice_pipeline), null)?.trim().orEmpty()

    /** Swiping in from the left edge goes back a page, from the right edge forward. */
    val browserSwipeNavigation: Boolean
        get() = getBoolPref(R.string.key_setting_browser_swipe_navigation, R.string.default_setting_browser_swipe_navigation)

    /**
     * WallPanel holds the screen as a locked task: screen pinning, or the full lock task mode
     * when it is the device owner. See [xyz.wallpanel.pro.utils.Lockdown].
     */
    var appLockdown: Boolean
        get() = getBoolPref(R.string.key_setting_app_lockdown, R.string.default_setting_app_lockdown)
        set(value) {
            sharedPreferences.edit().putBoolean(context.getString(R.string.key_setting_app_lockdown), value).apply()
        }

    /** Package names of apps that may be opened while locked down, as the setting holds them. */
    val appLockdownApps: String
        get() = getStringPref(R.string.key_setting_app_lockdown_apps, R.string.default_setting_app_lockdown_apps).trim()

    /** On-screen back and dashboard buttons. */
    val browserNavButtons: Boolean
        get() = getBoolPref(R.string.key_setting_browser_nav_buttons, R.string.default_setting_browser_nav_buttons)

    /** The back button half of the navigation buttons; the home half is always shown when they are. */
    val browserNavBackButton: Boolean
        get() = getBoolPref(R.string.key_setting_browser_nav_back_button, R.string.default_setting_browser_nav_back_button)

    /**
     * Diameter of the navigation buttons in dp, picked on a seek bar. Stored as
     * text; anything that is not a number in range falls back to the default,
     * the Material mini size.
     */
    val browserNavButtonSizeDp: Int
        get() = getIntPref(R.string.key_setting_browser_nav_button_size, R.string.default_setting_browser_nav_button_size)
            .coerceIn(NAV_BUTTON_SIZE_MIN_DP, NAV_BUTTON_SIZE_MAX_DP)

    /** Pages embedded in the dashboard, such as an iframe card, may keep cookies. */
    val browserThirdPartyCookies: Boolean
        get() = getBoolPref(R.string.key_setting_browser_third_party_cookies, R.string.default_setting_browser_third_party_cookies)

    /** Lets Chrome or Firefox on a computer connected over ADB inspect the dashboard. */
    val browserRemoteDebugging: Boolean
        get() = getBoolPref(R.string.key_setting_browser_remote_debugging, R.string.default_setting_browser_remote_debugging)

    /** The username given to the dashboard's server when it asks for one. Empty is none. */
    val browserLoginUsername: String
        get() = sharedPreferences.getString(context.getString(R.string.key_setting_browser_login_username), null)?.trim().orEmpty()

    /** Kept as typed: spaces can be part of a password. */
    val browserLoginPassword: String
        get() = sharedPreferences.getString(context.getString(R.string.key_setting_browser_login_password), null).orEmpty()

    val hardwareAccelerated: Boolean
        get() = getBoolPref(R.string.key_hadware_accelerated_enabled,
                R.string.default_hardware_accelerated_value)

    var browserUserAgent: String
        get() = getStringPref(R.string.key_setting_browser_user_agent,
                R.string.default_browser_user_agent)
        set(value) {
            sharedPreferences.edit().putString(context.getString(R.string.key_setting_browser_user_agent), value).apply()
            settingsUpdated()
        }

    var browserRefreshDisconnect: Boolean
        get() = this.sharedPreferences.getBoolean(PREF_BROWSER_REFRESH_DISCONNECT, true)
        set(value) {
            sharedPreferences.edit().putBoolean(PREF_BROWSER_REFRESH_DISCONNECT, value).apply()
        }

    var browserRefresh: Boolean
        get() = this.sharedPreferences.getBoolean(context.getString(R.string.key_pref_browser_refresh), true)
        set(value) {
            sharedPreferences.edit().putBoolean(context.getString(R.string.key_pref_browser_refresh), value).apply()
        }

    /** Reload the page when a screensaver is dismissed, so it does not show stale values. */
    val browserReloadOnWake: Boolean
        get() = getBoolPref(R.string.key_setting_browser_reload_on_wake, R.string.default_setting_browser_reload_on_wake)

    /**
     * Minutes without a touch after which the dashboard is loaded again if another page is
     * showing. 0 is off.
     */
    val browserIdleReturnMinutes: Int
        get() = getIntPref(R.string.key_setting_browser_idle_return, R.string.default_setting_browser_idle_return)
            .coerceAtLeast(0)

    /** Minutes between reloads of the page on view. 0 is off. */
    val browserReloadIntervalMinutes: Int
        get() = getIntPref(R.string.key_setting_browser_reload_interval, R.string.default_setting_browser_reload_interval)
            .coerceAtLeast(0)

    var useGeckoView: Boolean
        get() = getBoolPref(R.string.key_use_geckoview, R.string.default_use_geckoview)
        set(value) {
            sharedPreferences.edit().putBoolean(context.getString(R.string.key_use_geckoview), value).apply()
            settingsUpdated()
        }

    // How long the screen can stay off before the GeckoView session is torn down to stop
    // background CPU use.
    val geckoViewSuspendSeconds: Int
        get() = try {
            getStringPref(
                R.string.key_use_geckoview_suspend_seconds,
                R.string.default_use_geckoview_suspend_seconds
            ).trim().toInt()
        } catch (e: Exception) {
            30
        }

    val cameraFPS: Float
        get() = try {
            getStringPref(R.string.key_setting_camera_fps, R.string.default_camera_fps).trim().toFloat()
        } catch (e: Exception) {
            15.0F
        }

    val cameraMotionFrameSkip: Int
        get() = try {
            getStringPref(R.string.key_setting_camera_motionframeskip, R.string.default_camera_motionframeskip).trim().toInt()
        } catch (e: Exception) {
            5
        }

    /**
     * How long, in milliseconds, motion or a face keeps the screen on once it wakes it. The
     * setting is in seconds; 0 follows the screensaver's inactivity time, as the wake command
     * does without a wakeTime.
     */
    val cameraWakeTimeMillis: Long
        get() {
            val seconds = getIntPref(R.string.key_setting_camera_wake_time, R.string.default_setting_camera_wake_time)
            return if (seconds > 0) seconds * 1000L else inactivityTime
        }

    val cameraOnlyWhenScreenSaver: Boolean
        get() = getBoolPref(R.string.key_setting_camera_only_screensaver, R.string.default_camera_only_screensaver)

    /**
     * The resolution the camera normally runs at. Until one is picked in the settings this
     * follows the low resolution switch it replaced, which chose between 320x240 and
     * 640x480.
     */
    var cameraResolution: CameraResolution
        get() = CameraResolution.parse(sharedPreferences.getString(context.getString(R.string.key_setting_camera_resolution), null))
            ?: if (getBoolPref(R.string.key_setting_camera_low_resolution, R.string.default_camera_low_resolution)) {
                CameraResolution.LOW
            } else {
                CameraResolution.STANDARD
            }
        set(value) {
            sharedPreferences.edit().putString(context.getString(R.string.key_setting_camera_resolution), value.toString()).apply()
        }

    val cameraIdleProfile: CameraProfile
        get() = CameraProfile(cameraResolution, cameraFPS)

    val cameraBoostEnabled: Boolean
        get() = getBoolPref(R.string.key_setting_camera_boost_enabled, R.string.default_setting_camera_boost_enabled)

    val cameraBoostProfile: CameraProfile
        get() {
            val resolution = CameraResolution.parse(getStringPref(R.string.key_setting_camera_boost_resolution, R.string.default_setting_camera_boost_resolution))
                ?: CameraResolution.STANDARD
            val fps = getIntPref(R.string.key_setting_camera_boost_fps, R.string.default_setting_camera_boost_fps)
                .coerceIn(CameraProfile.MIN_FPS, CameraProfile.MAX_FPS)
            return CameraProfile(resolution, fps.toFloat())
        }

    /** Seconds without motion before a boosted camera goes back to [cameraIdleProfile]. */
    val cameraBoostHoldSeconds: Int
        get() = getIntPref(R.string.key_setting_camera_boost_hold, R.string.default_setting_camera_boost_hold)
            .coerceAtLeast(1)

    val testZoomLevel: Float
        get() {
            val value = sharedPreferences.getString(context.getString(R.string.key_setting_test_zoomlevel), "1.0")
            return value?.toFloatOrNull()?: 1.0F
        }

    var inactivityTime: Long
        get() = sharedPreferences.getLong(context.getString(R.string.key_screensaver_inactivity_time), 30000)
        set(value) {
            sharedPreferences.edit().putLong(context.getString(R.string.key_screensaver_inactivity_time), value).apply()
        }

    var screenSaverDimValue: Int
        get() = sharedPreferences.getInt(context.getString(R.string.key_screensaver_dim_value), 25)
        set(value) {
            sharedPreferences.edit().putInt(context.getString(R.string.key_screensaver_dim_value), value).apply()
        }

    var settingsLocation: Int
        get() = sharedPreferences.getInt(PREF_SETTINGS_LOCATION, 0)
        set(value) {
            sharedPreferences.edit().putInt(PREF_SETTINGS_LOCATION, value).apply()
        }

    var imageRotation: Int
        get() = sharedPreferences.getInt(PREF_IMAGE_ROTATION, ROTATE_TIME_IN_MINUTES)
        set(value) = this.sharedPreferences.edit().putInt(PREF_IMAGE_ROTATION, value).apply()

    var hasBlankScreenSaver: Boolean
        get() = getBoolPref(R.string.key_screensaver_blank, R.string.default_screensaver_blank)
        set(value) =
            sharedPreferences.edit().putBoolean(context.getString(R.string.key_screensaver_blank), value).apply()

    /**
     * Earlier versions kept this under the key `c`, and the switch on the settings screen
     * under the one used now. The value under `c` is the one that took effect, so it is
     * carried over the first time it is read.
     */
    var hasDimScreenSaver: Boolean
        get() {
            if (sharedPreferences.contains(PREF_SCREENSAVER_DIM_LEGACY)) {
                val value = sharedPreferences.getBoolean(PREF_SCREENSAVER_DIM_LEGACY, false)
                sharedPreferences.edit()
                    .putBoolean(context.getString(R.string.key_screensaver_dim), value)
                    .remove(PREF_SCREENSAVER_DIM_LEGACY)
                    .apply()
                return value
            }
            return getBoolPref(R.string.key_screensaver_dim, R.string.default_screensaver_dim)
        }
        set(value) =
            sharedPreferences.edit().putBoolean(context.getString(R.string.key_screensaver_dim), value).apply()

    var hasClockScreenSaver: Boolean
        get() = getBoolPref(R.string.key_screensaver, R.string.default_screensaver)
        set(value) =
            sharedPreferences.edit().putBoolean(context.getString(R.string.key_screensaver), value).apply()

    /** How many times its normal size the screensaver clock is drawn, as far as it fits. */
    val clockScreenSaverScale: Float
        get() = getStringPref(R.string.key_screensaver_clock_size, R.string.default_screensaver_clock_size)
            .trim().toFloatOrNull()?.takeIf { it > 0f } ?: 1f

    /** Whether the screensaver clock moves around every minute, against burn-in. */
    val clockScreenSaverMoves: Boolean
        get() = getBoolPref(R.string.key_screensaver_clock_move, R.string.default_screensaver_clock_move)

    var hasScreenSaverWallpaper: Boolean
        get() = getBoolPref(R.string.key_screensaver_wallpaper, R.string.default_screensaver_wallpaper)
        set(value) =
            sharedPreferences.edit().putBoolean(context.getString(R.string.key_screensaver_wallpaper), value).apply()

    /** The folder the wallpaper screensaver shows, a document tree. Empty shows web photos. */
    var screenSaverPhotoFolder: String
        get() = sharedPreferences.getString(PREF_SCREENSAVER_PHOTO_FOLDER, "").orEmpty()
        set(value) = sharedPreferences.edit().putString(PREF_SCREENSAVER_PHOTO_FOLDER, value).apply()

    var webScreenSaver: Boolean
        get() = this.sharedPreferences.getBoolean(PREF_WEB_SCREENSAVER, false)
        set(value) = this.sharedPreferences.edit().putBoolean(PREF_WEB_SCREENSAVER, value).apply()

    var webScreenSaverUrl: String
        get() = sharedPreferences.getString(PREF_WEB_SCREENSAVER_URL, WEB_SCREEN_SAVER).orEmpty()
        set(value) = this.sharedPreferences.edit().putString(PREF_WEB_SCREENSAVER_URL, value).apply()

    var screenBrightness: Int
        get() = sharedPreferences.getInt(context.getString(R.string.key_setting_screen_brightness), 150)
        set(value) {
            sharedPreferences.edit().putInt(context.getString(R.string.key_setting_screen_brightness), value).apply()
        }

    var screenScreenSaverBrightness: Int
        get() = sharedPreferences.getInt(context.getString(R.string.key_setting_screensaver_brightness), (255*.25).toInt())
        set(value) {
            sharedPreferences.edit().putInt(context.getString(R.string.key_setting_screensaver_brightness), value).apply()
        }

    var useScreenBrightness: Boolean
        get() = this.sharedPreferences.getBoolean(PREF_SCREEN_BRIGHTNESS, false)
        set(value) = this.sharedPreferences.edit().putBoolean(PREF_SCREEN_BRIGHTNESS, value).apply()

    /**
     * Set when the app switched the device from automatic to manual brightness so it could
     * set the level itself, so that switching brightness control off puts automatic back.
     */
    var deviceBrightnessWasAutomatic: Boolean
        get() = sharedPreferences.getBoolean(PREF_DEVICE_BRIGHTNESS_WAS_AUTOMATIC, false)
        set(value) = sharedPreferences.edit().putBoolean(PREF_DEVICE_BRIGHTNESS_WAS_AUTOMATIC, value).apply()

    val ignoreSSLErrors: Boolean
        get() = getBoolPref(R.string.key_setting_ignore_ssl_errors,
                R.string.default_setting_ignore_ssl_errors)

    fun hasCameraDetections(): Boolean {
        return cameraEnabled && (cameraMotionEnabled || cameraQRCodeEnabled || cameraFaceEnabled || httpMJPEGEnabled)
    }

    /**
     * A numeric setting, falling back to its default when the stored text will not parse.
     *
     * The settings screen restricts these fields to a number pad, which stops letters but
     * not a pasted value or one too large for the type. Every one of these is read while
     * the service is starting, so a value that throws takes the kiosk down on launch and
     * leaves no way back into the settings to correct it.
     */
    private fun getIntPref(resId: Int, defId: Int): Int {
        val value = getStringPref(resId, defId).trim().toIntOrNull()
        if (value != null) {
            return value
        }
        Timber.w("Setting ${context.getString(resId)} is not a whole number, using the default")
        return context.getString(defId).trim().toIntOrNull() ?: 0
    }

    private fun getStringPref(resId: Int, defId: Int): String {
        val def = context.getString(defId)
        val pref = sharedPreferences.getString(context.getString(resId), "")
        return if (pref!!.isEmpty()) def else pref
    }

    private fun getBoolPref(resId: Int, defId: Int): Boolean {
        return sharedPreferences.getBoolean(
                context.getString(resId),
                java.lang.Boolean.valueOf(context.getString(defId))
        )
    }

    /**
     * A copy, never the set the preferences hold: [SharedPreferences.getStringSet] hands
     * out its own live instance and mutating it corrupts the cache.
     */
    private fun excludedIds(keyRes: Int): Set<String> {
        val stored = sharedPreferences.getStringSet(context.getString(keyRes), null)
        return stored?.toSet().orEmpty()
    }

    private fun setExcludedIds(keyRes: Int, excluded: Set<String>) {
        sharedPreferences.edit().putStringSet(context.getString(keyRes), excluded.toSet()).apply()
    }

    /** Every stored setting, by key, for an export. See [SettingsBackup]. */
    /** What [xyz.wallpanel.pro.utils.LogRedactor] takes out of the log wherever it turns up. */
    fun logHiddenValues(): List<String> = listOf(
        mqttPassword, httpToken, speechHaToken, browserLoginPassword
    ).filter { it.isNotEmpty() }

    fun allSettings(): Map<String, *> = sharedPreferences.all.filterKeys { it !in BACKUP_INTERNAL_KEYS }

    /**
     * Writes settings read from an export over the stored ones, all at once, before
     * returning. An entry whose type is not the one the setting is read as is left out, see
     * [SettingsBackup.compatible]. Returns the keys left out, or null when nothing could be
     * written.
     */
    fun importSettings(values: Map<String, Any>): List<String>? {
        val imported = SettingsBackup.compatible(
            values.filterKeys { it !in BACKUP_INTERNAL_KEYS }, sharedPreferences.all, settingTypes()
        )
        val editor = sharedPreferences.edit()
        imported.values.forEach { (key, value) ->
            @Suppress("UNCHECKED_CAST")
            when (value) {
                is String -> editor.putString(key, value)
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Float -> editor.putFloat(key, value)
                is Set<*> -> editor.putStringSet(key, value as Set<String>)
            }
        }
        return if (editor.commit()) imported.skipped else null
    }

    /**
     * The type each setting is read as, for checking an import: what the settings screens
     * keep, and over that what this class reads, since a few settings are kept by this class
     * under keys of their own. A setting read here and not listed is left out of an import.
     */
    fun settingTypes(): Map<String, SettingType> {
        val types = preferenceScreenTypes().toMutableMap()
        fun put(type: SettingType, vararg keys: String) = keys.forEach { types[it] = type }
        fun key(resId: Int) = context.getString(resId)
        put(
            SettingType.BOOLEAN,
            PREF_FULL_SCREEN, PREF_DARK_THEME, PREF_SETTINGS_TRANSPARENT, PREF_SETTINGS_DISABLE,
            PREF_BROWSER_REFRESH_DISCONNECT, PREF_SCREEN_BRIGHTNESS, PREF_WEB_SCREENSAVER,
            key(R.string.key_setting_app_preventsleep), key(R.string.key_setting_settings_code_required),
            key(R.string.key_setting_camera_mirror), key(R.string.key_setting_app_showactivity),
            key(R.string.key_setting_camera_enabled), key(R.string.key_setting_camera_motionenabled),
            key(R.string.key_setting_camera_motionwake), key(R.string.key_setting_camera_motionbright),
            key(R.string.key_setting_camera_faceenabled), key(R.string.key_setting_camera_facewake),
            key(R.string.key_setting_camera_facerotation), key(R.string.key_setting_camera_qrcodeenabled),
            key(R.string.key_setting_http_restenabled), key(R.string.key_setting_http_shellenabled),
            key(R.string.key_setting_http_mjpegenabled), key(R.string.key_setting_mqtt_enabled),
            key(R.string.key_setting_mqtt_tls_enabled), key(R.string.key_setting_mqtt_discovery),
            key(R.string.key_setting_mqtt_discovery_legacy_entities), key(R.string.key_setting_mqtt_discovery_controls),
            key(R.string.key_setting_sensors_enabled), key(R.string.key_setting_sensors_proximity_wake),
            key(R.string.key_setting_speech_ha_enabled), key(R.string.key_setting_voice_enabled),
            key(R.string.key_setting_browser_swipe_navigation), key(R.string.key_setting_app_lockdown),
            key(R.string.key_setting_browser_nav_buttons), key(R.string.key_setting_browser_nav_back_button),
            key(R.string.key_setting_browser_third_party_cookies),
            key(R.string.key_setting_browser_remote_debugging), key(R.string.key_hadware_accelerated_enabled),
            key(R.string.key_pref_browser_refresh), key(R.string.key_setting_browser_reload_on_wake),
            key(R.string.key_use_geckoview), key(R.string.key_setting_camera_only_screensaver),
            key(R.string.key_setting_camera_low_resolution), key(R.string.key_setting_camera_boost_enabled),
            key(R.string.key_screensaver_blank), key(R.string.key_screensaver_dim), key(R.string.key_screensaver),
            key(R.string.key_screensaver_clock_move), key(R.string.key_screensaver_wallpaper),
            key(R.string.key_setting_ignore_ssl_errors),
        )
        put(
            SettingType.STRING,
            PREF_SETTINGS_CODE_STRING, PREF_CAMERA_ROTATE, PREF_WEB_SCREENSAVER_URL,
            key(R.string.key_setting_app_launchurl), key(R.string.key_setting_app_return_minutes),
            key(R.string.key_setting_camera_motionminluma), key(R.string.key_setting_motion_clear),
            key(R.string.key_setting_http_port), key(R.string.key_setting_http_token),
            key(R.string.key_setting_http_mjpegmaxstreams), key(R.string.key_setting_http_mjpegfps),
            key(R.string.key_setting_mqtt_version), key(R.string.key_setting_mqtt_servername),
            key(R.string.key_setting_mqtt_serverport), key(R.string.key_setting_mqtt_basetopic),
            key(R.string.key_setting_mqtt_clientid), key(R.string.key_setting_mqtt_username),
            key(R.string.key_setting_mqtt_password), key(R.string.key_setting_mqtt_sensorfrequency),
            key(R.string.key_setting_mqtt_discovery_topic), key(R.string.key_setting_mqtt_discovery_name),
            key(R.string.key_setting_speech_ha_url), key(R.string.key_setting_speech_ha_token),
            key(R.string.key_setting_speech_ha_engine), key(R.string.key_setting_speech_ha_language),
            key(R.string.key_setting_voice_pipeline), key(R.string.key_setting_app_lockdown_apps),
            key(R.string.key_setting_browser_login_username), key(R.string.key_setting_browser_login_password),
            key(R.string.key_setting_browser_nav_button_size),
            key(R.string.key_setting_browser_user_agent), key(R.string.key_setting_browser_idle_return),
            key(R.string.key_setting_browser_reload_interval), key(R.string.key_use_geckoview_suspend_seconds),
            key(R.string.key_setting_camera_fps), key(R.string.key_setting_camera_motionframeskip),
            key(R.string.key_setting_camera_wake_time), key(R.string.key_setting_camera_resolution),
            key(R.string.key_setting_camera_boost_resolution), key(R.string.key_setting_camera_boost_fps),
            key(R.string.key_setting_camera_boost_hold), key(R.string.key_setting_test_zoomlevel),
            key(R.string.key_screensaver_clock_size),
            // ScheduleRepository's, the one setting kept outside this class
            key(R.string.key_setting_schedules),
        )
        put(
            SettingType.INT,
            PREF_CAMERA_MOTION_LATENCY, PREF_CAMERA_FACE_SIZE, PREF_SETTINGS_LOCATION, PREF_IMAGE_ROTATION,
            key(R.string.setting_camera_cameraid), key(R.string.key_screensaver_dim_value),
            key(R.string.key_setting_screen_brightness), key(R.string.key_setting_screensaver_brightness),
        )
        put(SettingType.LONG, key(R.string.key_screensaver_inactivity_time))
        put(
            SettingType.STRING_SET,
            key(R.string.key_setting_mqtt_discovery_control_ids_excluded),
            key(R.string.key_setting_mqtt_discovery_sensor_ids_excluded),
        )
        return types
    }

    /** The settings the preference screens keep, by key, as their XML declares them. */
    private fun preferenceScreenTypes(): Map<String, SettingType> {
        val types = mutableMapOf<String, SettingType>()
        for (screen in PREFERENCE_SCREENS) {
            val parser = context.resources.getXml(screen)
            try {
                while (parser.next() != XmlPullParser.END_DOCUMENT) {
                    if (parser.eventType != XmlPullParser.START_TAG) {
                        continue
                    }
                    val type = SettingType.ofPreference(parser.name) ?: continue
                    if (!parser.getAttributeBooleanValue(ANDROID_NAMESPACE, "persistent", true)) {
                        continue
                    }
                    val keyRes = parser.getAttributeResourceValue(ANDROID_NAMESPACE, "key", 0)
                    val key = if (keyRes != 0) context.getString(keyRes) else parser.getAttributeValue(ANDROID_NAMESPACE, "key")
                    key?.let { types[it] = type }
                }
            } catch (e: Exception) {
                Timber.e(e, "Could not read the settings a preference screen keeps")
            } finally {
                parser.close()
            }
        }
        return types
    }

    fun hasSettingsUpdates(): Boolean {
        val updates = sharedPreferences.getBoolean(PREF_BROWSER_SETTINGS_UPDATED, false)
        sharedPreferences.edit().putBoolean(PREF_BROWSER_SETTINGS_UPDATED, false).apply()
        return updates
    }

    /** Has the dashboard load again when the browser next comes to the front. */
    fun requestBrowserReload() {
        settingsUpdated()
    }

    private fun settingsUpdated() {
        sharedPreferences.edit().putBoolean(PREF_BROWSER_SETTINGS_UPDATED, true).apply()
    }

    companion object {
        /**
         * The application's own bookkeeping, which never goes into an export or comes out of
         * an import. The legacy dim flag "c" is migrated into the current setting when it is
         * read, so one brought back by an import would overwrite the setting it came with.
         */
        private val BACKUP_INTERNAL_KEYS: Set<String> by lazy {
            setOf(
                PREF_FIRST_TIME,
                PREF_CAMERA_PERMISSIONS,
                PREF_SHELL_PERMISSIONS,
                PREF_NOTIFICATION_PERMISSIONS,
                PREF_OVERLAY_PERMISSION,
                PREF_MQTT_DISCOVERY_ADVERTISED_TOPICS,
                PREF_BROWSER_SETTINGS_UPDATED,
                PREF_DEVICE_BRIGHTNESS_WAS_AUTOMATIC,
                PREF_SETTINGS_CODE,
                PREF_SCREENSAVER_DIM_LEGACY,
                PREF_SCREENSAVER_PHOTO_FOLDER,
            )
        }

        /** See [mqttBaseTopic]. Surrounding spaces are dropped, an empty topic stays empty. */
        fun normalizeBaseTopic(topic: String): String {
            val trimmed = topic.trim()
            return if (trimmed.isEmpty() || trimmed.endsWith("/")) trimmed else "$trimmed/"
        }

        private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
        private val PREFERENCE_SCREENS = intArrayOf(
            R.xml.pref_general, R.xml.pref_camera, R.xml.pref_face, R.xml.pref_http,
            R.xml.pref_motion, R.xml.pref_mqtt, R.xml.pref_qrcode, R.xml.pref_sensors,
        )

        private const val PREF_SCREENSAVER_DIM_LEGACY = "c"
        private const val PREF_BROWSER_SETTINGS_UPDATED = "pref_browser_settings_updated"
        private const val PREF_DARK_THEME = "pref_dark_theme"
        private const val PREF_FULL_SCREEN = "pref_full_screen"
        private const val PREF_SETTINGS_CODE = "pref_settings_code"
        const val PREF_SETTINGS_CODE_STRING = "pref_settings_code_string"
        private const val PREF_SETTINGS_TRANSPARENT = "pref_settings_transparent"
        private const val PREF_SETTINGS_DISABLE = "pref_settings_disable"
        const val NAV_BUTTON_SIZE_MIN_DP = 24
        const val NAV_BUTTON_SIZE_MAX_DP = 96
        private const val NAV_BUTTON_SIZE_DEFAULT_DP = 40
        private const val PREF_SETTINGS_LOCATION = "pref_settings_location"
        private const val PREF_DEVICE_BRIGHTNESS_WAS_AUTOMATIC = "pref_device_brightness_was_automatic"
        const val PREF_FIRST_TIME = "pref_first_time"
        const val PREF_CAMERA_PERMISSIONS = "pref_camera_permissions"
        const val PREF_SHELL_PERMISSIONS = "pref_shell_permissions"
        const val PREF_NOTIFICATION_PERMISSIONS = "pref_notification_permissions"
        const val PREF_OVERLAY_PERMISSION = "pref_overlay_permission"
        const val PREF_CAMERA_ROTATE = "pref_camera_rotate"
        const val PREF_BROWSER_REFRESH_DISCONNECT = "pref_browser_refresh_disconnect"
        const val PREF_SCREEN_BRIGHTNESS = "pref_use_screen_brightness"
        const val PREF_MQTT_DISCOVERY_ADVERTISED_TOPICS = "pref_mqtt_discovery_advertised_topics"
        const val PREF_SCREENSAVER_DIM_VALUE = "pref_screensaver_dim_value"
        private val ROTATE_TIME_IN_MINUTES = 15
        const val PREF_IMAGE_ROTATION = "pref_image_rotation"
        private val PREF_CAMERA_FACE_SIZE = "pref_camera_face_size"
        private val PREF_CAMERA_MOTION_LATENCY = "pref_camera_motion_latency"
        // A grant on this device alone, so it means nothing in an export
        private const val PREF_SCREENSAVER_PHOTO_FOLDER = "pref_screensaver_photo_folder"
        private val PREF_WEB_SCREENSAVER_URL = "pref_web_screensaver_url"
        private val PREF_WEB_SCREENSAVER = "pref_web_screensaver"
        const val WEB_SCREEN_SAVER = "https://wallpanel.xyz"
    }
}
