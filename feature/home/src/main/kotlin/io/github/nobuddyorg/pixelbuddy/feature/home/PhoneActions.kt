package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction

// What a gesture does with the phone itself (#382), besides the lock service's actions: none of it needs a permission
// PixelBuddy would have to ask for, and nothing runs before or after the gesture.

/**
 * The apps' pages [action] opens, the first that works: the camera, the alarms, the timers or the assistant; empty for
 * any other action. Without a page for timers, or where it is guarded, the clock app itself opens.
 */
internal fun Context.appIntents(action: GestureAction): List<Intent> =
    when (action) {
        GestureAction.Camera -> listOf(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        GestureAction.Alarms -> clockIntents(AlarmClock.ACTION_SHOW_ALARMS)
        GestureAction.Timers -> clockIntents(AlarmClock.ACTION_SHOW_TIMERS)
        GestureAction.Assistant -> listOf(Intent(Intent.ACTION_VOICE_COMMAND), Intent(Intent.ACTION_ASSIST))
        else -> emptyList()
    }

/** The page of a clock app that [action] shows, then that clock app itself: some guard their pages. */
internal fun Context.clockIntents(action: String): List<Intent> {
    val page = Intent(action)
    val clock =
        page.resolveActivity(packageManager) ?: Intent(AlarmClock.ACTION_SHOW_ALARMS).resolveActivity(packageManager)
    return listOfNotNull(page, clock?.packageName?.let(packageManager::getLaunchIntentForPackage))
}

/** Android's panel for Wi-Fi and mobile data, over home; or else its network settings. */
internal fun Context.openInternetPanel() =
    startFirstAvailable(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), Intent(Settings.ACTION_WIRELESS_SETTINGS))

/** Shows Android's volume slider for media, without changing the volume. */
internal fun Context.showVolume() {
    getSystemService(AudioManager::class.java)
        ?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
}

/** Presses the media [key] like a headset's button: Android gives it to the player that is on, or was last. */
internal fun Context.pressMediaKey(key: Int) {
    val audio = getSystemService(AudioManager::class.java) ?: return
    listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { audio.dispatchMediaKeyEvent(KeyEvent(it, key)) }
}

/**
 * Switches the flashlight to what it isn't. Whether it is on, Android says once asked, and it may have been switched
 * elsewhere, so it is asked each time and nothing is kept. [onUnavailable] where there is none, or the camera is in use.
 */
internal fun Context.toggleFlashlight(onUnavailable: () -> Unit) {
    val cameras = getSystemService(CameraManager::class.java)
    val light = cameras?.flashlight()
    if (light == null) {
        onUnavailable()
        return
    }
    val switch =
        object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(
                cameraId: String,
                enabled: Boolean,
            ) {
                if (cameraId != light) return
                cameras.unregisterTorchCallback(this)
                try {
                    cameras.setTorchMode(light, !enabled)
                } catch (_: CameraAccessException) {
                    onUnavailable()
                }
            }

            override fun onTorchModeUnavailable(cameraId: String) {
                if (cameraId != light) return
                cameras.unregisterTorchCallback(this)
                onUnavailable()
            }
        }
    cameras.registerTorchCallback(switch, Handler(Looper.getMainLooper()))
}

/** The camera whose light is the flashlight: the first that has one. */
private fun CameraManager.flashlight(): String? =
    try {
        cameraIdList.firstOrNull { getCameraCharacteristics(it)[CameraCharacteristics.FLASH_INFO_AVAILABLE] == true }
    } catch (_: CameraAccessException) {
        null
    }
