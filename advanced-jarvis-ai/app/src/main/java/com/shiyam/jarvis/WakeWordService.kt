package com.shiyam.jarvis

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import ai.picovoice.porcupine.PorcupineManager

class WakeWordService : Service() {
    private var manager: PorcupineManager? = null
    override fun onCreate() {
        super.onCreate()
        createChannel()
        val notification: Notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL).setContentTitle("JARVIS is listening")
                .setContentText("Wake word detection is active. Tap JARVIS to manage it.")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setContentTitle("JARVIS is listening").setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        }
        startForeground(41, notification)
        val prefs = getSharedPreferences("jarvis", MODE_PRIVATE)
        val accessKey = prefs.getString("picovoice_key", "").orEmpty()
        try {
            manager = PorcupineManager.Builder()
                .setAccessKey(accessKey)
                .setKeywordPaths(arrayOf("jarvis_android.ppn"))
                .build(this) {
                    sendBroadcast(Intent(ACTION_WAKE).setPackage(packageName))
                }
            manager?.start()
        } catch (e: Exception) {
            sendBroadcast(Intent(ACTION_ERROR).setPackage(packageName).putExtra("message", e.message ?: "Wake word setup failed"))
            stopSelf()
        }
    }
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, "JARVIS wake word", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
    override fun onDestroy() { runCatching { manager?.stop() }; manager?.delete(); manager = null; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
    companion object { const val CHANNEL = "jarvis_wake_word"; const val ACTION_WAKE = "com.shiyam.jarvis.WAKE"; const val ACTION_ERROR = "com.shiyam.jarvis.WAKE_ERROR" }
}
