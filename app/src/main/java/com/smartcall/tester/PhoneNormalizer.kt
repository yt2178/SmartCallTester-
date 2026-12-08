package com.smartcall.tester

object PhoneNormalizer {

    // ביטויים רגולריים מדויקים לאחר הסרת מפרידים חוקיים (רווחים, מקפים, נקודות, סוגריים, לוכסנים)
    // 1. נייד ישראלי: 05X + 8 ספרות (10 ספרות בסה"כ)
    private val REGEX_LOCAL_MOBILE = Regex("^05[0-9]{8}$")

    // 2. קווים נייחים גיאוגרפיים: 02, 03, 04, 08, 09 + 7 ספרות (9 ספרות בסה"כ)
    private val REGEX_LOCAL_LANDLINE = Regex("^0[23489][0-9]{7}$")

    // 3. מספרי VoIP / נייחים ארציים (072, 073, 074, 076, 077, 078, 079): 07X + 7 ספרות (10 ספרות בסה"כ)
    private val REGEX_LOCAL_VOIP = Regex("^07[1-9][0-9]{7}$")

    // 4. מספרי שירות ארציים / חינם: 1800, 1700, 1599, 1900 (10 ספרות בסה"כ)
    private val REGEX_SPECIAL_SERVICE = Regex("^1[5789][0-9]{2}[0-9]{6}$")

    // 5. מספרי כוכבית / שירות מקוצר: *XXXX (3 עד 6 ספרות)
    private val REGEX_STAR_CODE = Regex("^\\*[0-9]{3,6}$")

    // 6. מספרי חירום ומוקדים: 100, 101, 102, 106, 118 וכו' (3 עד 4 ספרות)
    private val REGEX_EMERGENCY_SHORT = Regex("^1[0-9]{2,3}$")

    // 7. בינלאומי ישראלי עם קידומת +972
    private val REGEX_INTL_PLUS = Regex("^\\+972(5[0-9]{8}|7[1-9][0-9]{7}|[23489][0-9]{7})$")

    // 8. בינלאומי ישראלי עם קידומת 00972
    private val REGEX_INTL_00 = Regex("^00972(5[0-9]{8}|7[1-9][0-9]{7}|[23489][0-9]{7})$")

    // 9. בינלאומי ישראלי ללא קידומת יציאה (972)
    private val REGEX_INTL_BARE = Regex("^972(5[0-9]{8}|7[1-9][0-9]{7}|[23489][0-9]{7})$")

    // 10. מספר בינלאומי כללי (חו"ל בפורמט E.164 חוקי)
    private val REGEX_GLOBAL_INTL = Regex("^\\+[1-9][0-9]{6,14}$")

