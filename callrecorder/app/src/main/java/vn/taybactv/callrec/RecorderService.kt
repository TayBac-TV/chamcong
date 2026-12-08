package vn.taybactv.callrec

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

/**
 * Ghi âm dự phòng bằng micro (cho máy KHÔNG có ghi âm cuộc gọi sẵn).
 * Android không cho app thường thu trực tiếp luồng cuộc gọi, nên chỉ nghe rõ khi bật loa ngoài.
 */
class RecorderService : Service() {
    private var rec: MediaRecorder? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") { finish(); stopSelf(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("rec", "Ghi âm", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "rec").setContentTitle("Đang ghi âm cuộc gọi")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) else startForeground(1, n)
        try {
            val dir = File(getExternalFilesDir(null), "rec").apply { mkdirs() }
            val f = File(dir, SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + "_mic.m4a")
            rec = (if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()).apply {
                setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(16000); setAudioEncodingBitRate(32000)
                setOutputFile(f.absolutePath); prepare(); start()
            }
        } catch (e: Exception) { Prefs(this).log("Ghi âm dự phòng lỗi: ${e.message}"); stopSelf() }
        return START_NOT_STICKY
    }

    private fun finish() {
        try { rec?.stop() } catch (_: Exception) {}
        rec?.release(); rec = null
    }

    override fun onDestroy() { finish(); super.onDestroy() }

    companion object {
        fun start(c: Context) { c.startForegroundService(Intent(c, RecorderService::class.java)) }
        fun stop(c: Context) { c.startService(Intent(c, RecorderService::class.java).setAction("stop")) }
    }
}
