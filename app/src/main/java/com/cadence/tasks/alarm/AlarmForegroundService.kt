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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.io.File

class AlarmForegroundService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var activeAlarmId: Long = -1L
    private var activeAction: String? = null
    private val handler = Handler(Looper.getMainLooper())
    private val oneShotSafetyTimeout = Runnable { stopAlarmAndSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START_ALARM
        if (action == ACTION_STOP_ALARM) {
            stopAlarmAndSelf()
            return START_NOT_STICKY
        }

        val taskId = intent?.getLongExtra(EXTRA_TASK_ID, -1L) ?: -1L
        val taskTitle = intent?.getStringExtra(EXTRA_TASK_TITLE) ?: "Scheduled Reminder"
        val soundEnabled = intent?.getBooleanExtra(EXTRA_SOUND_ENABLED, true) ?: true
        val vibrationEnabled = intent?.getBooleanExtra(EXTRA_VIBRATION_ENABLED, true) ?: true
        val snoozeMinutes = intent?.getIntExtra(EXTRA_SNOOZE_MINUTES, 10) ?: 10
        val customSoundUri = intent?.getStringExtra(EXTRA_CUSTOM_SOUND_URI)
        val isOccasion = intent?.getBooleanExtra(EXTRA_IS_OCCASION, false) ?: false
        val isOneShotVoice = action == ACTION_PLAY_VOICE_ONCE

        // Prevent duplicate restarts if the exact same continuous alarm is already ringing
        if (!isOneShotVoice && activeAction == ACTION_START_ALARM && activeAlarmId == taskId && mediaPlayer?.isPlaying == true) {
            return START_NOT_STICKY
        }

        handler.removeCallbacks(oneShotSafetyTimeout)
        activeAlarmId = taskId
        activeAction = action

        val notification = if (isOneShotVoice) {
            NotificationHelper.buildVoicePlaybackNotification(
                context = this,
                taskId = taskId,
                title = taskTitle
            )
        } else {
            NotificationHelper.buildAlarmForegroundNotification(
                context = this,
                taskId = taskId,
                taskTitle = taskTitle,
                snoozeMinutes = snoozeMinutes,
                isOccasion = isOccasion
            )
        }

        val notifId = if (isOneShotVoice) {
            (95_000 + (taskId and 0x7FFF)).toInt()
        } else {
            NotificationHelper.alarmNotificationId(taskId)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                notifId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(notifId, notification)
        }

        acquireWakeLock(timeoutMs = if (isOneShotVoice) 90_000L else 10 * 60 * 1000L)

        if (isOneShotVoice) {
            stopVibration()
            handler.postDelayed(oneShotSafetyTimeout, 75_000L)
            if (soundEnabled) {
                startAudioPlayback(
                    customSoundUri = customSoundUri,
                    looping = false,
                    usage = AudioAttributes.USAGE_NOTIFICATION_EVENT,
                    fallbackType = RingtoneManager.TYPE_NOTIFICATION
                )
            } else {
                stopAlarmAndSelf()
            }
        } else {
            if (soundEnabled) {
                startAudioPlayback(
                    customSoundUri = customSoundUri,
                    looping = true,
                    usage = AudioAttributes.USAGE_ALARM,
                    fallbackType = RingtoneManager.TYPE_ALARM
                )
            }
            if (vibrationEnabled) startVibration() else stopVibration()
        }

        return START_NOT_STICKY
    }

    private fun acquireWakeLock(timeoutMs: Long) {
        releaseWakeLock()
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "Tymora::AlarmWakeLock"
        ).apply {
            acquire(timeoutMs)
        }
    }

    private fun startAudioPlayback(
        customSoundUri: String?,
        looping: Boolean,
        usage: Int,
        fallbackType: Int
    ) {
        stopRingtone()
        val fallbackUri = RingtoneManager.getDefaultUri(fallbackType)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val preferredUri = customSoundUri
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?.takeIf { uri ->
                if (uri.scheme == "file") {
                    val path = uri.path
                    path != null && File(path).let { it.exists() && it.length() > 0L }
                } else {
                    true
                }
            }

        val startedCustom = if (preferredUri != null) {
            playUri(preferredUri, looping, usage, fallbackUri)
        } else {
            false
        }

        if (!startedCustom) {
            if (fallbackUri != null && playUri(fallbackUri, looping, usage, null)) {
                return
            }
            if (!looping) {
                stopAlarmAndSelf()
            }
        }
    }

    private fun playUri(
        uri: Uri,
        looping: Boolean,
        usage: Int,
        fallbackOnErrorUri: Uri?
    ): Boolean {
        return runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(usage)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@AlarmForegroundService, uri)
                isLooping = looping
                if (!looping) {
                    setOnCompletionListener {
                        stopAlarmAndSelf()
                    }
                }
                setOnErrorListener { _, _, _ ->
                    stopRingtone()
                    if (fallbackOnErrorUri != null && fallbackOnErrorUri != uri) {
                        if (!playUri(fallbackOnErrorUri, looping, usage, null) && !looping) {
                            stopAlarmAndSelf()
                        }
                    } else if (!looping) {
                        stopAlarmAndSelf()
                    }
                    true
                }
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
        handler.removeCallbacks(oneShotSafetyTimeout)
        activeAlarmId = -1L
        activeAction = null
        stopRingtone()
        stopVibration()
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(oneShotSafetyTimeout)
        stopRingtone()
        stopVibration()
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_ALARM = "com.cadence.tasks.ACTION_START_ALARM"
        const val ACTION_PLAY_VOICE_ONCE = "com.cadence.tasks.ACTION_PLAY_VOICE_ONCE"
        const val ACTION_STOP_ALARM = "com.cadence.tasks.ACTION_STOP_ALARM"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_SOUND_ENABLED = "extra_sound_enabled"
        const val EXTRA_VIBRATION_ENABLED = "extra_vibration_enabled"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
        const val EXTRA_CUSTOM_SOUND_URI = "extra_custom_sound_uri"
        const val EXTRA_IS_OCCASION = "extra_is_occasion"

        fun stop(context: Context) {
            val stopIntent = Intent(context, AlarmForegroundService::class.java).apply {
                action = ACTION_STOP_ALARM
            }
            context.startService(stopIntent)
        }
    }
}
