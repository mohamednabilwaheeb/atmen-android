package com.atmen.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.atmen.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private var pendingRole: String = "viewer"

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val camOk = result[Manifest.permission.CAMERA] == true
        val micOk = result[Manifest.permission.RECORD_AUDIO] == true
        if (camOk && micOk) launchStream()
        else Toast.makeText(this, "Veuillez accorder les autorisations demandées", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.btnCam.setOnClickListener { pendingRole = "home"; ensurePerms() }
        b.btnView.setOnClickListener { pendingRole = "viewer"; ensurePerms() }
        UpdateWorker.schedule(this)
        showUpdateStatus()
        b.txtUpdate.text = "Vérification de la mise à jour…"
        WorkManager.getInstance(this).getWorkInfosForUniqueWorkLiveData("update-now")
            .observe(this, Observer { infos ->
                if (infos.any { it.state.isFinished }) showUpdateStatus()
            })
    }

    private fun showUpdateStatus() {
        val s = Prefs.updateStatus(this)
        if (s.isNotEmpty()) b.txtUpdate.text = s
    }

    private fun perms(): Array<String> {
        val l = mutableListOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        return l.toTypedArray()
    }

    private fun ensurePerms() {
        val cam = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
        val mic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
        if (cam == PackageManager.PERMISSION_GRANTED && mic == PackageManager.PERMISSION_GRANTED) {
            launchStream()
        } else {
            permLauncher.launch(perms())
        }
    }

    /** جهاز البيت محتاج إذنين عشان يصحى وهو مقفول */
    private fun homeReady(): Boolean {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Activez « Superposition aux autres applis » pour Atmen, puis revenez", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return false
        }
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            return false
        }
        return true
    }

    /** مرة واحدة بس: السماح لاطمئن يحدّث نفسه */
    private fun canUpdate(): Boolean {
        if (packageManager.canRequestPackageInstalls()) return true
        Toast.makeText(this, "Activez « Autoriser cette source » pour les mises à jour automatiques", Toast.LENGTH_LONG).show()
        startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
        return false
    }

    private fun launchStream() {
        if (!canUpdate()) return
        if (pendingRole == "home" && !homeReady()) return
        val i = Intent(this, StreamActivity::class.java)
        i.putExtra("role", pendingRole)
        startActivity(i)
    }
}
