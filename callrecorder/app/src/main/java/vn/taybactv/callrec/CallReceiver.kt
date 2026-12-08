package vn.taybactv.callrec

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager

/** Nhận trạng thái cuộc gọi: khi kết thúc → quét & tải file ghi âm lên Lark. */
class CallReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val p = Prefs(ctx)
        if (!p.configured()) return
        when (intent.getStringExtra(TelephonyManager.EXTRA_STATE)) {
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                if (!active && p.fallbackRecord) {
                    try { RecorderService.start(ctx) } catch (e: Exception) { p.log("Không bật được ghi âm dự phòng: ${e.message}") }
                }
                active = true
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                if (active) {
                    active = false
                    RecorderService.stop(ctx)
                    UploadWorker.scanSoon(ctx, 25)   // chờ app ghi âm của máy lưu xong file
                }
            }
        }
    }
    companion object { @Volatile var active = false }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) { UploadWorker.schedulePeriodic(ctx) }
}
