# JARVIS — Full-Control Android AI Assistant

Voice assistant with **real device control**: opens any installed app, reads the
screen, taps/scrolls for you, calls, texts, torch, volume, and more.

## Build & Install (5 minutes)

1. Install **Android Studio** (free): https://developer.android.com/studio
2. Unzip this folder → **Open** project in Android Studio → let Gradle sync (~2 min)
3. On your phone: enable **Developer options → USB debugging**, connect via USB
4. Press **▶ Run** — JARVIS installs and launches on your phone
   *(No phone? Emulator works too, minus torch/calls.)*

## Unlock full power (required for screen reading & control)

On your phone: **Settings → Accessibility → JARVIS → Allow**.
This single permission enables:
- 📖 `read my screen` — JARVIS reads text from ANY open app
- 👆 `tap Send` / `tap Play` — JARVIS taps real UI elements by name
- 🖱️ `scroll down / up`, `go back`, `go home`, `recent apps`

Also grant **Microphone** when prompted, and (optionally) Phone/SMS if you want
direct dialing without the dialer UI.

## Wake word — "Hey Jarvis"

Tap the **🔊** button in the app header to arm the always-listening wake word.
A persistent "JARVIS is awake" notification appears; the service keeps
listening even when the app is closed. Say **"Hey Jarvis"**, pause, then your
command — e.g. *"Hey Jarvis … open WhatsApp"*, *"Hey Jarvis … what's the
battery"*. Tap **⏻** to disarm. On Android 13+ also allow the notification
permission when prompted (required for the foreground service to stay alive).
Battery tip: the recognizer loop restarts every ~4.5 s and pauses during phone
calls/screen-off on some OEMs — battery-optimization exemption
(Settings → Battery → Unrestricted, for JARVIS) makes it rock solid.

## Voice commands

| Say | Effect |
|---|---|
| **"Hey Jarvis…" + command** | Wake word — hands-free from anywhere (tap 🔊 to arm) |
| "open WhatsApp" / "open spotify" | Launches ANY installed app (fuzzy-matched) |
| "call 9876543210" | Direct call |
| "text 9876543210 saying I'm late" | Opens SMS with body pre-filled |
| "read my screen" | Reads visible text from current app |
| "tap the send button" | Taps matching on-screen element |
| "scroll down / up" · "go back" · "go home" | Navigation gestures |
| "play lofi" | YouTube search & play |
| "navigate to airport" | Google Maps navigation |
| "search for best laptops" | Google search |
| "flashlight" · "volume up" · "mute" | Hardware controls |
| "what's the battery" · "time" · "date" | Status queries |

Tap the glowing core **or** type — both work.

## Adding a real AI brain (optional)

The on-device brain handles all device commands offline. For open-world
conversation, plug an LLM into `CommandBrain.handle()` — in the final fallback,
call your API (e.g. OpenAI/Gemini) with the transcript and `reply` with the
response, falling back to the built-in string when offline. The INTERNET
permission is already declared.

## Notes

- Min Android 8.0 (26), target 14 (34). Kotlin + Jetpack Compose.
- Play Store review would question the Accessibility permission; for personal
  sideloading it's fine. Never distribute screen-reading apps without disclosure.
- If "open X" can't find an app, it may be a system-only package without a
  launcher activity — normal Android behavior.
