package vn.taybactv.callrec

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

/** Quét thư mục ghi âm (của máy + của app) và đẩy file mới lên Lark. */
class UploadWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    private class Item(val key: String, val name: String, val size: Long, val modified: Long, val mime: String, val open: () -> java.io.InputStream)

    override suspend fun doWork(): Result {
        val p = Prefs(applicationContext)
        if (!p.configured()) return Result.success()
        val items = collect(p)
        var failed = false
        val lark = LarkClient(p)
        for (it in items) {
            try {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(it.modified))
                val prefix = (p.saleName.ifEmpty { "sale" }).replace(Regex("[^\\p{L}\\p{N}_-]"), "_")
                lark.upload("${prefix}_${stamp}_${it.name}", it.size, it.mime, it.open)
                p.markUploaded(it.key)
                p.log("✔ Đã tải lên Lark: ${it.name}")
            } catch (e: Exception) {
                failed = true
                p.log("✘ ${it.name}: ${e.message}")
            }
        }
        return if (failed) Result.retry() else Result.success()
    }

    private fun collect(p: Prefs): List<Item> {
        val out = ArrayList<Item>()
        val now = System.currentTimeMillis()
        val ctx = applicationContext
        val exts = setOf("m4a", "mp3", "amr", "aac", "3gp", "wav", "ogg", "opus", "awb", "mp4")

        // 1) Thư mục ghi âm có sẵn của máy (chọn qua SAF)
        if (p.watchUri.isNotEmpty()) {
            try {
                walk(DocumentFile.fromTreeUri(ctx, Uri.parse(p.watchUri)), 3) { f ->
                    val ext = f.name?.substringAfterLast('.', "")?.lowercase() ?: ""
                    if (f.isFile && ext in exts && f.lastModified() >= p.enabledSince && now - f.lastModified() > 20_000) {
                        val key = "${f.uri}|${f.length()}|${f.lastModified()}"
                        if (!p.isUploaded(key) && f.length() > 0)
                            out += Item(key, f.name!!, f.length(), f.lastModified(), f.type ?: "audio/mp4") {
                                ctx.contentResolver.openInputStream(f.uri)!!
                            }
                    }
                }
            } catch (e: Exception) { p.log("Không đọc được thư mục ghi âm: ${e.message}") }
        }
        // 2) File do chính app ghi (chế độ dự phòng)
        File(ctx.getExternalFilesDir(null), "rec").listFiles()?.forEach { f ->
            if (f.isFile && f.length() > 0 && now - f.lastModified() > 5_000) {
                val key = "${f.absolutePath}|${f.length()}|${f.lastModified()}"
                if (!p.isUploaded(key)) out += Item(key, f.name, f.length(), f.lastModified(), "audio/mp4") { f.inputStream() }
            }
        }
        return out
    }

    private fun walk(d: DocumentFile?, depth: Int, f: (DocumentFile) -> Unit) {
        if (d == null) return
        for (c in d.listFiles()) { if (c.isDirectory && depth > 0) walk(c, depth - 1, f) else f(c) }
    }

    companion object {
        private val net = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun scanSoon(ctx: Context, delaySec: Long = 25) {
            WorkManager.getInstance(ctx).enqueueUniqueWork("scan-now", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<UploadWorker>().setInitialDelay(delaySec, TimeUnit.SECONDS)
                    .setConstraints(net).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES).build())
        }

        fun schedulePeriodic(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("scan-periodic", ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<UploadWorker>(15, TimeUnit.MINUTES).setConstraints(net).build())
        }
    }
}
