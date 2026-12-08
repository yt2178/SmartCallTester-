package com.smartcall.tester

import android.content.Context
import android.content.SharedPreferences

data class CustomContact(
    val normalizedNumber: String,
    val displayName: String
)

object RulePreferences {

    private const val PREFS_NAME = "smart_call_rule_prefs"

    // מפתחות הגדרות
    const val KEY_FORWARD_TARGET = "forward_target_number"
    const val KEY_RULE_MODE = "rule_mode"
    const val KEY_SELECTED_NUMBERS = "selected_normalized_numbers"
    const val KEY_CUSTOM_NUMBERS = "custom_manual_numbers"
    const val KEY_ONBOARDING_DISMISSED = "onboarding_guide_dismissed"
    const val KEY_CFB_VERIFIED_ACTIVE = "cfb_verified_active"
    const val KEY_CFB_VERIFIED_TARGET = "cfb_verified_target"
    const val KEY_CFB_LAST_CHECK_TIMESTAMP = "cfb_last_check_timestamp"
    const val KEY_FORWARD_PRIVATE_NUMBERS = "forward_private_numbers"
    const val KEY_SERVICE_ENABLED = "master_service_enabled"

    // מצבי סינון
    const val MODE_FORWARD_SELECTED = 1   // העבר אך ורק את המספרים המסומנים (ברירת מחדל)
    const val MODE_EXCLUDE_SELECTED = 2   // העבר את כל העולם, למעט המספרים המסומנים (החרגות בנקים/משפחה)

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * מספר היעד להפניה (תא קולי או מספר יעד מבוקש)
     */
    fun getForwardTarget(context: Context): String {
        return getPrefs(context).getString(KEY_FORWARD_TARGET, "") ?: ""
    }

    fun setForwardTarget(context: Context, target: String) {
        val normalized = PhoneNormalizer.normalizeIsraeliNumber(target) ?: target.trim()
        getPrefs(context).edit().putString(KEY_FORWARD_TARGET, normalized).apply()
    }

    /**
     * מצב הסינון (העבר מסומנים / החרג מסומנים)
     */
    fun getRuleMode(context: Context): Int {
        return getPrefs(context).getInt(KEY_RULE_MODE, MODE_FORWARD_SELECTED)
    }

    fun setRuleMode(context: Context, mode: Int) {
        getPrefs(context).edit().putInt(KEY_RULE_MODE, mode).apply()
    }

    /**
     * קבוצת המספרים המנורמלים שנבחרו באפליקציה
     */
    fun getSelectedNumbers(context: Context): Set<String> {
        return getPrefs(context).getStringSet(KEY_SELECTED_NUMBERS, emptySet()) ?: emptySet()
    }

    fun setSelectedNumbers(context: Context, numbers: Set<String>) {
        getPrefs(context).edit().putStringSet(KEY_SELECTED_NUMBERS, numbers).apply()
    }

    fun toggleNumber(context: Context, normalizedNumber: String, isSelected: Boolean) {
        val current = getSelectedNumbers(context).toMutableSet()
        if (isSelected) {
            current.add(normalizedNumber)
        } else {
            current.remove(normalizedNumber)
        }
        setSelectedNumbers(context, current)
    }

    fun isNumberSelected(context: Context, normalizedNumber: String): Boolean {
        return getSelectedNumbers(context).contains(normalizedNumber)
    }

