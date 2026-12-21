package com.nessuno6.spotlight.search

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import java.util.Locale

class ActionCommandProvider(
    private val context: Context,
    private val contactProvider: ContactSearchProvider,
) {

    fun search(query: String): List<SpotlightResult.QuickAction> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val lower = trimmed.lowercase(Locale.US)
        val results = mutableListOf<SpotlightResult.QuickAction>()

        // 1. Call <contact or phone number>
        val callTarget = extractAfterPrefix(trimmed, listOf("call ", "dial ", "phone "))
        if (callTarget != null) {
            val matches = contactProvider.search(callTarget, limit = 4)
            matches.forEachIndexed { i, c ->
                results.add(
                    SpotlightResult.QuickAction(
                        id = "act:call:${c.id}",
                        title = "Call ${c.title}",
                        subtitle = c.phoneNumber,
                        type = QuickActionType.CALL,
                        primaryArg = c.phoneNumber,
                        score = 990 - i,
                    ),
                )
            }
            if (matches.isEmpty() && looksLikePhoneNumber(callTarget)) {
                results.add(
                    SpotlightResult.QuickAction(
                        id = "act:call:raw:$callTarget",
                        title = "Call $callTarget",
                        subtitle = "Dial phone number",
                        type = QuickActionType.CALL,
                        primaryArg = callTarget,
                        score = 985,
                    ),
                )
            }
        }

        // 2. Text / SMS / Message <contact> [optional body]
        val smsTarget = extractAfterPrefix(trimmed, listOf("text ", "sms ", "message ", "msg "))
        if (smsTarget != null) {
            val (nameQuery, body) = splitContactAndBody(smsTarget, contactProvider)
            val matches = contactProvider.search(nameQuery, limit = 4)
            matches.forEachIndexed { i, c ->
                results.add(
                    SpotlightResult.QuickAction(
                        id = "act:sms:${c.id}",
                        title = "Message ${c.title}",
                        subtitle = if (body.isNotBlank()) "\"$body\"  •  ${c.phoneNumber}" else "Send SMS to ${c.phoneNumber}",
                        type = QuickActionType.SMS,
                        primaryArg = c.phoneNumber,
                        secondaryArg = body,
                        score = 990 - i,
                    ),
                )
            }
            if (matches.isEmpty() && looksLikePhoneNumber(nameQuery)) {
                results.add(
                    SpotlightResult.QuickAction(
                        id = "act:sms:raw:$nameQuery",
                        title = "Message $nameQuery",
                        subtitle = if (body.isNotBlank()) "\"$body\"" else "Open Messages",
                        type = QuickActionType.SMS,
                        primaryArg = nameQuery,
                        secondaryArg = body,
                        score = 985,
                    ),
                )
            }
        }

        // 3. WhatsApp <contact> [optional body]
        val waTarget = extractAfterPrefix(trimmed, listOf("whatsapp ", "wa "))
        if (waTarget != null) {
            val (nameQuery, body) = splitContactAndBody(waTarget, contactProvider)
            val matches = contactProvider.search(nameQuery, limit = 4)
            matches.forEachIndexed { i, c ->
                results.add(
                    SpotlightResult.QuickAction(
                        id = "act:wa:${c.id}",
                        title = "WhatsApp ${c.title}",
                        subtitle = if (body.isNotBlank()) "\"$body\"  •  ${c.phoneNumber}" else c.phoneNumber,
                        type = QuickActionType.WHATSAPP,
                        primaryArg = c.phoneNumber,
                        secondaryArg = body,
                        score = 990 - i,
                    ),
                )
            }
        }

        // 4. Email <contact or address>
        val emailTarget = extractAfterPrefix(trimmed, listOf("email ", "mail "))
        if (emailTarget != null) {
            val matches = contactProvider.searchEmails(emailTarget, limit = 4)
            matches.forEachIndexed { i, (name, addr) ->
                results.add(
                    SpotlightResult.QuickAction(
                        id = "act:email:$addr",
                        title = "Email $name",
                        subtitle = addr,
                        type = QuickActionType.EMAIL,
                        primaryArg = addr,
                        score = 985 - i,
                    ),
                )
            }
            if (emailTarget.contains("@") && matches.none { it.second.equals(emailTarget, ignoreCase = true) }) {
                results.add(
                    SpotlightResult.QuickAction(
                        id = "act:email:raw:$emailTarget",
                        title = "Email $emailTarget",
                        subtitle = "Compose new email",
                        type = QuickActionType.EMAIL,
                        primaryArg = emailTarget,
                        score = 980,
                    ),
                )
            }
        }

        // 5. Timer (e.g., "timer 5m", "timer 10 min", "timer 45s", "timer 1h 30m")
        parseTimerCommand(lower)?.let { seconds ->
            val label = formatDuration(seconds)
            results.add(
                SpotlightResult.QuickAction(
                    id = "act:timer:$seconds",
                    title = "Start $label Timer",
                    subtitle = "Set countdown in Clock",
                    type = QuickActionType.TIMER,
                    primaryArg = "$label timer",
                    intArg1 = seconds,
                    score = 985,
                ),
            )
        }

        // 6. Alarm (e.g., "alarm 7:30", "alarm 08:00", "alarm 7am")
        parseAlarmCommand(lower)?.let { (hour, minute) ->
            val timeStr = String.format(Locale.US, "%02d:%02d", hour, minute)
            results.add(
                SpotlightResult.QuickAction(
                    id = "act:alarm:$timeStr",
                    title = "Set Alarm for $timeStr",
                    subtitle = "Create alarm in Clock",
                    type = QuickActionType.ALARM,
                    primaryArg = "Spotlight Alarm",
                    intArg1 = hour,
                    intArg2 = minute,
                    score = 985,
                ),
            )
        }

        // 7. Maps / Navigate
        val mapsTarget = extractAfterPrefix(trimmed, listOf("maps ", "map ", "navigate ", "directions ", "route "))
        if (mapsTarget != null) {
            results.add(
                SpotlightResult.QuickAction(
                    id = "act:maps:$mapsTarget",
                    title = "Navigate to $mapsTarget",
                    subtitle = "Open in Maps",
                    type = QuickActionType.MAPS,
                    primaryArg = mapsTarget,
                    score = 975,
                ),
            )
        }

        // 8. YouTube search
        val ytTarget = extractAfterPrefix(trimmed, listOf("youtube ", "yt "))
        if (ytTarget != null) {
            results.add(
                SpotlightResult.QuickAction(
                    id = "act:yt:$ytTarget",
                    title = "Search YouTube for \"$ytTarget\"",
                    subtitle = "Open in YouTube",
                    type = QuickActionType.YOUTUBE,
                    primaryArg = ytTarget,
                    score = 975,
                ),
            )
        }

        // 9. Play music
        val playTarget = extractAfterPrefix(trimmed, listOf("play ", "spotify ", "music "))
        if (playTarget != null) {
            results.add(
                SpotlightResult.QuickAction(
                    id = "act:play:$playTarget",
                    title = "Play \"$playTarget\"",
                    subtitle = "Search & play in default music app",
                    type = QuickActionType.PLAY_MUSIC,
                    primaryArg = playTarget,
                    score = 970,
                ),
            )
        }

        // 10. Translate
        val trTarget = extractAfterPrefix(trimmed, listOf("translate ", "tr "))
        if (trTarget != null) {
            results.add(
                SpotlightResult.QuickAction(
                    id = "act:tr:$trTarget",
                    title = "Translate \"$trTarget\"",
                    subtitle = "Open in Google Translate",
                    type = QuickActionType.TRANSLATE,
                    primaryArg = trTarget,
                    score = 970,
                ),
            )
        }

        // 11. Quick Note
        val noteTarget = extractAfterPrefix(trimmed, listOf("note ", "remind "))
        if (noteTarget != null) {
            results.add(
                SpotlightResult.QuickAction(
                    id = "act:note:$noteTarget",
                    title = "Create Note: \"$noteTarget\"",
                    subtitle = "Share / save to Notes app",
                    type = QuickActionType.NOTE,
                    primaryArg = noteTarget,
                    score = 965,
                ),
            )
        }

        // 12. Direct URL (e.g., "github.com", "https://news.ycombinator.com")
        if (looksLikeUrl(trimmed)) {
            val fullUrl = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
                trimmed
            } else {
                "https://$trimmed"
            }
            results.add(
                SpotlightResult.QuickAction(
                    id = "act:url:$fullUrl",
                    title = "Open $trimmed",
                    subtitle = fullUrl,
                    type = QuickActionType.OPEN_URL,
                    primaryArg = fullUrl,
                    score = 960,
                ),
            )
        }

        return results
    }

    fun execute(action: SpotlightResult.QuickAction): Boolean {
        return when (action.type) {
            QuickActionType.CALL -> contactProvider.callNumber(action.primaryArg)
            QuickActionType.SMS -> contactProvider.sendSms(action.primaryArg, action.secondaryArg)
            QuickActionType.WHATSAPP -> contactProvider.openWhatsApp(action.primaryArg, action.secondaryArg)
            QuickActionType.EMAIL -> contactProvider.sendEmail(action.primaryArg, action.secondaryArg)
            QuickActionType.TIMER -> runCatching {
                val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, action.intArg1)
                    putExtra(AlarmClock.EXTRA_MESSAGE, action.primaryArg)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            QuickActionType.ALARM -> runCatching {
                val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, action.intArg1)
                    putExtra(AlarmClock.EXTRA_MINUTES, action.intArg2)
                    putExtra(AlarmClock.EXTRA_MESSAGE, action.primaryArg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            QuickActionType.MAPS -> runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(action.primaryArg)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            QuickActionType.YOUTUBE -> runCatching {
                val url = "https://www.youtube.com/results?search_query=${Uri.encode(action.primaryArg)}"
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            QuickActionType.PLAY_MUSIC -> runCatching {
                val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                    putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                    putExtra(android.app.SearchManager.QUERY, action.primaryArg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            QuickActionType.TRANSLATE -> runCatching {
                val url = "https://translate.google.com/?sl=auto&tl=en&text=${Uri.encode(action.primaryArg)}&op=translate"
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            QuickActionType.NOTE -> runCatching {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, action.primaryArg)
                }
                val chooser = Intent.createChooser(sendIntent, "Save Note").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                true
            }.getOrDefault(false)
            QuickActionType.OPEN_URL -> runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(action.primaryArg)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }

    private fun splitContactAndBody(input: String, contacts: ContactSearchProvider): Pair<String, String> {
        val parts = input.split(" ", limit = 2)
        if (parts.size == 1) return input to ""
        // If full input matches a contact name (e.g. "John Doe"), don't treat "Doe" as message body
        if (contacts.search(input, limit = 1).isNotEmpty()) return input to ""
        return parts[0] to parts[1].trim()
    }

    companion object {
        private val urlRegex = Regex("""^(https?://)?[a-zA-Z0-9-]+(\.[a-zA-Z0-9-]+)+(/[^\s]*)?$""")

        fun extractAfterPrefix(input: String, prefixes: List<String>): String? {
            val lower = input.lowercase(Locale.US)
            for (prefix in prefixes) {
                if (lower.startsWith(prefix)) {
                    val rest = input.substring(prefix.length).trim()
                    if (rest.isNotEmpty()) return rest
                }
            }
            return null
        }

        fun looksLikePhoneNumber(input: String): Boolean {
            val digits = input.filter { it.isDigit() }
            return digits.length >= 3 && input.all { it.isDigit() || it in "+-() " }
        }

        fun looksLikeUrl(input: String): Boolean {
            if (input.contains(" ")) return false
            return urlRegex.matches(input)
        }

        fun parseTimerCommand(lower: String): Int? {
            val rest = extractAfterPrefix(lower, listOf("timer ", "countdown ")) ?: return null
            val tokenRegex = Regex("""(\d+)\s*(h|hr|hrs|hour|hours|m|min|mins|minute|minutes|s|sec|secs|second|seconds)?""")
            val matches = tokenRegex.findAll(rest).toList()
            if (matches.isEmpty()) return null
            var totalSeconds = 0
            for (m in matches) {
                val amount = m.groupValues[1].toIntOrNull() ?: continue
                val unit = m.groupValues[2]
                totalSeconds += when {
                    unit.startsWith("h") -> amount * 3600
                    unit.startsWith("s") -> amount
                    else -> amount * 60 // default minutes
                }
            }
            return if (totalSeconds > 0) totalSeconds else null
        }

        fun parseAlarmCommand(lower: String): Pair<Int, Int>? {
            val rest = extractAfterPrefix(lower, listOf("alarm ", "wake ")) ?: return null
            val match = Regex("""^(\d{1,2})(?::(\d{2}))?\s*(am|pm)?$""").matchEntire(rest) ?: return null
            var hour = match.groupValues[1].toIntOrNull() ?: return null
            val minute = match.groupValues[2].toIntOrNull() ?: 0
            val ampm = match.groupValues[3]
            if (minute !in 0..59) return null
            if (ampm == "pm" && hour in 1..11) hour += 12
            if (ampm == "am" && hour == 12) hour = 0
            if (hour !in 0..23) return null
            return hour to minute
        }

        fun formatDuration(totalSeconds: Int): String {
            val h = totalSeconds / 3600
            val m = (totalSeconds % 3600) / 60
            val s = totalSeconds % 60
            return buildList {
                if (h > 0) add("${h}h")
                if (m > 0) add("${m}m")
                if (s > 0 || isEmpty()) add("${s}s")
            }.joinToString(" ")
        }
    }
}
