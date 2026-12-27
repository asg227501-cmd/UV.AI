package com.example.services

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.ContactsContract
import android.util.Xml
import androidx.core.content.ContextCompat
import com.example.data.AppRepository
import com.example.data.CharacterId
import com.example.data.EmotionMode
import com.example.data.SecurePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String
)

/**
 * Executes all Gemini Live voice tools against real Android APIs and web feeds.
 * Always returns truthful structured confirmation (`status`, `confirmed`).
 */
class VoiceToolExecutor(
    private val context: Context,
    private val repository: AppRepository,
    private val prefs: SecurePrefs,
    private val httpClient: OkHttpClient,
    private val alarmManager: ScheduledAlarmManager
) {
    var onCharacterSwitchRequested: ((CharacterId) -> Unit)? = null
    var onEmotionSwitchRequested: ((EmotionMode) -> Unit)? = null

    suspend fun execute(name: String, args: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        try {
            when (name) {
                "get_current_time_and_date" -> getTimeAndDate()
                "get_battery_level" -> getBatteryLevel()
                "set_torch" -> setTorch(args.optBoolean("enabled", true))
                "open_app" -> openApp(args.optString("app_name"))
                "get_weather" -> getWeather(args.optString("city_hint"))
                "google_maps" -> openGoogleMaps(
                    mode = args.optString("mode", "search"),
                    query = args.optString("query"),
                    travelMode = args.optString("travel_mode", "driving")
                )
                "get_latest_news" -> getLatestNews(
                    topic = args.optString("topic"),
                    language = args.optString("language", "en")
                )
                "send_whatsapp_message" -> sendWhatsAppMessage(
                    contactName = args.optString("contact_name"),
                    message = args.optString("message")
                )
                "whatsapp_call" -> startWhatsAppCall(
                    contactName = args.optString("contact_name"),
                    callType = args.optString("call_type", "voice")
                )
                "schedule_whatsapp_message" -> scheduleWhatsAppMessage(args)
                "list_scheduled_messages" -> listScheduledMessages()
                "cancel_scheduled_message" -> cancelScheduledMessage(args)
                "play_youtube" -> playYouTube(args.optString("query"))
                "scroll_screen" -> scrollScreen(args.optString("direction", "down"))
                "remember_fact" -> rememberFact(args.optString("key"), args.optString("value"))
                "forget_fact" -> forgetFact(args.optString("query"))
                "list_facts" -> listFacts()
                "switch_character" -> switchCharacter(args.optString("character_name"))
                "set_emotion" -> setEmotion(args.optString("emotion"))
                else -> errorJson("Unknown tool: $name")
            }
        } catch (e: Exception) {
            repository.log("ERROR", "Tool:$name", e.message ?: "Unexpected failure")
            errorJson(e.localizedMessage ?: "Tool execution failed")
        }
    }

    private fun getTimeAndDate(): JSONObject {
        val now = Date()
        val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        val date = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(now)
        val day = SimpleDateFormat("EEEE", Locale.getDefault()).format(now)
        val tz = TimeZone.getDefault().id
        return okJson()
            .put("time", time)
            .put("date", date)
            .put("day", day)
            .put("timezone", tz)
    }

    private fun getBatteryLevel(): JSONObject {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val charging = bm.isCharging
        return okJson()
            .put("percentage", pct)
            .put("is_charging", charging)
    }

    private fun setTorch(enabled: Boolean): JSONObject {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = cm.cameraIdList.firstOrNull { id ->
            val chars = cm.getCameraCharacteristics(id)
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
            hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
        } ?: cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return errorJson("No flashlight hardware found on this device")

        return try {
            cm.setTorchMode(cameraId, enabled)
            okJson()
                .put("torch_enabled", enabled)
                .put("message", if (enabled) "Torch turned ON" else "Torch turned OFF")
        } catch (e: Exception) {
            errorJson("Could not control torch: ${e.message}")
        }
    }

    private fun openApp(appName: String): JSONObject {
        if (appName.isBlank()) return errorJson("App name is empty")
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcherIntent, 0)
        val target = appName.trim().lowercase()

        val exact = apps.firstOrNull {
            it.loadLabel(pm).toString().trim().lowercase() == target
        }
        val partial = exact ?: apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase().contains(target) ||
                it.activityInfo.packageName.lowercase().contains(target)
        }

        if (partial == null) {
            return errorJson("App '$appName' is not installed on this device.")
        }
        val launch = pm.getLaunchIntentForPackage(partial.activityInfo.packageName)
            ?: return errorJson("Cannot launch '${partial.loadLabel(pm)}'")
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        val resolvedName = partial.loadLabel(pm).toString()
        return okJson()
            .put("app_name", resolvedName)
            .put("package_name", partial.activityInfo.packageName)
    }

    @SuppressLint("MissingPermission")
    private fun getWeather(cityHint: String): JSONObject {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            return permissionJson("Location permission is required for live GPS weather. Ask the user to grant Location in Settings.")
        }

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val location: Location? = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            try {
                lm.getLastKnownLocation(provider)
            } catch (_: Exception) {
                null
            }
        }.maxByOrNull { it.time }

        if (location == null) {
            return errorJson("GPS location is currently unavailable. Please turn on Location services and try again.")
        }

        val url = "https://api.open-meteo.com/v1/forecast?latitude=${location.latitude}&longitude=${location.longitude}&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code&timezone=auto"
        val req = Request.Builder().url(url).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return errorJson("Open-Meteo request failed (HTTP ${resp.code})")
            }
            val body = resp.body?.string().orEmpty()
            val json = JSONObject(body)
            val current = json.getJSONObject("current")
            val code = current.optInt("weather_code", -1)
            return okJson()
                .put("latitude", location.latitude)
                .put("longitude", location.longitude)
                .put("city_hint", cityHint)
                .put("temperature_c", current.optDouble("temperature_2m"))
                .put("humidity_percent", current.optInt("relative_humidity_2m"))
                .put("wind_kmh", current.optDouble("wind_speed_10m"))
                .put("condition", describeWmoCode(code))
        }
    }

    private fun describeWmoCode(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Moderate weather"
    }

    private fun openGoogleMaps(mode: String, query: String, travelMode: String): JSONObject {
        if (query.isBlank()) return errorJson("Destination or search query is empty")
        val uri = if (mode.equals("directions", ignoreCase = true)) {
            val tm = when (travelMode.lowercase()) {
                "walking", "walk" -> "w"
                "bicycling", "bike", "cycling" -> "b"
                else -> "d"
            }
            Uri.parse("google.navigation:q=${Uri.encode(query)}&mode=$tm")
        } else {
            Uri.parse("geo:0,0?q=${Uri.encode(query)}")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            `package` = "com.google.android.apps.maps"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(
                if (mode.equals("directions", ignoreCase = true))
                    "https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(query)}"
                else
                    "https://www.google.com/maps/search/?api=1&query=${Uri.encode(query)}"
            )
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        return if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            okJson().put("mode", mode).put("query", query).put("opened", "Google Maps app")
        } else {
            context.startActivity(fallback)
            okJson().put("mode", mode).put("query", query).put("opened", "Google Maps web")
        }
    }

    private fun getLatestNews(topic: String, language: String): JSONObject {
        val lang = language.lowercase()
        val localeParams = when {
            lang.startsWith("gu") -> "hl=gu&gl=IN&ceid=IN:gu"
            lang.startsWith("hi") -> "hl=hi&gl=IN&ceid=IN:hi"
            else -> "hl=en-IN&gl=IN&ceid=IN:en"
        }
        val url = if (topic.isBlank()) {
            "https://news.google.com/rss?$localeParams"
        } else {
            "https://news.google.com/rss/search?q=${Uri.encode(topic)}&$localeParams"
        }

        val req = Request.Builder().url(url).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return errorJson("Google News RSS failed (HTTP ${resp.code})")
            }
            val xml = resp.body?.string().orEmpty()
            val headlines = parseRssTitles(xml, maxItems = 6)
            val arr = JSONArray()
            headlines.forEach { arr.put(it) }
            return okJson()
                .put("topic", topic.ifBlank { "Top Headlines" })
                .put("count", headlines.size)
                .put("headlines", arr)
        }
    }

    private fun parseRssTitles(xml: String, maxItems: Int): List<String> {
        val titles = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        var insideItem = false
        var insideTitle = false
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && titles.size < maxItems) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "item" -> insideItem = true
                        "title" -> if (insideItem) insideTitle = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideItem && insideTitle) {
                        val t = parser.text.trim()
                        if (t.isNotEmpty()) titles.add(t)
                        insideTitle = false
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item") insideItem = false
                    if (parser.name == "title") insideTitle = false
                }
            }
            eventType = parser.next()
        }
        return titles
    }

    private fun findContacts(query: String): Pair<String?, List<ContactMatch>> {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            return "Contacts permission is required. Please grant READ_CONTACTS in Settings." to emptyList()
        }
        val cleanQuery = query.trim().lowercase()
        val results = mutableMapOf<String, ContactMatch>()
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$cleanQuery%"),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )
        cursor?.use {
            val nameIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (it.moveToNext()) {
                val displayName = it.getString(nameIdx)?.trim() ?: continue
                val number = it.getString(numIdx)?.trim() ?: continue
                val key = displayName.lowercase()
                if (!results.containsKey(key)) {
                    results[key] = ContactMatch(displayName, number)
                }
            }
        }
        // Check exact match first if multiple share substring
        val allMatches = results.values.toList()
        val exactMatches = allMatches.filter { it.displayName.lowercase() == cleanQuery }
        return if (exactMatches.size == 1) null to exactMatches else null to allMatches
    }

    private fun normalizePhoneDigits(raw: String): String {
        val digits = raw.replace(Regex("[^0-9]"), "")
        return if (digits.length == 10) "91$digits" else digits
    }

    private fun sendWhatsAppMessage(contactName: String, message: String): JSONObject {
        if (contactName.isBlank() || message.isBlank()) {
            return errorJson("Both contact_name and message are required.")
        }
        val (permErr, matches) = findContacts(contactName)
        if (permErr != null) return permissionJson(permErr)
        if (matches.isEmpty()) return errorJson("No contact found matching '$contactName'.")
        if (matches.size > 1) {
            return multipleMatchesJson(contactName, matches)
        }

        val contact = matches.first()
        val phone = normalizePhoneDigits(contact.phoneNumber)
        val waUrl = "https://api.whatsapp.com/send?phone=$phone&text=${Uri.encode(message)}"
        val a11yEnabled = UvAccessibilityService.isServiceEnabled(context)
        if (a11yEnabled) {
            UvAccessibilityService.armCommand(PendingAccessibilityAction.WHATSAPP_SEND)
        }

        val launched = launchWhatsAppUrl(waUrl)
        if (!launched) {
            UvAccessibilityService.clearCommand()
            return errorJson("WhatsApp is not installed or could not be opened.")
        }
        repository.postNotification("WhatsApp message prepared", "To ${contact.displayName}: $message")
        return okJson()
            .put("contact_name", contact.displayName)
            .put("auto_send_armed", a11yEnabled)
            .put("message", if (a11yEnabled) "WhatsApp opened and Accessibility Send armed." else "WhatsApp opened with draft message. Enable Accessibility Service in Settings to press Send automatically.")
    }

    private fun startWhatsAppCall(contactName: String, callType: String): JSONObject {
        if (contactName.isBlank()) return errorJson("contact_name is required.")
        val isVideo = callType.equals("video", ignoreCase = true)
        val (permErr, matches) = findContacts(contactName)
        if (permErr != null) return permissionJson(permErr)
        if (matches.isEmpty()) return errorJson("No contact found matching '$contactName'.")
        if (matches.size > 1) {
            return multipleMatchesJson(contactName, matches)
        }

        val contact = matches.first()
        val phone = normalizePhoneDigits(contact.phoneNumber)
        val a11yEnabled = UvAccessibilityService.isServiceEnabled(context)
        if (a11yEnabled) {
            UvAccessibilityService.armCommand(
                if (isVideo) PendingAccessibilityAction.WHATSAPP_VIDEO_CALL
                else PendingAccessibilityAction.WHATSAPP_VOICE_CALL
            )
        }

        val launched = launchWhatsAppUrl("https://api.whatsapp.com/send?phone=$phone")
        if (!launched) {
            UvAccessibilityService.clearCommand()
            return errorJson("WhatsApp is not installed or could not be opened.")
        }
        return okJson()
            .put("contact_name", contact.displayName)
            .put("call_type", if (isVideo) "video" else "voice")
            .put("auto_call_armed", a11yEnabled)
            .put("message", if (a11yEnabled) "Opening WhatsApp chat and tapping ${if (isVideo) "video" else "voice"} call." else "WhatsApp chat opened. Enable Accessibility Service in Settings to tap the call button automatically.")
    }

    private fun launchWhatsAppUrl(url: String): Boolean {
        val packages = listOf("com.whatsapp", "com.whatsapp.w4b")
        for (pkg in packages) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                `package` = pkg
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                return true
            }
        }
        val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(fallback)
            true
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun scheduleWhatsAppMessage(args: JSONObject): JSONObject {
        val contactName = args.optString("contact_name")
        val message = args.optString("message")
        if (contactName.isBlank() || message.isBlank()) {
            return errorJson("contact_name and message are required.")
        }
        val (permErr, matches) = findContacts(contactName)
        if (permErr != null) return permissionJson(permErr)
        if (matches.isEmpty()) return errorJson("No contact found matching '$contactName'.")
        if (matches.size > 1) return multipleMatchesJson(contactName, matches)

        val iso = args.optString("scheduled_time_iso")
        val delayMinutes = args.optDouble("delay_minutes", -1.0)
        val triggerMillis = when {
            iso.isNotBlank() -> parseIsoTime(iso) ?: return errorJson("Invalid ISO date-time '$iso'.")
            delayMinutes > 0 -> System.currentTimeMillis() + (delayMinutes * 60_000L).toLong()
            else -> return errorJson("Provide scheduled_time_iso or delay_minutes.")
        }
        if (triggerMillis <= System.currentTimeMillis() + 5_000L) {
            return errorJson("Scheduled time must be in the future.")
        }

        val contact = matches.first()
        val saved = repository.addScheduledMessage(
            contactName = contact.displayName,
            phoneNumber = normalizePhoneDigits(contact.phoneNumber),
            message = message,
            scheduledTimeMillis = triggerMillis
        )
        val alarmSet = alarmManager.schedule(saved)
        if (!alarmSet) {
            repository.updateScheduledStatus(saved.id, "FAILED")
            return errorJson("Saved record but failed to register Android alarm.")
        }
        val readable = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(triggerMillis))
        repository.postNotification("WhatsApp scheduled", "To ${contact.displayName} at $readable")
        return okJson()
            .put("id", saved.id)
            .put("contact_name", contact.displayName)
            .put("scheduled_for", readable)
            .put("persisted_for_reboot", true)
    }

    private fun parseIsoTime(iso: String): Long? {
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm"
        )
        for (p in patterns) {
            try {
                val parsed = SimpleDateFormat(p, Locale.getDefault()).parse(iso.trim())
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    private suspend fun listScheduledMessages(): JSONObject {
        val items = repository.getPendingScheduledMessages()
        val arr = JSONArray()
        val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        items.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("contact_name", it.contactName)
                    .put("message", it.message)
                    .put("scheduled_for", fmt.format(Date(it.scheduledTimeMillis)))
                    .put("status", it.status)
            )
        }
        return okJson().put("count", items.size).put("scheduled_messages", arr)
    }

    private suspend fun cancelScheduledMessage(args: JSONObject): JSONObject {
        val id = args.optLong("message_id", -1L)
        val name = args.optString("contact_name")
        val target = if (id > 0L) {
            repository.getScheduledMessageById(id)
        } else if (name.isNotBlank()) {
            repository.getPendingScheduledMessages().firstOrNull {
                it.contactName.lowercase().contains(name.lowercase())
            }
        } else null

        if (target == null) return errorJson("No matching scheduled WhatsApp message found.")
        alarmManager.cancel(target.id)
        repository.updateScheduledStatus(target.id, "CANCELLED")
        return okJson()
            .put("cancelled_id", target.id)
            .put("contact_name", target.contactName)
    }

    private fun playYouTube(query: String): JSONObject {
        if (query.isBlank()) return errorJson("YouTube query is empty.")
        val a11yEnabled = UvAccessibilityService.isServiceEnabled(context)
        if (a11yEnabled) {
            UvAccessibilityService.armCommand(PendingAccessibilityAction.YOUTUBE_OPEN_FIRST_NON_AD)
        }
        val ytUrl = "https://www.youtube.com/results?search_query=${Uri.encode(query)}"
        val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(ytUrl)).apply {
            `package` = "com.google.android.youtube"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(ytUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            if (appIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(appIntent)
            } else {
                context.startActivity(fallback)
            }
            okJson()
                .put("query", query)
                .put("auto_open_first_non_ad", a11yEnabled)
                .put("message", if (a11yEnabled) "Opened YouTube search and armed Accessibility to click first non-ad video." else "Opened YouTube search results. Enable Accessibility Service to open the first non-ad video automatically.")
        } catch (e: Exception) {
            UvAccessibilityService.clearCommand()
            errorJson("Failed to open YouTube: ${e.message}")
        }
    }

    private fun scrollScreen(direction: String): JSONObject {
        if (!UvAccessibilityService.isServiceEnabled(context)) {
            return permissionJson("Accessibility Service is disabled. Enable UV.ai Accessibility in Settings to scroll.")
        }
        val scrollDown = !direction.equals("up", ignoreCase = true)
        val ok = UvAccessibilityService.scroll(scrollDown)
        return if (ok) {
            okJson().put("direction", if (scrollDown) "down" else "up")
        } else {
            errorJson("Could not perform scroll gesture.")
        }
    }

    private suspend fun rememberFact(key: String, value: String): JSONObject {
        if (key.isBlank() || value.isBlank()) return errorJson("Both key and value are required.")
        val saved = repository.rememberFact(key, value)
        return okJson().put("id", saved.id).put("key", saved.factKey).put("value", saved.factValue)
    }

    private suspend fun forgetFact(query: String): JSONObject {
        if (query.isBlank()) return errorJson("query is required.")
        val deleted = repository.forgetFactMatching(query)
        return okJson().put("deleted_count", deleted).put("query", query)
    }

    private suspend fun listFacts(): JSONObject {
        val all = repository.getAllMemories()
        val arr = JSONArray()
        all.forEach {
            arr.put(JSONObject().put("id", it.id).put("key", it.factKey).put("value", it.factValue))
        }
        return okJson().put("count", all.size).put("facts", arr)
    }

    private fun switchCharacter(characterName: String): JSONObject {
        val target = prefs.findCharacterByVoiceName(characterName)
            ?: return errorJson("Unknown character '$characterName'. Available: UV.ai, Radha, Keshvi.")
        prefs.setActiveCharacter(target)
        onCharacterSwitchRequested?.invoke(target)
        val profile = prefs.settings.value.characters[target]
        return okJson()
            .put("character_id", target.name)
            .put("character_name", profile?.name ?: target.defaultName)
            .put("voice", profile?.voice ?: target.defaultVoice)
    }

    private fun setEmotion(rawEmotion: String): JSONObject {
        val mode = EmotionMode.fromRaw(rawEmotion)
            ?: return errorJson("Unknown emotion '$rawEmotion'. Available: ANGRY, GIRLFRIEND, FUNNY, NORMAL.")
        prefs.setEmotionMode(mode)
        onEmotionSwitchRequested?.invoke(mode)
        return okJson()
            .put("emotion_id", mode.name)
            .put("emotion_label", mode.label)
            .put("gujarati_label", mode.gujaratiLabel)
            .put("instruction", "Immediately adopt this emotion style: ${mode.systemBehavior}")
    }

    private fun multipleMatchesJson(query: String, matches: List<ContactMatch>): JSONObject {
        val arr = JSONArray()
        matches.take(8).forEach { m ->
            val tail = m.phoneNumber.takeLast(4)
            arr.put("${m.displayName} (••$tail)")
        }
        return JSONObject()
            .put("status", "multiple_matches")
            .put("confirmed", false)
            .put("query", query)
            .put("matches", arr)
            .put("instruction", "Several contacts matched. Read the full names and ask the user which exact full name they want.")
    }

    private fun okJson() = JSONObject().put("status", "ok").put("confirmed", true)
    private fun errorJson(msg: String) = JSONObject().put("status", "error").put("confirmed", false).put("error", msg)
    private fun permissionJson(msg: String) = JSONObject().put("status", "permission_required").put("confirmed", false).put("error", msg)
}
