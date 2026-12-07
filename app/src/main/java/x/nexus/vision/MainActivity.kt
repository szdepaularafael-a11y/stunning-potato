package x.nexus.vision

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private val notifLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        startEngine(skipNotificationAsk = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Live.load(this)
        setContent { NexusTheme { Root(this) } }
    }

    fun startEngine(skipNotificationAsk: Boolean = false) {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Conceda a permissão de sobreposição e volte ao app.", Toast.LENGTH_LONG).show()
            openOverlaySettings()
            return
        }
        if (!skipNotificationAsk && Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        ContextCompat.startForegroundService(this, Intent(this, OverlayService::class.java))
    }

    fun stopEngine() {
        stopService(Intent(this, OverlayService::class.java))
    }

    fun openOverlaySettings() {
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
    }

    fun openWriteSettings() {
        startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
    }

    fun openShizuku() {
        val i = packageManager.getLaunchIntentForPackage(ShizukuBridge.PKG)
        if (i != null) startActivity(i) else openShizukuDownload()
    }

    fun openShizukuDownload() {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
    }
}
