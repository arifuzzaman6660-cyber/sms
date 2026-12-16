package com.mangobd.smsreader

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Prefs {
    const val DEFAULT_PROJECT = "mango-top-up-6e8c6"
    const val DEFAULT_API_KEY = "AIzaSyBfqyVVRUrDF33mqHGaekleoomhPVcs_eE"
    const val DEFAULT_SENDERS = "bKash,NAGAD,Nagad,16216,Rocket"

    private fun sp(c: Context) = c.getSharedPreferences("mango_sms", Context.MODE_PRIVATE)

    fun readerKey(c: Context): String = sp(c).getString("key", "") ?: ""
    fun project(c: Context): String = sp(c).getString("project", DEFAULT_PROJECT) ?: DEFAULT_PROJECT
    fun apiKey(c: Context): String = sp(c).getString("api", DEFAULT_API_KEY) ?: DEFAULT_API_KEY
    fun senders(c: Context): String = sp(c).getString("senders", DEFAULT_SENDERS) ?: DEFAULT_SENDERS
    fun enabled(c: Context): Boolean = sp(c).getBoolean("enabled", true)

    fun save(c: Context, key: String, project: String, api: String, senders: String, enabled: Boolean) {
        sp(c).edit()
            .putString("key", key.trim())
            .putString("project", project.trim().ifEmpty { DEFAULT_PROJECT })
            .putString("api", api.trim().ifEmpty { DEFAULT_API_KEY })
            .putString("senders", senders.trim().ifEmpty { DEFAULT_SENDERS })
            .putBoolean("enabled", enabled)
            .apply()
    }

    fun saveSenders(c: Context, senders: String) {
        sp(c).edit().putString("senders", senders).apply()
    }

    @Synchronized
    fun addLog(c: Context, line: String) {
        val old = JSONArray(sp(c).getString("log", "[]") ?: "[]")
        val out = JSONArray()
        val t = SimpleDateFormat("dd MMM HH:mm:ss", Locale.US).format(Date())
        out.put(JSONObject().put("t", t).put("m", line))
        for (i in 0 until minOf(old.length(), 59)) out.put(old.get(i))
        sp(c).edit().putString("log", out.toString()).apply()
    }

    fun logs(c: Context): String {
        val arr = JSONArray(sp(c).getString("log", "[]") ?: "[]")
        val sb = StringBuilder()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            sb.append(o.optString("t")).append("  ").append(o.optString("m")).append("\n")
        }
        return sb.toString()
    }
}
