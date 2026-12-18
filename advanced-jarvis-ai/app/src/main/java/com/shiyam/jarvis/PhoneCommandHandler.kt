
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

    private var flashlightOn = false

    fun execute(command: String): String {
       val text = command.lowercase(Locale.getDefault())
          .replace("the ", "")
          .trim()

        return when {
            text.contains("open youtube") ->
                openApp("com.google.android.youtube", "YouTube")

            text.contains("open whatsapp") ->
                openApp("com.whatsapp", "WhatsApp")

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
                "The time is " +
                SimpleDateFormat("hh:mm a", Locale.getDefault())
                    .format(Date())

            text.contains("what date") ||
            text.contains("today's date") ->
                "Today is " +
                SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())
                    .format(Date())

            text.contains("open settings") ->
                openSettings()

            text.contains("set alarm") ->
                setAlarm()

            else ->
                "PHONE_COMMAND_NOT_FOUND"
        }
    }

    private fun openApp(packageName: String, appName: String): String {
        val intent = context.packageManager
            .getLaunchIntentForPackage(packageName)

        return if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            "Opening $appName."
        } else {
            "$appName is not installed."
        }
    }
    private fun setFlashlight(enabled: Boolean): String {
    return try {
        val cameraManager =
            context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

        val cameraId = cameraManager.cameraIdList.firstOrNull {
            cameraManager.getCameraCharacteristics(it)
                .get(
                    android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE
                ) == true
        } ?: return "Flashlight is unavailable."

        cameraManager.setTorchMode(cameraId, enabled)
        flashlightOn = enabled

        if (enabled) {
            "Flashlight turned on."
        } else {
            "Flashlight turned off."
        }

    } catch (e: Exception) {
        "I could not control the flashlight."
    }
}
   

        
    

    private fun changeVolume(direction: Int): String {
        val audioManager =
            context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            AudioManager.FLAG_SHOW_UI
        )

        return "Volume adjusted."
    }

    private fun setAlarm(): String {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, 6)
            putExtra(AlarmClock.EXTRA_MINUTES, 0)
            putExtra(AlarmClock.EXTRA_MESSAGE, "JARVIS Alarm")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            "Opening alarm setup for 6 AM."
        } catch (e: Exception) {
            "Unable to open alarm setup."
        }
    }

    private fun openSettings(): String {
        val intent = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return "Opening phone settings."
    }
}
