package com.atmen.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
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
        else Toast.makeText(this, "لازم تسمح بالكاميرا والمايك", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.btnCam.setOnClickListener { pendingRole = "home"; ensurePerms() }
        b.btnView.setOnClickListener { pendingRole = "viewer"; ensurePerms() }
    }

    private fun perms(): Array<String> {
        val l = mutableListOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            l.add(Manifest.permission.POST_NOTIFICATIONS)
        }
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

    private fun launchStream() {
        val i = Intent(this, StreamActivity::class.java)
        i.putExtra("role", pendingRole)
        startActivity(i)
    }
}
