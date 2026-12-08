package com.smartcall.tester

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CallRecord(
    val timestampMillis: Long,
    val rawNumber: String,
    val normalizedNumber: String,
    val contactName: String,
    val isForwarded: Boolean,
    val decisionReason: String
) {
    fun getTimeFormatted(): String {
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestampMillis))
    }

    fun getRelativeTimeFormatted(): String {
        val now = System.currentTimeMillis()
        val diffMillis = now - timestampMillis
        val diffMinutes = diffMillis / (1000 * 60)
        val diffHours = diffMillis / (1000 * 60 * 60)
        val diffDays = diffMillis / (1000 * 60 * 60 * 24)

        return when {
            diffMinutes < 1 -> "כרגע"
            diffMinutes < 60 -> "לפני $diffMinutes דק'"
            diffHours < 24 -> {
                val calNow = java.util.Calendar.getInstance()
                val calThen = java.util.Calendar.getInstance().apply { timeInMillis = timestampMillis }
                if (calNow.get(java.util.Calendar.DAY_OF_YEAR) == calThen.get(java.util.Calendar.DAY_OF_YEAR)) {
                    "היום"
                } else {
                    "אתמול"
                }
            }
            diffDays == 1L -> "אתמול"
            else -> SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(timestampMillis))
        }
    }
}

object LocalCallLogger {

    private const val PREFS_NAME = "smart_call_logs_store"
    private const val KEY_STRUCTURED_LOGS = "structured_call_records_json"
    private const val KEY_RAW_ENTRIES = "log_entries"

    /**
     * רושם אירוע סינון שיחה - שומר גם אובייקט מובנה לתצוגת יומן השיחות המעוצב
     * וגם לוג טכני מפורט.
     */
    fun logEvent(
        context: Context,
        rawNumber: String?,
        normalizedNumber: String?,
        appDecision: String,
        decisionReason: String,
        dispatchStatus: String
    ) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val nowMillis = System.currentTimeMillis()

            val safeRaw = rawNumber?.trim() ?: "חסוי"
            val safeNorm = normalizedNumber?.trim() ?: safeRaw
            val isForwarded = appDecision.contains("דחייה", ignoreCase = true) || appDecision.contains("הפניה", ignoreCase = true)

            // מציאת שם איש קשר אם קיים
            val contactName = resolveContactName(context, safeNorm)

            // 1. שמירת רשומה מובנית ב-JSON (עד 50 שיחות אחרונות)
            val currentJson = prefs.getString(KEY_STRUCTURED_LOGS, "[]") ?: "[]"
            val jsonArray = JSONArray(currentJson)
            val newObj = JSONObject().apply {
                put("timestamp", nowMillis)
                put("rawNumber", safeRaw)
                put("normalizedNumber", safeNorm)
                put("contactName", contactName)
                put("isForwarded", isForwarded)
                put("reason", decisionReason)
            }

            val updatedArray = JSONArray()
            updatedArray.put(newObj)
            for (i in 0 until minOf(jsonArray.length(), 49)) {
                updatedArray.put(jsonArray.getJSONObject(i))
            }
            prefs.edit().putString(KEY_STRUCTURED_LOGS, updatedArray.toString()).apply()

            // 2. שמירת לוג טכני
            val currentRawLogs = prefs.getString(KEY_RAW_ENTRIES, "") ?: ""
            val timestamp = SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault()).format(Date(nowMillis))
            val maskedRaw = PhoneNormalizer.maskForLog(rawNumber)
            val maskedNorm = PhoneNormalizer.maskForLog(normalizedNumber)

            val entry = StringBuilder()
                .append("[$timestamp] החלטה: ").append(appDecision).append("\n")
                .append("  מספר מקור (מוסתר): ").append(maskedRaw).append(" | מנורמל: ").append(maskedNorm).append("\n")
                .append("  שם מזוהה: ").append(contactName).append("\n")
                .append("  נימוק: ").append(decisionReason).append("\n")
                .append("  קריאה ל-respondToCall: ").append(dispatchStatus).append("\n")
                .append("========================================\n")
                .toString()

            val combined = entry + currentRawLogs
            val safeLogs = if (combined.length > 4000) {
                val cutIndex = combined.lastIndexOf("========================================\n", 4000)
                if (cutIndex != -1) combined.substring(0, cutIndex + "========================================\n".length)
                else combined.take(4000)
            } else {
                combined
            }
            prefs.edit().putString(KEY_RAW_ENTRIES, safeLogs).apply()

        } catch (_: Exception) {
        }
    }

    private fun resolveContactName(context: Context, normalizedNumber: String): String {
        // בדיקה קודם במספרים המותאמים אישית
        val custom = RulePreferences.getCustomContacts(context).find { it.normalizedNumber == normalizedNumber }
        if (custom != null && custom.displayName.isNotBlank()) {
            return custom.displayName
        }

        // חיפוש ברשימת אנשי הקשר של המכשיר
        try {
            val contacts = ContactsRepository.loadContacts(context)
            val match = contacts.find { it.normalizedNumber == normalizedNumber }
            if (match != null && match.name.isNotBlank() && match.name != "ללא שם") {
                return match.name
            }
        } catch (_: Exception) {}

        return "לא מזוהה"
    }

    /**
     * מחזיר את רשימת השיחות המובנות עבור ה-RecyclerView המעוצב
     */
    fun getCallRecords(context: Context): List<CallRecord> {
        val list = mutableListOf<CallRecord>()
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val jsonStr = prefs.getString(KEY_STRUCTURED_LOGS, "[]") ?: "[]"
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val reason = obj.optString("reason", "")
                if (reason.contains("שיחה יוצאת")) continue
                list.add(
                    CallRecord(
                        timestampMillis = obj.optLong("timestamp", System.currentTimeMillis()),
                        rawNumber = obj.optString("rawNumber", ""),
                        normalizedNumber = obj.optString("normalizedNumber", ""),
                        contactName = obj.optString("contactName", "לא מזוהה"),
                        isForwarded = obj.optBoolean("isForwarded", false),
                        decisionReason = reason
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }

    fun getLogs(context: Context): String {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getString(KEY_RAW_ENTRIES, "עדיין לא נרשמו שיחות.") ?: "עדיין לא נרשמו שיחות."
        } catch (_: Exception) {
            "שגיאה בקריאת הלוג"
        }
    }

    fun clear(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().clear().apply()
        } catch (_: Exception) {}
    }
}
