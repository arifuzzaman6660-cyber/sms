package com.mangobd.smsreader

import android.content.Context
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class SendWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {

    companion object {
        fun enqueue(c: Context, sender: String, body: String, ts: Long) {
            val data = workDataOf("sender" to sender, "body" to body.take(1000), "ts" to ts)
            val req = OneTimeWorkRequestBuilder<SendWorker>()
                .setInputData(data)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(c).enqueue(req)
        }

        private fun str(v: String): JSONObject = JSONObject().put("stringValue", v)
    }

    override fun doWork(): Result {
        val c = applicationContext
        val key = Prefs.readerKey(c)
        if (key.isBlank()) {
            Prefs.addLog(c, "Reader Key set kora nei")
            return Result.failure()
        }
        val sender = inputData.getString("sender") ?: ""
        val body = inputData.getString("body") ?: ""
        val ts = inputData.getLong("ts", System.currentTimeMillis())
        val p = SmsParser.parse(body, sender)

        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(ts))

        val fields = JSONObject()
        fields.put("readerKey", str(key))
        fields.put("sender", str(sender.take(40)))
        fields.put("body", str(body.take(1000)))
        if (p.trxId != null) fields.put("trxId", str(p.trxId))
        if (p.amount != null) fields.put("amount", JSONObject().put("doubleValue", p.amount))
        if (p.method != null) fields.put("method", str(p.method))
        if (p.number != null) fields.put("senderNumber", str(p.number))
        fields.put("receivedAt", str(iso))
        fields.put("device", str(Build.MODEL ?: "android"))
        fields.put("status", str("new"))
        val payload = JSONObject().put("fields", fields).toString()

        var url = "https://firestore.googleapis.com/v1/projects/" + Prefs.project(c) +
            "/databases/(default)/documents/smsLogs?key=" + Prefs.apiKey(c)
        if (p.trxId != null) url += "&documentId=" + URLEncoder.encode(p.trxId, "UTF-8")

        val conn = URL(url).openConnection() as HttpURLConnection
        return try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.outputStream.use { os -> os.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val label = (p.trxId ?: "no-trx") + (if (p.amount != null) " Tk" + p.amount else "")
            if (code in 200..299) {
                Prefs.addLog(c, "Sent OK: $label")
                Result.success()
            } else if (code == 409) {
                Prefs.addLog(c, "Duplicate (already sent): $label")
                Result.success()
            } else if (code in 400..499) {
                var err = ""
                try {
                    val es = conn.errorStream
                    if (es != null) err = es.bufferedReader().use { r -> r.readText() }.take(160)
                } catch (e: Exception) {
                    err = ""
                }
                Prefs.addLog(c, "Rejected ($code): Key disabled/vul ba rules Publish hoyni. $err")
                Result.failure()
            } else {
                Prefs.addLog(c, "Server error $code - retry")
                if (runAttemptCount >= 10) Result.failure() else Result.retry()
            }
        } catch (e: IOException) {
            Prefs.addLog(c, "Network problem - retry")
            if (runAttemptCount >= 10) Result.failure() else Result.retry()
        } catch (e: Exception) {
            Prefs.addLog(c, "Error: " + (e.message ?: "unknown"))
            Result.failure()
        } finally {
            conn.disconnect()
        }
    }
}
