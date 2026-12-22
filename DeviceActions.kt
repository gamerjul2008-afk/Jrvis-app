package com.jarvis.assistant

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings

/**
 * Device actions JARVIS can perform: apps, calls, SMS, torch, volume,
 * launch intents — the "full control" layer accessible without root.
 */
class DeviceActions(private val ctx: Context) {

    private var torchOn = false
    private var torchCamId: String? = null

    /* ---------- App launching (ANY installed app) ---------- */

    fun installedApps(): List<Pair<String, String>> {
        val pm = ctx.packageManager
        return pm.getInstalledPackages(0)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .map { it.packageName to (it.applicationInfo?.loadLabel(pm)?.toString() ?: it.packageName) }
            .sortedBy { it.second }
    }

    /** Fuzzy: match spoken name against installed app labels. */
    fun findApp(spoken: String): Pair<String, String>? {
        val s = spoken.lowercase().trim()
        val apps = installedApps()
        return apps.firstOrNull { it.second.lowercase() == s }
            ?: apps.firstOrNull { it.second.lowercase().contains(s) }
            ?: apps.firstOrNull { it.first.contains(s.replace(" ", "")) }
    }

    fun launchApp(pkg: String): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        return true
    }

    /* ---------- Communication ---------- */

    fun call(number: String) {
        ctx.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$number"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun dial(number: String) {
        ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun sms(number: String, body: String? = null) {
        val uri = if (body != null) "smsto:$number?body=${Uri.encode(body)}" else "smsto:$number"
        ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse(uri))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun web(url: String) {
        val u = if (!url.startsWith("http")) "https://$url" else url
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun webSearch(q: String) {
        ctx.startActivity(Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", q)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun navigateTo(place: String) {
        ctx.startActivity(Intent(Intent.ACTION_VIEW,
            Uri.parse("geo:0,0?q=${Uri.encode(place)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun share(text: String) {
        ctx.startActivity(Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text)
            }, "Share via").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /* ---------- Hardware ---------- */

    fun toggleTorch(): Boolean {
        val cm = ctx.getSystemService(CameraManager::class.java)
        val id = torchCamId ?: cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return false
        torchCamId = id
        torchOn = !torchOn
        cm.setTorchMode(id, torchOn)
        return torchOn
    }

    fun volumeUp() { audio().adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0) }
    fun volumeDown() { audio().adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0) }
    fun mute() { audio().adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0) }
    private fun audio() = ctx.getSystemService(AudioManager::class.java)

    fun openBrightnessSettings() {
        ctx.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
