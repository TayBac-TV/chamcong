package vn.taybactv.callrec

import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONObject
import java.io.InputStream
import java.util.concurrent.TimeUnit

/** Upload file lên Lark Drive qua Open API (upload_all, tối đa 20MB/file). */
class LarkClient(private val p: Prefs) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private var token: String? = null
    private var tokenExp = 0L

    private fun tenantToken(): String {
        if (token != null && System.currentTimeMillis() < tokenExp) return token!!
        val body = JSONObject().put("app_id", p.appId).put("app_secret", p.appSecret)
            .toString().toRequestBody("application/json".toMediaType())
        val req = Request.Builder().url("${p.domain}/open-apis/auth/v3/tenant_access_token/internal").post(body).build()
        http.newCall(req).execute().use { r ->
            val j = JSONObject(r.body!!.string())
            if (j.optInt("code", -1) != 0) error("Lark token lỗi: ${j.optString("msg")}")
            token = j.getString("tenant_access_token")
            tokenExp = System.currentTimeMillis() + (j.optLong("expire", 7200) - 300) * 1000
            return token!!
        }
    }

    fun upload(name: String, size: Long, mime: String, open: () -> InputStream): String {
        require(size in 1..20L * 1024 * 1024) { "File $name có dung lượng $size byte (giới hạn 20MB)" }
        val fileBody = object : RequestBody() {
            override fun contentType() = mime.toMediaType()
            override fun contentLength() = size
            override fun writeTo(sink: BufferedSink) { open().use { sink.writeAll(it.source()) } }
        }
        val form = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file_name", name)
            .addFormDataPart("parent_type", "explorer")
            .addFormDataPart("parent_node", p.folderToken)
            .addFormDataPart("size", size.toString())
            .addFormDataPart("file", name, fileBody)
            .build()
        val req = Request.Builder().url("${p.domain}/open-apis/drive/v1/files/upload_all")
            .header("Authorization", "Bearer ${tenantToken()}").post(form).build()
        http.newCall(req).execute().use { r ->
            val j = JSONObject(r.body!!.string())
            if (j.optInt("code", -1) != 0) {
                if (j.optInt("code") == 99991663 || j.optInt("code") == 99991668) token = null
                error("Lark upload lỗi ${j.optInt("code")}: ${j.optString("msg")}")
            }
            return j.getJSONObject("data").getString("file_token")
        }
    }
}
