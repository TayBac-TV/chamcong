package vn.taybactv.callrec

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    private lateinit var p: Prefs
    private lateinit var sale: EditText; private lateinit var appId: EditText; private lateinit var secret: EditText
    private lateinit var domain: EditText; private lateinit var folder: EditText
    private lateinit var watch: TextView; private lateinit var log: TextView; private lateinit var fb: CheckBox

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        p = Prefs(this)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 30, 40, 30) }
        fun label(t: String) = TextView(this).apply { text = t; setPadding(0, 22, 0, 0) }.also { root.addView(it) }
        fun edit(v: String, hint: String) = EditText(this).apply { setText(v); this.hint = hint; setSingleLine() }.also { root.addView(it) }
        fun btn(t: String, a: () -> Unit) = Button(this).apply { text = t; setOnClickListener { a() } }.also { root.addView(it) }

        label("Tên nhân viên sale (gắn vào tên file)"); sale = edit(p.saleName, "VD: Nguyen Van A")
        label("Lark App ID"); appId = edit(p.appId, "cli_xxxxxxxx")
        label("Lark App Secret"); secret = edit(p.appSecret, "App Secret")
        label("Lark API domain (Lark quốc tế: open.larksuite.com | Feishu: open.feishu.cn)")
        domain = edit(p.domain, "https://open.larksuite.com")
        label("Folder token trên Lark Drive (đoạn cuối của link thư mục)"); folder = edit(p.folderToken, "fldxxxxxxxx")
        label("Thư mục ghi âm của máy (app Điện thoại tự lưu)")
        watch = TextView(this).apply { text = p.watchUri.ifEmpty { "Chưa chọn" } }.also { root.addView(it) }
        btn("Chọn thư mục ghi âm cuộc gọi") { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION), 1) }
        fb = CheckBox(this).apply { text = "Máy không có ghi âm sẵn → tự ghi bằng micro (nên bật loa ngoài)"; isChecked = p.fallbackRecord }
        root.addView(fb)
        btn("1. Cấp quyền") { requestPermissions(arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG,
            Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS), 2) }
        btn("2. Lưu & BẬT tự động tải lên Lark") { save() }
        btn("Không bị hệ thống tắt app (tắt tối ưu pin)") {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        btn("Tải lên thử ngay") { save(); UploadWorker.scanSoon(this, 1); toast("Đang quét & tải lên...") }
        label("Nhật ký"); log = TextView(this).apply { textSize = 12f }.also { root.addView(it) }
        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() { super.onResume(); log.text = p.lastLog.ifEmpty { "(chưa có)" } }

    private fun save() {
        p.saleName = sale.text.toString(); p.appId = appId.text.toString(); p.appSecret = secret.text.toString()
        p.domain = domain.text.toString().ifEmpty { "https://open.larksuite.com" }
        p.folderToken = folder.text.toString().substringAfterLast('/').substringBefore('?')
        p.fallbackRecord = fb.isChecked
        if (p.enabledSince == 0L) p.enabledSince = System.currentTimeMillis() - 5 * 60_000
        UploadWorker.schedulePeriodic(this)
        toast("Đã lưu. App sẽ tự tải ghi âm sau mỗi cuộc gọi.")
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        if (req == 1 && res == RESULT_OK && data?.data != null) {
            val u: Uri = data.data!!
            contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            p.watchUri = u.toString(); watch.text = Uri.decode(u.toString())
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
