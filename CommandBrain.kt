package com.jarvis.assistant

import android.content.Context
import android.content.Intent
import android.os.BatteryManager

/**
 * On-device command brain: maps natural speech to actions.
 * Extendable with an AI API (see Brain.kt note in README).
 */
class CommandBrain(private val ctx: Context) {

    data class Result(val reply: String, val action: (suspend () -> Unit)? = null)

    private val device by lazy { DeviceActions(ctx) }

    fun handle(raw: String): Result {
        val t = raw.lowercase().trim().replace(Regex("[.!?,]"), "")
        val appRegex = Regex("""(?:open|launch|start|go to)\s+(.+)$""")

        /* --- open any installed app --- */
        appRegex.find(t)?.let { m ->
            val spoken = m.groupValues[1].trim()
            val app = device.findApp(spoken)
            return Result("Opening ${app?.second ?: spoken}.") {
                if (app != null) device.launchApp(app.first)
            }
        }

        /* --- calls --- */
        Regex("""(?:call|dial)\s+(.+)""").find(t)?.let { m ->
            val num = m.groupValues[1].replace(Regex("[^+\\d]"), "")
            if (num.length >= 3) return Result("Calling $num.") { device.call(num) }
        }

        /* --- sms --- */
        Regex("""(?:text|message|sms)\s+(?:to\s+)?([+\d][\d\s]{5,})\s*(?:saying|that says|about)?\s*(.*)""")
            .find(t)?.let { m ->
                val num = m.groupValues[1].replace(" ", "")
                val body = m.groupValues[2].takeIf { it.isNotBlank() }
                return Result("Opening message to $num.") { device.sms(num, body) }
            }

        /* --- screen control (requires Accessibility enabled) --- */
        if (t.contains("what") && (t.contains("screen") || t.contains("read"))) {
            val svc = JarvisAccessibilityService.instance
            return if (svc != null) Result("Reading your screen:\n" + svc.readScreen())
            else Result("Screen reading needs Accessibility permission. Enable it in Settings → Accessibility → JARVIS.")
        }
        Regex("""tap (?:on )?(?:the )?(.+)""").find(t)?.let { m ->
            val svc = JarvisAccessibilityService.instance
                ?: return Result("Enable Accessibility permission first for touch control.")
            val label = m.groupValues[1].trim()
            val ok = svc.tapOnText(label)
            return Result(if (ok) "Tapping “$label”." else "Couldn't find “$label” on screen.")
        }
        when {
            t.contains("scroll down") -> { JarvisAccessibilityService.instance?.swipe(0.5f, 0.7f, 0.3f); return Result("Scrolling down.") }
            t.contains("scroll up") -> { JarvisAccessibilityService.instance?.swipe(0.5f, 0.3f, 0.7f); return Result("Scrolling up.") }
            t.contains("go back") -> { JarvisAccessibilityService.instance?.goBack(); return Result("Going back.") }
            t.contains("go home") -> { JarvisAccessibilityService.instance?.goHome(); return Result("Home.") }
            t.contains("recent apps") -> { JarvisAccessibilityService.instance?.openRecents(); return Result("Recent apps.") }
        }

        /* --- search / play --- */
        Regex("""(?:search for|google|look up)\s+(.+)""").find(t)?.let { m ->
            val q = m.groupValues[1]; return Result("Searching for $q.") { device.webSearch(q) }
        }
        Regex("""play\s+(.+)""").find(t)?.let { m ->
            val q = m.groupValues[1].replace("on youtube", "").trim()
            return Result("Playing $q.") { device.web("https://www.youtube.com/results?search_query=" + android.net.Uri.encode(q)) }
        }
        Regex("""(?:navigate|directions) to\s+(.+)""").find(t)?.let { m ->
            val p = m.groupValues[1]; return Result("Navigating to $p.") { device.navigateTo(p) }
        }
        Regex("""open (?:url|website) (.+)""").find(t)?.let { m ->
            val u = m.groupValues[1]; return Result("Opening $u.") { device.web(u) }
        }

        /* --- hardware --- */
        when {
            t.contains("flashlight") || t.contains("torch") -> {
                val on = device.toggleTorch()
                return Result(if (on) "Flashlight on." else "Flashlight off.")
            }
            t.contains("volume up") -> { device.volumeUp(); return Result("Volume up.") }
            t.contains("volume down") -> { device.volumeDown(); return Result("Volume down.") }
            t.contains("mute") -> { device.mute(); return Result("Muted.") }
            t.contains("brightness") -> { device.openBrightnessSettings(); return Result("Opening brightness settings.") }
        }

        /* --- status --- */
        if (t.contains("battery")) {
            val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            return Result("Battery is at $pct percent.")
        }
        if (t.contains("time")) return Result("It's ${java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()).format(java.util.Date())}.")
        if (t.contains("date") || t.contains("day")) return Result("Today is ${java.text.SimpleDateFormat("EEEE, d MMMM yyyy", java.util.Locale.getDefault()).format(java.util.Date())}.")

        if (t.contains("who are you")) return Result("I am JARVIS — your personal device assistant with full control. Try “open Spotify”, “read my screen”, “tap send”, or ask me anything.")
        if (t.contains("hello") || t.contains("hi jarvis") || t == "hi") return Result("At your service, sir. What do you need?")
        if (t.contains("thank")) return Result("Always a pleasure, sir.")
        if (t.contains("share")) {
            val body = t.removePrefix("share").trim(); if (body.isNotBlank()) return Result("Sharing.") { device.share(body) }
        }

        return Result(
            "I can: open any app, call or text, navigate, search, control the torch and volume, " +
            "read and tap your screen (with Accessibility on), and chat. What shall I do?"
        )
    }
}
