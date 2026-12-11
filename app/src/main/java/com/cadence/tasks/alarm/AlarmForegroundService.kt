package com.cadence.tasks.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class AlarmForegroundService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_ALARM) {
            stopAlarmAndSelf()
            return START_NOT_STICKY
        }

        val taskId = intent?.getLongExtra(EXTRA_TASK_ID, -1L) ?: -1L
        val taskTitle = intent?.getStringExtra(EXTRA_TASK_TITLE) ?: "Scheduled Task"
        val soundEnabled = intent?.getBooleanExtra(EXTRA_SOUND_ENABLED, true) ?: true
        val vibrationEnabled = intent?.getBooleanExtra(EXTRA_VIBRATION_ENABLED, true) ?: true
        val snoozeMinutes = intent?.getIntExtra(EXTRA_SNOOZE_MINUTES, 10) ?: 10
        val customSoundUri = intent?.getStringExtra(EXTRA_CUSTOM_SOUND_URI)

        val notification = NotificationHelper.buildAlarmForegroundNotification(
            context = this,
            taskId = taskId,
            taskTitle = taskTitle,
            snoozeMinutes = snoozeMinutes
        )

        val notifId = NotificationHelper.alarmNotificationId(taskId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                notifId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(notifId, notification)
        }

        acquireWakeLock()
        if (soundEnabled) startRingtone(customSoundUri)
        if (vibrationEnabled) startVibration()

        return START_NOT_STICKY
    }

    private fun acquireWakeLock() {
        releaseWakeLock()
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "Tymora::AlarmWakeLock"
        ).apply {
            acquire(10 * 60 * 1000L) // 10-minute safety ceiling
        }
    }

    private fun startRingtone(customSoundUri: String?) {
        stopRingtone()
        val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val preferredUri = customSoundUri
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }

        val startedCustom = if (preferredUri != null) playUriLooping(preferredUri) else false
        if (!startedCustom && fallbackUri != null) {
            playUriLooping(fallbackUri)
        }
    }

    private fun playUriLooping(uri: Uri): Boolean {
        return runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@AlarmForegroundService, uri)
                isLooping = true
                prepare()
                start()
            }
            mediaPlayer = player
            true
        }.getOrElse {
            stopRingtone()
            false
        }
    }

    private fun startVibration() {
        stopVibration()
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        val pattern = longArrayOf(0, 600, 400, 600, 400)
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
    }

    private fun stopRingtone() {
        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        mediaPlayer = null
    }

    private fun stopVibration() {
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun stopAlarmAndSelf() {
        stopRingtone()
        stopVibration()
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopRingtone()
        stopVibration()
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_ALARM = "com.cadence.tasks.ACTION_START_ALARM"
        const val ACTION_STOP_ALARM = "com.cadence.tasks.ACTION_STOP_ALARM"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_SOUND_ENABLED = "extra_sound_enabled"
        const val EXTRA_VIBRATION_ENABLED = "extra_vibration_enabled"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
        const val EXTRA_CUSTOM_SOUND_URI = "extra_custom_sound_uri"

        fun stop(context: Context) {
            val stopIntent = Intent(context, AlarmForegroundService::class.java).apply {
                action = ACTION_STOP_ALARM
            }
            context.startService(stopIntent)
        }
    }
}
