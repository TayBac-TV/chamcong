package vn.taybactv.callrec

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    var saleName: String get() = sp.getString("sale", "") ?: ""; set(v) = sp.edit().putString("sale", v.trim()).apply()
    var appId: String get() = sp.getString("appId", "") ?: ""; set(v) = sp.edit().putString("appId", v.trim()).apply()
    var appSecret: String get() = sp.getString("appSecret", "") ?: ""; set(v) = sp.edit().putString("appSecret", v.trim()).apply()
    var domain: String get() = sp.getString("domain", "https://open.larksuite.com") ?: ""; set(v) = sp.edit().putString("domain", v.trim().trimEnd('/')).apply()
    var folderToken: String get() = sp.getString("folder", "") ?: ""; set(v) = sp.edit().putString("folder", v.trim()).apply()
    var watchUri: String get() = sp.getString("watchUri", "") ?: ""; set(v) = sp.edit().putString("watchUri", v).apply()
    var fallbackRecord: Boolean get() = sp.getBoolean("fallback", false); set(v) = sp.edit().putBoolean("fallback", v).apply()
    var enabledSince: Long get() = sp.getLong("since", 0L); set(v) = sp.edit().putLong("since", v).apply()
    var lastLog: String get() = sp.getString("log", "") ?: ""; set(v) = sp.edit().putString("log", v).apply()

    fun isUploaded(key: String) = sp.getStringSet("done", emptySet())!!.contains(key)
    fun markUploaded(key: String) {
        val s = HashSet(sp.getStringSet("done", emptySet())!!)
        s.add(key)
        sp.edit().putStringSet("done", s).apply()
    }

    fun log(msg: String) {
        val t = java.text.SimpleDateFormat("dd/MM HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
        lastLog = (("$t  $msg\n") + lastLog).lines().take(15).joinToString("\n")
    }

    fun configured() = appId.isNotEmpty() && appSecret.isNotEmpty() && folderToken.isNotEmpty()
}
