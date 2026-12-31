package com.atmen.app

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

private const val LATEST = "https://api.github.com/repos/mohamednabilwaheeb/atmen-android/releases/latest"

/** بيدوّر على نسخة أحدث ويثبّتها. أندرويد بيرفض أي ملف مش متوقّع بنفس مفتاحنا. */
class UpdateWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val c = applicationContext
        if (StreamActivity.active) return Result.retry() // منقفلش التطبيق وسط متابعة
        return try {
            if (!c.packageManager.canRequestPackageInstalls()) {
                Prefs.setUpdateStatus(c, "Activez « Autoriser cette source » dans les paramètres pour les mises à jour")
                return Result.failure()
            }
            val release = JSONObject(open(LATEST).inputStream.bufferedReader().use { it.readText() })
            val remote = release.getString("tag_name").removePrefix("v").toLong()
            val info = c.packageManager.getPackageInfo(c.packageName, 0)
            val local = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
            if (remote > local) {
                val url = release.getJSONArray("assets").getJSONObject(0).getString("browser_download_url")
                val apk = File(c.cacheDir, "update.apk")
                open(url).inputStream.use { input -> apk.outputStream().use { input.copyTo(it) } }
                if (StreamActivity.active) return Result.retry()
                Prefs.setUpdateStatus(c, "Installation de la mise à jour v$remote…")
                install(c, apk)
            } else {
                Prefs.setUpdateStatus(c, "À jour (v$local)")
            }
            Result.success()
        } catch (e: Exception) {
            Prefs.setUpdateStatus(c, "Échec de la vérification : ${e.message ?: e.javaClass.simpleName}")
            Result.retry()
        }
    }

    private fun open(url: String): HttpURLConnection {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 15_000
        con.readTimeout = 60_000
        if (con.responseCode != 200) throw IllegalStateException("HTTP ${con.responseCode}")
        return con
    }

    private fun install(c: Context, apk: File) {
        val installer = c.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(c.packageName)
        if (Build.VERSION.SDK_INT >= 31) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("atmen", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val done = PendingIntent.getBroadcast(c, id, Intent(c, InstallReceiver::class.java), flags)
            session.commit(done.intentSender)
        }
    }

    companion object {
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        /** كل ٦ ساعات، ومرة كمان مع كل فتح للتطبيق */
        fun schedule(c: Context) {
            val wm = WorkManager.getInstance(c)
            wm.enqueueUniquePeriodicWork(
                "update", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<UpdateWorker>(6, TimeUnit.HOURS).setConstraints(online).build()
            )
            wm.enqueueUniqueWork(
                "update-now", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<UpdateWorker>().setConstraints(online).build()
            )
        }
    }
}

/** لو الموبايل أصرّ على موافقة، نعرض شاشة التأكيد */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1) != PackageInstaller.STATUS_PENDING_USER_ACTION) return
        @Suppress("DEPRECATION")
        val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
        context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
