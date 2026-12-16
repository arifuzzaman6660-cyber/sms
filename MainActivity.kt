package com.mangobd.smsreader

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private lateinit var etKey: EditText
    private lateinit var etProject: EditText
    private lateinit var etApi: EditText
    private lateinit var etSenders: EditText
    private lateinit var cbEnabled: CheckBox
    private lateinit var tvStatus: TextView
    private lateinit var tvLog: TextView

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshStatus() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etKey = findViewById(R.id.etKey)
        etProject = findViewById(R.id.etProject)
        etApi = findViewById(R.id.etApi)
        etSenders = findViewById(R.id.etSenders)
        cbEnabled = findViewById(R.id.cbEnabled)
        tvStatus = findViewById(R.id.tvStatus)
        tvLog = findViewById(R.id.tvLog)

        etKey.setText(Prefs.readerKey(this))
        etProject.setText(Prefs.project(this))
        etApi.setText(Prefs.apiKey(this))
        etSenders.setText(Prefs.senders(this))
        cbEnabled.isChecked = Prefs.enabled(this)

        findViewById<Button>(R.id.btnSave).setOnClickListener {
            saveFields()
            toast("Saved")
            refreshStatus()
        }
        findViewById<Button>(R.id.btnPerm).setOnClickListener {
            permLauncher.launch(Manifest.permission.RECEIVE_SMS)
        }
        findViewById<Button>(R.id.btnSync).setOnClickListener {
            saveFields()
            syncSettings()
        }
        findViewById<Button>(R.id.btnTest).setOnClickListener {
            saveFields()
            if (Prefs.readerKey(this).isBlank()) {
                toast("আগে Reader Key দিন")
            } else {
                val trx = "T" + Random.nextInt(100000000, 999999999)
                SendWorker.enqueue(
                    this, "TEST",
                    "Test: You have received Tk 1.00 from 01700000000. TrxID $trx bKash",
                    System.currentTimeMillis()
                )
                toast("Test পাঠানো হচ্ছে...")
            }
        }
        findViewById<Button>(R.id.btnBattery).setOnClickListener {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun saveFields() {
        Prefs.save(
            this,
            etKey.text.toString(),
            etProject.text.toString(),
            etApi.text.toString(),
            etSenders.text.toString(),
            cbEnabled.isChecked
        )
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()

    private fun refreshStatus() {
        val perm = ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) ==
            PackageManager.PERMISSION_GRANTED
        val sb = StringBuilder()
        sb.append(if (perm) "SMS Permission: OK\n" else "SMS Permission: নেই (নিচের বাটনে দিন)\n")
        sb.append(if (Prefs.readerKey(this).isBlank()) "Reader Key: সেট করা নেই\n" else "Reader Key: সেট আছে\n")
        sb.append(if (Prefs.enabled(this)) "Reader: চালু" else "Reader: বন্ধ")
        tvStatus.text = sb.toString()
        tvLog.text = Prefs.logs(this)
    }

    private fun syncSettings() {
        val pid = Prefs.project(this)
        val ak = Prefs.apiKey(this)
        Thread {
            var msg = ""
            try {
                val u = URL("https://firestore.googleapis.com/v1/projects/$pid/databases/(default)/documents/settings/smsReader?key=$ak")
                val c = u.openConnection() as HttpURLConnection
                c.connectTimeout = 15000
                c.readTimeout = 15000
                if (c.responseCode == 200) {
                    val txt = c.inputStream.bufferedReader().use { it.readText() }
                    val methods = JSONObject(txt).optJSONObject("fields")
                        ?.optJSONObject("methods")?.optJSONObject("mapValue")?.optJSONObject("fields")
                    val list = mutableListOf<String>()
                    if (methods != null) {
                        val names = methods.keys()
                        while (names.hasNext()) {
                            val k = names.next()
                            val f = methods.optJSONObject(k)?.optJSONObject("mapValue")?.optJSONObject("fields")
                            val enabled = f?.optJSONObject("enabled")?.optBoolean("booleanValue", true) ?: true
                            val sid = f?.optJSONObject("senderId")?.optString("stringValue", "") ?: ""
                            if (enabled && sid.isNotBlank()) list.add(sid)
                        }
                    }
                    if (list.isEmpty()) {
                        msg = "প্যানেলে Method Settings Save করা নেই"
                    } else {
                        val joined = list.joinToString(",")
                        Prefs.saveSenders(this, joined)
                        runOnUiThread { etSenders.setText(joined) }
                        msg = "Sync OK: $joined"
                    }
                } else {
                    msg = "Sync failed (" + c.responseCode + ")"
                }
                c.disconnect()
            } catch (e: Exception) {
                msg = "Sync error: " + (e.message ?: "unknown")
            }
            runOnUiThread {
                toast(msg)
                refreshStatus()
            }
        }.start()
    }
}