    /**
     * מנרמל כל מספר טלפון ישראלי או בינלאומי לתבנית קנונית נקייה ומדויקת.
     * תומך בכל הפורמטים:
     * - ניידים: 050, 051, 052, 053, 054, 055, 058
     * - נייחים: 02, 03, 04, 08, 09
     * - VoIP ונייחים ארציים: 072, 073, 074, 076, 077, 078, 079
     * - חינם ושירות: 1800, 1700, 1599, 1900
     * - כוכביות: *019, *2060
     * - מקפים מרובים (לדוגמה: 052-123-45-67, 03-12-34-567, 1-800-200-200)
     */
    fun normalizeIsraeliNumber(raw: String?): String? {
        if (raw == null) return null
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        // טיפול במספרי כוכבית (*019 וכו')
        if (trimmed.startsWith("*")) {
            val starStripped = trimmed.replace("[\\s\\-\\.\\/\\(\\)]".toRegex(), "")
            return if (REGEX_STAR_CODE.matches(starStripped)) starStripped else null
        }

        // בדיקה מחמירה של סימן +: מותר אך ורק כתו ראשון במספר בינלאומי
        val plusCount = trimmed.count { it == '+' }
        if (plusCount > 1) return null
        if (plusCount == 1 && !trimmed.startsWith("+")) return null

        // הסרת מפרידים נפוצים: רווחים, מקפים רגילים, מקפים ארוכים (–, —), נקודות, סוגריים, לוכסנים
        val stripped = trimmed.replace("[\\s\\-\\–\\—\\.\\/\\(\\)]".toRegex(), "")

        // בדיקה שלא נותרו תווים שאינם ספרות או פלוס מוביל
        if (!stripped.matches("^\\+?[0-9]+$".toRegex())) {
            return null
        }

        return when {
            // מספר מקומי ישראלי (נייד 10 ספרות, נייח 9 ספרות, VoIP 10 ספרות)
            REGEX_LOCAL_MOBILE.matches(stripped) ||
            REGEX_LOCAL_LANDLINE.matches(stripped) ||
            REGEX_LOCAL_VOIP.matches(stripped) ||
            REGEX_SPECIAL_SERVICE.matches(stripped) ||
            REGEX_EMERGENCY_SHORT.matches(stripped) -> {
                stripped
            }

            // מספר בינלאומי ישראלי עם +972
            REGEX_INTL_PLUS.matches(stripped) -> {
                "0" + stripped.substring(4)
            }

            // מספר בינלאומי ישראלי עם 00972
            REGEX_INTL_00.matches(stripped) -> {
                "0" + stripped.substring(5)
            }

            // מספר בינלאומי ישראלי עם 972 בלבד
            REGEX_INTL_BARE.matches(stripped) -> {
                "0" + stripped.substring(3)
            }

            // מספר בינלאומי מחו"ל (E.164 תקני)
            REGEX_GLOBAL_INTL.matches(stripped) -> {
                stripped
            }

            else -> null
        }
    }

    /**
     * בדיקה האם מחרוזת היא מספר טלפון תקין (ישראלי או בינלאומי)
     */
    fun isValidPhoneNumber(raw: String?): Boolean {
        return normalizeIsraeliNumber(raw) != null
    }

    /**
     * תאימות לאחור
     */
    fun isValidIsraeliNumber(raw: String?): Boolean {
        return isValidPhoneNumber(raw)
    }

    /**
     * מעצב מספר לתצוגה קריאה ויפה עם מקפים
     */
    fun formatForDisplay(raw: String?): String {
        val norm = normalizeIsraeliNumber(raw) ?: return raw ?: ""
        return when {
            // נייד ישראלי: 052-123-4567
            norm.startsWith("05") && norm.length == 10 -> {
                "${norm.substring(0, 3)}-${norm.substring(3, 6)}-${norm.substring(6)}"
            }
            // VoIP ישראלי: 077-225-3622
            norm.startsWith("07") && norm.length == 10 -> {
                "${norm.substring(0, 3)}-${norm.substring(3, 6)}-${norm.substring(6)}"
            }
            // נייח ישראלי (02, 03, 04, 08, 09): 03-123-4567
            norm.startsWith("0") && norm.length == 9 -> {
                "${norm.substring(0, 2)}-${norm.substring(2, 5)}-${norm.substring(5)}"
            }
            // 1800 / 1700: 1-800-200-200
            norm.startsWith("1") && norm.length == 10 -> {
                "${norm.substring(0, 1)}-${norm.substring(1, 4)}-${norm.substring(4, 7)}-${norm.substring(7)}"
            }
            else -> norm
        }
    }

    /**
     * מסתיר חלק מהמספר לצורך רישום בטוח ביומן (למשל: 052***4567)
     */
    fun maskForLog(phone: String?): String {
        if (phone.isNullOrBlank()) return "חסוי/לא ידוע"
        val norm = normalizeIsraeliNumber(phone) ?: phone
        return if (norm.length >= 7) {
            val start = norm.take(3)
            val end = norm.takeLast(4)
            "$start***$end"
        } else {
            "***"
        }
    }
}
