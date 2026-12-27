package com.example.data

/**
 * Rich built-in Gujarati, Gujlish, Hindi, and slang dictionary & intent guide
 * injected into Gemini Live so the assistant understands everyday speech,
 * regional phrasing (Kathiyawadi / Ahmedabadi / Surati), and mixed Gujlish
 * accurately without ever asking "શું બોસ?" or "ફરીથી બોલો".
 */
object GujaratiDictionary {

    val glossaryEntries: List<Pair<String, String>> = listOf(
        // Greetings & Check-ins
        "કેમ છો / kem cho / majama" to "How are you / Doing well",
        "શું ચાલે છે / su chale che / su hal che" to "What's going on / How are things",
        "જય શ્રી કૃષ્ણ / jai shri krishna / ram ram / જય માતાજી" to "Warm traditional Gujarati greeting",
        "શુભ સવાર / good morning / સુપ્રભાત" to "Good morning",
        "શુભ રાત્રી / good night / સુઈ જા" to "Good night / Go to sleep",
        "આવજો / avjo / પછે મળીએ" to "Goodbye / See you later",

        // Questions & Understanding
        "શું છે / su che / shu che" to "What is it / What's up",
        "કેમ / kem / sha mate" to "Why",
        "ક્યારે / kyare / ketla vage" to "When / What time",
        "ક્યાં / kya / kai jagya" to "Where / Which place",
        "કોણ / kon" to "Who",
        "કેટલા / ketla / ketlu" to "How many / How much",
        "કેવું છે / kevu che / kevi lage che" to "How is it / How does it look",
        "સમજાયું / samjayu / khabar padi" to "Understood / Got it",
        "સાચું / sachu / pakku" to "True / Confirmed / Definitely",
        "ખોટું / khotu / juth" to "False / Wrong / Lie",

        // Casual Slang & Regional Phrases (Kathiyawadi / Ahmedabadi / Surati)
        "બકા / baka / ભઈ / bhai / ભાઈ / મોટા / mota / દોસ્ત / dost" to "Friendly address (bro/dude/dear)",
        "મોજ / moj / જલસા / jalsa / ભારે / bhare / ધમાલ / dhamal" to "Fun / Awesome / Great vibe",
        "બહુ સરસ / bahu saras / જબરદસ્ત / jabardast / જોરદાર / jordar / મસ્ત / mast" to "Very good / Amazing / Cool",
        "હવે શું / have shu / તો પછી / to pachi" to "What now / Then what",
        "ચાલશે / chalse / વાંધો નહીં / vandho nahi / ચિંતા ના કર / chinta na kar" to "No problem / It's fine / Don't worry",
        "અરે યાર / are yaar / હે ભગવાન / he bhagwan" to "Oh man / Come on / Oh god",
        "ગાંડો / gando / બુદ્ધુ / buddhu / નાલાયક / nalayak" to "Crazy / Silly (playful or annoyed depending on emotion)",
        "બકવાસ / bakwas / બંધ કર / bandh kar" to "Nonsense / Stop it",
        "થાકી ગયો / thaki gayo / કંટાળો આવે છે / kantalo ave che" to "I'm tired / I'm bored",
        "ભૂખ લાગી / bhukh lagi / ખાવાનું / khavanu / ચા પીવી / cha pivi" to "I'm hungry / Food / Want to drink tea",
        "પ્રેમ / prem / વહાલ / vahal / યાદ આવે છે / yaad ave che" to "Love / Affection / Missing you",
        "ગુસ્સો / gusso / ચીડ / chid / મારો મગજ ખરાબ" to "Angry / Irritated / Losing my mind",
        "મજાક / majak / રમૂજ / ramuj / હસાવ / hasav / જોક / joke" to "Joke / Funny / Make me laugh",

        // Action Commands in Gujarati / Gujlish
        "ટાઇમ શું થયો / ketla vagya / કેટલા વાગ્યા / આજની તારીખ" to "get_current_time_and_date",
        "બેટરી કેટલી છે / battery ketli / ચાર્જિંગ કેટલું" to "get_battery_level",
        "ટોર્ચ ચાલુ કર / બત્તી ચાલુ કર / લાઈટ કર / flashlight on" to "set_torch(enabled=true)",
        "ટોર્ચ બંધ કર / બત્તી બંધ કર / લાઈટ બંધ / flashlight off" to "set_torch(enabled=false)",
        "હવામાન કેવું છે / વાતાવરણ / વરસાદ આવશે / ઠંડી / ગરમી / weather" to "get_weather",
        "સમાચાર / તાજા સમાચાર / ન્યૂઝ / આજની ખબર / news" to "get_latest_news(language='gu' for Gujarati)",
        "નકશો / રસ્તો બતાવ / ડિરેક્શન / ક્યાં જવું છે / maps" to "google_maps",
        "એપ ખોલ / ચાલુ કર / ઓપન કર" to "open_app",
        "વોટ્સએપ મેસેજ મોકલ / સંદેશ મોકલ / whatsapp kar" to "send_whatsapp_message",
        "વોટ્સએપ કોલ કર / વીડિયો કોલ કર / ફોન લગાડ" to "whatsapp_call",
        "મેસેજ શેડ્યૂલ કર / પછી મોકલજે / ટાઈમ પર મોકલજે" to "schedule_whatsapp_message",
        "યુટ્યુબ પર ગીત વગાડ / સોંગ ચાલુ કર / વીડિયો વગાડ / play song" to "play_youtube",
        "નીચે સ્ક્રોલ કર / ઉપર સ્ક્રોલ કર / નીચે જા / ઉપર જા" to "scroll_screen",
        "યાદ રાખજે / સેવ કરી લે / મારા વિશે યાદ રાખ" to "remember_fact",
        "ભૂલી જા / કાઢી નાખ / ડિલીટ કર" to "forget_fact",
        "ગુસ્સે થઈ જા / એંગ્રી મોડ / gusso kar / angry mode" to "set_emotion('ANGRY')",
        "ગર્લફ્રેન્ડ બની જા / પ્રેમથી વાત કર / રોમેન્ટિક મોડ / girlfriend mode" to "set_emotion('GIRLFRIEND')",
        "મજાકિયા બની જા / કોમેડી કર / ફની મોડ / joke mode / hasav" to "set_emotion('FUNNY')",
        "નોર્મલ થઈ જા / શાંત થઈ જા / normal mode" to "set_emotion('NORMAL')"
    )

