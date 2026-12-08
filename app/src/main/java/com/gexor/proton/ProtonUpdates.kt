package com.gexor.proton

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import java.util.Locale
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection

@Suppress("DEPRECATION")
class ProtonUpdates(private val activity: Activity) {
    private val repo = "https://github.com/sabbuchouhan1199-hub/SABBU-GESTURE-LAB-/releases"
    private val io = Executors.newSingleThreadExecutor()
    private val pm = activity.packageManager
    private val installed = pm.getPackageInfo(activity.packageName, signatureFlags())
    private val prefs = activity.getSharedPreferences("update-check", 0)
    private val folder = File(activity.cacheDir, "proton-updates")
    private var foreground = false
    private var busy = false
    private var pending: Offer? = null
    private var ready: File? = null
    private var dialog: AlertDialog? = null
    private var tts: TextToSpeech? = null
    private var speechReady = false
    private val main = Handler(Looper.getMainLooper())
    private val poll = object : Runnable {
        override fun run() {
            if (!foreground) return
            if (!busy && pending == null) check(false)
            main.postDelayed(this, 15 * 60_000L)
        }
    }
    private var settingsOpened = false

    private data class Offer(val code: Int, val bytes: Long, val sha: String, val notes: String, val hindi: String)

    private fun signatureFlags() = if (Build.VERSION.SDK_INT >= 28)
        PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

    private fun version(info: PackageInfo) = if (Build.VERSION.SDK_INT >= 28)
        info.longVersionCode else info.versionCode.toLong()

    private fun signatures(info: PackageInfo) = (if (Build.VERSION.SDK_INT >= 28)
        info.signingInfo?.apkContentsSigners else info.signatures)
        .orEmpty().map { it.toCharsString() }.toSet()

    fun onStart() {
        foreground = true
        main.removeCallbacks(poll)
        main.postDelayed(poll, 15 * 60_000L)
        if (settingsOpened) {
            settingsOpened = false
            if (pm.canRequestPackageInstalls()) ready?.let { install(it) }
            else toast("Install permission is off. Tap Updates to retry.")
        } else if (pending != null && !busy) {
            present()
        } else if (System.currentTimeMillis() - prefs.getLong("checked", 0) !in 0L..60_000L) {
            check(false)
        }
    }

    fun onStop() {
        foreground = false
        main.removeCallbacks(poll)
        tts?.stop()
    }

    fun close() {
        foreground = false
        main.removeCallbacks(poll)
        tts?.shutdown()
        dialog?.dismiss()
        io.shutdownNow()
    }

    private fun toast(message: String) {
        if (foreground) Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
    }

