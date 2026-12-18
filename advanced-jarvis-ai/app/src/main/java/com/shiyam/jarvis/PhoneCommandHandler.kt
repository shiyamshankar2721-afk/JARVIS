
package com.shiyam.jarvis

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.hardware.camera2.CameraManager
import android.provider.AlarmClock
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PhoneCommandHandler(private val context: Context) {

    fun execute(command: String): String {
        val text = command.lowercase(Locale.getDefault())
            .replace("the ", "")
            .trim()

        return when {
            text.contains("youtube") ->
                openApp("com.google.android.youtube", "YouTube")

            text.contains("whatsapp") ->
                openApp("com.whatsapp", "WhatsApp")

            text.contains("phone") ||
            text.contains("dialer") ->
                openFirstAvailableApp(
                    listOf(
                        "com.google.android.dialer",
                        "com.android.dialer",
                        "com.motorola.dialer"
                    ), "Phone"
                )

            text.contains("clock") ||
            text.contains("alarm") ->
                openFirstAvailableApp(
                    listOf(
                        "com.google.android.deskclock",
                        "com.android.deskclock",
                        "com.motorola.clock"
                    ), "Clock"
                )

            text.contains("calendar") ->
                openFirstAvailableApp(
                    listOf(
                        "com.google.android.calendar",
                        "com.android.calendar"
                    ), "Calendar"
                )

            text.contains("flashlight on") ||
            text.contains("torch on") ->
                setFlashlight(true)

            text.contains("flashlight off") ||
            text.contains("torch off") ->
                setFlashlight(false)

            text.contains("increase volume") ->
                changeVolume(AudioManager.ADJUST_RAISE)

            text.contains("decrease volume") ->
                changeVolume(AudioManager.ADJUST_LOWER)

            text.contains("what time") ->
                "The time is " + SimpleDateFormat(
                    "hh:mm a", Locale.getDefault()
                ).format(Date())

            text.contains("what date") ||
            text.contains("today's date") ->
                "Today is " + SimpleDateFormat(
                    "dd MMMM yyyy", Locale.getDefault()
                ).format(Date())

            text.contains("open settings") ->
                openSettings()

            text.contains("set alarm") ->
                setAlarm()

            else -> "PHONE_COMMAND_NOT_FOUND"
        }
    }

    private fun openApp(
        packageName: String,
        appName: String
    ): String {
        return try {
            val intent = context.packageManager
                .getLaunchIntentForPackage(packageName)
                ?: return "$appName app was not found."

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            "Opening $appName, sir."
        } catch (e: Exception) {
            "Unable to open $appName."
        }
    }

    private fun openFirstAvailableApp(
        packages: List<String>,
        appName: String
    ): String {
        for (packageName in packages) {
            val intent = context.packageManager
                .getLaunchIntentForPackage(packageName)

            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return "Opening $appName, sir."
            }
        }
        return "$appName app was not found."
    }

    private fun setFlashlight(enabled: Boolean): String {
        return try {
            val manager = context.getSystemService(
                Context.CAMERA_SERVICE
            ) as CameraManager

            val cameraId = manager.cameraIdList.firstOrNull {
                manager.getCameraCharacteristics(it).get(
                    android.hardware.camera2.CameraCharacteristics
                        .FLASH_INFO_AVAILABLE
                ) == true
            } ?: return "Flashlight unavailable."

            manager.setTorchMode(cameraId, enabled)

            if (enabled) "Flashlight turned on."
            else "Flashlight turned off."
        } catch (e: Exception) {
            "Unable to control flashlight."
        }
    }

    private fun changeVolume(direction: Int): String {
        val audio = context.getSystemService(
            Context.AUDIO_SERVICE
        ) as AudioManager

        audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            AudioManager.FLAG_SHOW_UI
        )
        return "Volume adjusted."
    }

    private fun setAlarm(): String {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, 6)
                putExtra(AlarmClock.EXTRA_MINUTES, 0)
                putExtra(AlarmClock.EXTRA_MESSAGE, "JARVIS Alarm")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opening alarm setup."
        } catch (e: Exception) {
            "Unable to open alarm setup."
        }
    }

    private fun openSettings(): String {
        return try {
            val intent = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opening phone settings."
        } catch (e: Exception) {
            "Unable to open settings."
        }
    }
}
