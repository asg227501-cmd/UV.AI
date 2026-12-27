package com.example.live

import org.json.JSONArray
import org.json.JSONObject

object GeminiToolDeclarations {

    fun buildToolsArray(): JSONArray {
        val declarations = JSONArray()
            .put(fn(
                name = "get_current_time_and_date",
                description = "Returns the device's current local time, date, day of week, and timezone."
            ))
            .put(fn(
                name = "get_battery_level",
                description = "Returns the phone's current battery percentage and whether it is charging."
            ))
            .put(fn(
                name = "set_torch",
                description = "Turns the phone flashlight (torch) on or off.",
                properties = mapOf(
                    "enabled" to prop("BOOLEAN", "true to turn torch on, false to turn it off")
                ),
                required = listOf("enabled")
            ))
            .put(fn(
                name = "open_app",
                description = "Opens an installed Android app by name (e.g., WhatsApp, Camera, Spotify, Instagram, Settings).",
                properties = mapOf(
                    "app_name" to prop("STRING", "Name of the app to open")
                ),
                required = listOf("app_name")
            ))
            .put(fn(
                name = "get_weather",
                description = "Fetches live weather from Open-Meteo using the phone's GPS location (or optional latitude/longitude).",
                properties = mapOf(
                    "city_hint" to prop("STRING", "Optional city name for fallback display only")
                )
            ))
            .put(fn(
                name = "google_maps",
                description = "Opens Google Maps to search for a place or start navigation directions.",
                properties = mapOf(
                    "mode" to prop("STRING", "Either 'search' or 'directions'"),
                    "query" to prop("STRING", "Place name, address, or destination"),
                    "travel_mode" to prop("STRING", "Optional for directions: 'driving', 'walking', or 'bicycling'")
                ),
                required = listOf("mode", "query")
            ))
            .put(fn(
                name = "get_latest_news",
                description = "Fetches the latest headlines from Google News RSS feed.",
                properties = mapOf(
                    "topic" to prop("STRING", "Optional news topic or search query (e.g., India, cricket, tech, world)"),
                    "language" to prop("STRING", "'gu' for Gujarati, 'hi' for Hindi, or 'en' for English")
                )
            ))
            .put(fn(
                name = "send_whatsapp_message",
                description = "Sends a WhatsApp message by contact name. If multiple contacts match, returns the matching full names so you can ask the user which full name they mean. Only claim it is sent after this tool confirms.",
                properties = mapOf(
                    "contact_name" to prop("STRING", "Contact name from the user's phonebook"),
                    "message" to prop("STRING", "Exact message text to send")
                ),
                required = listOf("contact_name", "message")
            ))
            .put(fn(
                name = "whatsapp_call",
                description = "Starts a WhatsApp voice or video call by contact name. If multiple contacts match, returns matching full names so you must ask for the full name.",
                properties = mapOf(
                    "contact_name" to prop("STRING", "Contact name"),
                    "call_type" to prop("STRING", "Either 'voice' or 'video'")
                ),
                required = listOf("contact_name", "call_type")
            ))
            .put(fn(
                name = "schedule_whatsapp_message",
                description = "Schedules a WhatsApp message to be triggered at a future time (in epoch milliseconds or delay_minutes from now). Stores it in local DB and sets an AlarmManager alarm that survives reboot.",
                properties = mapOf(
                    "contact_name" to prop("STRING", "Contact name from phonebook"),
                    "message" to prop("STRING", "Message text"),
                    "scheduled_time_iso" to prop("STRING", "Optional ISO-8601 local date-time like 2026-12-27T18:30:00"),
                    "delay_minutes" to prop("NUMBER", "Optional minutes from now if exact time not provided")
                ),
                required = listOf("contact_name", "message")
            ))
            .put(fn(
                name = "list_scheduled_messages",
                description = "Lists all scheduled WhatsApp messages saved on the device."
            ))
            .put(fn(
                name = "cancel_scheduled_message",
                description = "Cancels a scheduled WhatsApp message by its ID or contact name.",
                properties = mapOf(
                    "message_id" to prop("NUMBER", "ID of the scheduled message to cancel"),
                    "contact_name" to prop("STRING", "Optional contact name if ID is unknown")
                )
            ))
            .put(fn(
                name = "play_youtube",
                description = "Searches YouTube for a song or video and arms the accessibility service to open the first non-ad result.",
                properties = mapOf(
                    "query" to prop("STRING", "Song name, artist, or video search query")
                ),
                required = listOf("query")
            ))
            .put(fn(
                name = "scroll_screen",
                description = "Scrolls the currently open screen up or down using the accessibility service.",
                properties = mapOf(
                    "direction" to prop("STRING", "Either 'down' or 'up'")
                ),
                required = listOf("direction")
            ))
            .put(fn(
                name = "remember_fact",
                description = "Saves a fact about the user on the phone so it is remembered across sessions.",
                properties = mapOf(
                    "key" to prop("STRING", "Short label/topic, e.g., favorite_food, birthday, city"),
                    "value" to prop("STRING", "The fact value to remember")
                ),
                required = listOf("key", "value")
            ))
            .put(fn(
                name = "forget_fact",
                description = "Deletes remembered facts about the user matching the query.",
                properties = mapOf(
                    "query" to prop("STRING", "Keyword or topic to forget")
                ),
                required = listOf("query")
            ))
            .put(fn(
                name = "list_facts",
                description = "Lists all facts remembered about the user on the phone."
            ))
            .put(fn(
                name = "switch_character",
                description = "Switches the active assistant persona between UV.ai, Radha, and Keshvi.",
                properties = mapOf(
                    "character_name" to prop("STRING", "Name of the character to switch to: UV.ai, Radha, or Keshvi (or the user's custom name for them)")
                ),
                required = listOf("character_name")
            ))
            .put(fn(
                name = "set_emotion",
                description = "Changes the assistant's emotion/mood mode: ANGRY (એંગ્રી), GIRLFRIEND (ગર્લફ્રેન્ડ), FUNNY (મજાકિયા), or NORMAL (સામાન્ય).",
                properties = mapOf(
                    "emotion" to prop("STRING", "One of: ANGRY, GIRLFRIEND, FUNNY, NORMAL")
                ),
                required = listOf("emotion")
            ))

        return JSONArray().put(JSONObject().put("functionDeclarations", declarations))
    }

    private fun fn(
        name: String,
        description: String,
        properties: Map<String, JSONObject> = emptyMap(),
        required: List<String> = emptyList()
    ): JSONObject {
        val obj = JSONObject()
            .put("name", name)
            .put("description", description)
        if (properties.isNotEmpty()) {
            val propsJson = JSONObject()
            properties.forEach { (k, v) -> propsJson.put(k, v) }
            val params = JSONObject()
                .put("type", "OBJECT")
                .put("properties", propsJson)
            if (required.isNotEmpty()) {
                params.put("required", JSONArray(required))
            }
            obj.put("parameters", params)
        }
        return obj
    }

    private fun prop(type: String, description: String): JSONObject {
        return JSONObject()
            .put("type", type)
            .put("description", description)
    }
}