    /**
     * ניהול מצב הצגת מדריך ההפעלה המהיר במסך הראשי
     */
    fun isOnboardingDismissed(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_ONBOARDING_DISMISSED, false)
    }

    fun setOnboardingDismissed(context: Context, dismissed: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_ONBOARDING_DISMISSED, dismissed).apply()
    }

    /**
     * ניהול מספרים ידניים מותאמים אישית שאינם שמורים באנשי הקשר של הטלפון
     * מאוחסנים בפורמט: "NORMALIZED_NUMBER|DISPLAY_NAME"
     */
    fun getCustomContacts(context: Context): List<CustomContact> {
        val set = getPrefs(context).getStringSet(KEY_CUSTOM_NUMBERS, emptySet()) ?: emptySet()
        return set.mapNotNull { entry ->
            val parts = entry.split("|", limit = 2)
            if (parts.isNotEmpty()) {
                val number = parts[0]
                val name = if (parts.size > 1 && parts[1].isNotBlank()) parts[1] else "מספר ידני"
                CustomContact(number, name)
            } else null
        }.sortedBy { it.displayName }
    }

    fun addCustomContact(context: Context, rawNumber: String, displayName: String): String? {
        val normalized = PhoneNormalizer.normalizeIsraeliNumber(rawNumber) ?: return null
        val set = getPrefs(context).getStringSet(KEY_CUSTOM_NUMBERS, emptySet())?.toMutableSet() ?: mutableSetOf()
        
        // Remove previous entry with same number if exists
        set.removeAll { it.startsWith("$normalized|") || it == normalized }
        
        val label = if (displayName.trim().isNotEmpty()) displayName.trim() else "מספר ידני"
        set.add("$normalized|$label")
        
        // שמירה וסימון אוטומטי כנבחר
        getPrefs(context).edit().putStringSet(KEY_CUSTOM_NUMBERS, set).apply()
        toggleNumber(context, normalized, true)
        return normalized
    }

    fun removeCustomContact(context: Context, normalizedNumber: String) {
        val set = getPrefs(context).getStringSet(KEY_CUSTOM_NUMBERS, emptySet())?.toMutableSet() ?: mutableSetOf()
        set.removeAll { it.startsWith("$normalizedNumber|") || it == normalizedNumber }
        getPrefs(context).edit().putStringSet(KEY_CUSTOM_NUMBERS, set).apply()
        
        // הסרה גם מהרשימה הנבחרת
        toggleNumber(context, normalizedNumber, false)
    }

    /**
     * בדיקה האם ההפניה ברשת הסלולר (CFB) אומתה כפעילה.
     * הגנת ברזל: אם ערך זה false - שירות הסינון לעולם לא ידחה שיחה!
     */
    fun isCfbVerifiedActive(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_CFB_VERIFIED_ACTIVE, false)
    }

    fun setCfbVerified(context: Context, isActive: Boolean, targetNumber: String? = null) {
        val editor = getPrefs(context).edit()
            .putBoolean(KEY_CFB_VERIFIED_ACTIVE, isActive)
            .putLong(KEY_CFB_LAST_CHECK_TIMESTAMP, System.currentTimeMillis())
        if (!targetNumber.isNullOrBlank()) {
            editor.putString(KEY_CFB_VERIFIED_TARGET, targetNumber)
        } else if (!isActive) {
            editor.putString(KEY_CFB_VERIFIED_TARGET, "")
        }
        editor.apply()
    }

    fun getCfbVerifiedTarget(context: Context): String {
        return getPrefs(context).getString(KEY_CFB_VERIFIED_TARGET, "") ?: ""
    }

    fun getCfbLastCheckTimestamp(context: Context): Long {
        return getPrefs(context).getLong(KEY_CFB_LAST_CHECK_TIMESTAMP, 0L)
    }

    /**
     * מתג הפעלה/כיבוי ראשי של שירות הסינון באפליקציה.
     * כאשר כבוי - השירות מאשר מיד כל שיחה ואינו מסנן או רושם שיחות.
     */
    fun isServiceEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_SERVICE_ENABLED, true)
    }

    fun setServiceEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_SERVICE_ENABLED, enabled).apply()
    }

    /**
     * הגדרה האם להפנות שיחות ממספרים חסויים (רק כאשר CFB פעיל)
     */
    fun shouldForwardPrivateNumbers(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_FORWARD_PRIVATE_NUMBERS, false)
    }

    fun setForwardPrivateNumbers(context: Context, forward: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_FORWARD_PRIVATE_NUMBERS, forward).apply()
    }
}