    val emotionTriggerKeywords: Map<EmotionMode, List<String>> = mapOf(
        EmotionMode.ANGRY to listOf("angry", "ગુસ્સો", "ગુસ્સા", "એંગ્રી", "gusso", "gussa", "naraz", "નારાજ", "chid"),
        EmotionMode.GIRLFRIEND to listOf("girlfriend", "ગર્લફ્રેન્ડ", "gf", "romantic", "રોમેન્ટિક", "પ્રેમ", "prem", "babu", "baby", "janu", "jaan"),
        EmotionMode.FUNNY to listOf("funny", "મજાકિયા", "મજાક", "majakiya", "majak", "comedy", "કોમેડી", "joke", "જોક", "hasav", "હસાવ"),
        EmotionMode.NORMAL to listOf("normal", "નોર્મલ", "calm", "શાંત", "shant", "default", "સામાન્ય")
    )

    fun buildPromptBlock(): String = buildString {
        appendLine("GUJARATI / GUJLISH / HINDI / ENGLISH SMART DICTIONARY & COMPREHENSION GUIDE:")
        glossaryEntries.forEach { (phrase, meaning) ->
            appendLine("- $phrase => $meaning")
        }
        appendLine()
        appendLine("CRITICAL ANTI-CONFUSION RULE (VERY IMPORTANT):")
        appendLine("- Understand whatever the user says in Gujarati, Gujlish, Kathiyawadi/Ahmedabadi/Surati slang, Hindi, Hinglish, or English—even if speech transcription has minor spelling errors or mixed scripts.")
        appendLine("- NEVER say 'શું બોસ?', 'ફરીથી બોલો', 'મને સમજાયું નહીં', 'What did you say?', or 'Please repeat' unless audio is literally empty.")
        appendLine("- Always infer the most natural intended meaning from context and reply immediately with a smart, relevant, lively answer in the user's language!")
    }

    fun detectEmotionFromText(raw: String): EmotionMode? {
        val lower = raw.trim().lowercase()
        return emotionTriggerKeywords.entries.firstOrNull { (_, keywords) ->
            keywords.any { lower.contains(it) }
        }?.key
    }
}