    private fun <T> runIO(manual: Boolean, stage: String, work: () -> T, done: (T) -> Unit) {
        if (busy) {
            if (manual) toast("Update check or download in progress")
            return
        }
        busy = true
        io.execute {
            val result = runCatching(work)
            activity.runOnUiThread {
                if (!activity.isDestroyed && !activity.isFinishing) {
                    busy = false
                    result.onSuccess(done).onFailure { error -> if (manual && foreground) {
                        val detail = when (error) {
                            is java.net.UnknownHostException -> "Host lookup failed"
                            is java.net.SocketTimeoutException -> "Connection timed out"
                            is javax.net.ssl.SSLException -> "Secure connection failed"
                            is org.json.JSONException -> "Unexpected release information"
                            else -> error.message?.substringBefore('?')?.take(100) ?: error.javaClass.simpleName
                        }
                        AlertDialog.Builder(activity).setTitle("$stage failed").setMessage(detail)
                            .setPositiveButton("OK", null).setNeutralButton("Open releases") { _, _ ->
                                runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repo + "/latest"))) }
                            }.show()
                    } }
                }
            }
        }
    }

    fun check(manual: Boolean) {
        if (manual && pending != null && !busy) { present(); return }
        if (manual) toast("Checking Proton updates…")
        runIO(manual, "Update check", {
            val json = readAsset(null, "proton.json") { source ->
                val bytes = java.io.ByteArrayOutputStream()
                val block = ByteArray(2048)
                var n = source.read(block)
                while (n >= 0) {
                    require(bytes.size() + n <= 8192)
                    bytes.write(block, 0, n)
                    n = source.read(block)
                }
                JSONObject(bytes.toString("UTF-8"))
            }
            require(json.getString("package") == activity.packageName)
            val offer = Offer(json.getInt("code"), json.getLong("bytes"), json.getString("sha256"), json.getString("notes").take(320), json.optString("hi").take(320))
            require(offer.code > 0 && offer.bytes in 1L..160_000_000L && offer.sha.matches(Regex("[a-f0-9]{64}")))
            offer
        }) { offer ->
            prefs.edit().putLong("checked", System.currentTimeMillis()).apply()
            if (offer.code > version(installed)) { pending = offer; present() }
            else if (manual) toast("Up to date · build " + version(installed))
        }
    }

    private fun present() {
        val offer = pending ?: return
        if (!foreground || dialog?.isShowing == true) return
        dialog = AlertDialog.Builder(activity).setTitle("Proton update")
            .setMessage("Build " + offer.code + " is available (" + ((offer.bytes + 999999) / 1000000) + " MB).\n\n" + offer.hindi.ifBlank { offer.notes })
            .setNegativeButton("Later") { _, _ -> pending = null }
            .setPositiveButton("Update") { _, _ -> download(offer) }.create().also { it.show() }
        announce(offer)
    }

    private fun announce(offer: Offer) {
        if (!foreground || pending?.code != offer.code || dialog?.isShowing != true ||
            prefs.getInt("spoken", 0) >= offer.code) return
        if (tts == null) {
            tts = TextToSpeech(activity.applicationContext) { result ->
                main.post {
                    speechReady = result == TextToSpeech.SUCCESS
                    if (speechReady && foreground) pending?.let { announce(it) }
                }
            }
            return
        }
        val engine = tts ?: return
        if (!speechReady) return
        val voices = engine.voices.orEmpty().filter { !it.isNetworkConnectionRequired &&
            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
        val voice = voices.firstOrNull { it.locale.language == "hi" }
            ?: voices.firstOrNull { it.locale.language == Locale.ENGLISH.language } ?: return
        if (engine.setVoice(voice) != TextToSpeech.SUCCESS) return
        val text = if (voice.locale.language == "hi")
            "सर, मेरे सिस्टम में अपडेट आया है। " + offer.hindi.ifBlank { offer.notes } + "। क्या मैं अपडेट करूँ?"
        else "Sir, a Proton update is available. " + offer.notes + ". Shall I update?"
        if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "proton-" + offer.code) == TextToSpeech.SUCCESS)
            prefs.edit().putInt("spoken", offer.code).apply()
    }

    private fun download(offer: Offer) {
        toast("Downloading build " + offer.code + "…")
        runIO(true, "APK download", {
            kotlin.check(folder.isDirectory || folder.mkdirs()) { "Cannot create update folder" }
            val target = File(folder, "proton-" + offer.code + ".apk")
            if (!target.exists() || !verified(target, offer)) {
                val tmp = File.createTempFile("download-", ".apk", folder)
                try {
                    readAsset(offer.code, "CORNOL-GEXOR.apk") { source ->
                        tmp.outputStream().use { out ->
                            var total = 0L
                            val b = ByteArray(64 * 1024)
                            var n = source.read(b)
                            while (n >= 0) {
                                if (Thread.currentThread().isInterrupted) throw IOException("Cancelled")
                                total += n
                                require(total <= offer.bytes)
                                out.write(b, 0, n)
                                n = source.read(b)
                            }
                        }
                    }
                    require(verified(tmp, offer)) { "APK integrity, version or signature mismatch" }
                    kotlin.check(tmp.renameTo(target)) { "Cannot save verified APK" }
                } finally { tmp.delete() }
            }
            folder.listFiles()?.filter { it != target && it.name.startsWith("proton-") && it.extension == "apk" }?.forEach { it.delete() }
            target
        }) { apk ->
            ready = apk
            if (foreground) install(apk)
        }
    }

    private fun verified(apk: File, offer: Offer): Boolean {
        if (apk.length() != offer.bytes) return false
        val digest = MessageDigest.getInstance("SHA-256")
        apk.inputStream().use { input ->
            val b = ByteArray(65536)
            var n = input.read(b)
            while (n >= 0) { digest.update(b, 0, n); n = input.read(b) }
        }
        if (digest.digest().joinToString("") { "%02x".format(it) } != offer.sha) return false
        val info = pm.getPackageArchiveInfo(apk.path, signatureFlags()) ?: return false
        val ours = signatures(installed)
        return info.packageName == activity.packageName && version(info) == offer.code.toLong() &&
            version(info) > version(installed) && ours.isNotEmpty() && signatures(info) == ours
    }

    private fun install(apk: File) {
        try {
            if (!pm.canRequestPackageInstalls()) {
                settingsOpened = true
                activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + activity.packageName)))
                return
            }
            val uri = FileProvider.getUriForFile(activity, activity.packageName + ".updates", apk)
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            intent.clipData = ClipData.newRawUri("Proton update", uri)
            pending = null
            activity.startActivity(intent)
        } catch (e: RuntimeException) {
            settingsOpened = false
            toast("Could not open Android installer. Tap Updates to retry.")
        }
    }

    private fun <T> readAsset(code: Int?, name: String, read: (java.io.InputStream) -> T): T {
        val direct = if (code == null) "$repo/latest/download/$name" else "$repo/download/proton-$code/$name"
        try {
            return readHttps(direct, read = read)
        } catch (e: IOException) {
            if (Thread.currentThread().isInterrupted) throw e
        }
        val api = "https://api.github.com/repos/sabbuchouhan1199-hub/SABBU-GESTURE-LAB-"
        val release = if (code == null) "latest" else "tags/proton-$code"
        val assets = readHttps("$api/releases/$release") { stream ->
            val buf = ByteArray(8192)
            val out = java.io.ByteArrayOutputStream()
            while (true) {
                val n = stream.read(buf)
                if (n < 0) break
                require(out.size() + n <= 262144) { "Release information too large" }
                out.write(buf, 0, n)
            }
            JSONObject(out.toString("UTF-8")).getJSONArray("assets")
        }
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            if (asset.getString("name") == name) {
                val id = asset.getLong("id")
                return readHttps("$api/releases/assets/$id", "application/octet-stream", read)
            }
        }
        throw IOException("Release asset missing: $name")
    }

    private fun <T> readHttps(address: String, accept: String = "*/*", read: (java.io.InputStream) -> T): T {
        var url = URL(address)
        repeat(6) {
            require(url.protocol == "https" && url.userInfo == null && url.port in listOf(-1, 443))
            if (url.host != "github.com" && url.host != "api.github.com" && !url.host.endsWith(".githubusercontent.com")) throw IOException("Unexpected download host")
            val conn = url.openConnection() as HttpsURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.useCaches = false
                conn.setRequestProperty("Accept", accept)
                conn.connectTimeout = 8000
                conn.readTimeout = 20000
                conn.setRequestProperty("User-Agent", "Proton-Android")
                when (conn.responseCode) {
                    200 -> return conn.inputStream.use(read)
                    301, 302, 303, 307, 308 -> url = URL(url, conn.getHeaderField("Location") ?: throw IOException("Missing redirect"))
                    else -> throw IOException("HTTP " + conn.responseCode)
                }
            } finally { conn.disconnect() }
        }
        throw IOException("Too many redirects")
    }
}
