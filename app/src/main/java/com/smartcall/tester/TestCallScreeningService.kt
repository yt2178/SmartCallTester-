package com.smartcall.tester

import android.net.Uri
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.TelecomManager
import android.util.Log

class TestCallScreeningService : CallScreeningService() {

    companion object {
        const val TAG = "SmartCallManager"
    }

    override fun onScreenCall(callDetails: Call.Details) {
        // 1. בדיקת כיוון השיחה - שיחות יוצאות מאושרות מיד ואינן נרשמות ביומן הסינון
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            try {
                respondToCall(
                    callDetails,
                    CallResponse.Builder().setDisallowCall(false).build()
                )
            } catch (_: Exception) {
            }
            return
        }

        // 1.5 בדיקת מתג כיבוי ראשי של השירות - אם המשתמש כיבה את השירות, מעבירים הכל ללא סינון וללא רישום
        if (!RulePreferences.isServiceEnabled(applicationContext)) {
            try {
                respondToCall(
                    callDetails,
                    CallResponse.Builder().setDisallowCall(false).build()
                )
            } catch (_: Exception) {
            }
            return
        }

        var shouldReject = false
        var appDecision = "אישור (מעבר לצלצול רגיל במכשיר)"
        var decisionReason = "מאושר כברירת מחדל"
        var rawNumberForLog: String? = null
        var normalizedNumberForLog: String? = null
        var dispatchStatus = "טרם בוצעה קריאה"

        try {
            // 2. הגנת ברזל מוחלטת (Fail-Open): האם הניתוב ברשת פעיל ומאומת?
            val isCfbActive = RulePreferences.isCfbVerifiedActive(applicationContext)
            val targetNumber = RulePreferences.getForwardTarget(applicationContext)
            val normalizedTarget = PhoneNormalizer.normalizeIsraeliNumber(targetNumber)

            if (!isCfbActive || normalizedTarget.isNullOrEmpty()) {
                // אם הניתוב כבוי, לא מאומת או לא הוגדר יעד - חובה לאפשר את כל השיחות!
                shouldReject = false
                appDecision = "אישור (הניתוב ברשת כבוי/לא מאומת)"
                decisionReason = "הפניית CFB ברשת הסלולר כבויה - כל השיחות מצלצלות כרגיל"
            } else {
                // 3. בדיקת מצב החשיפה של המספר (שיחות חסויות / מוסתרות)
                val presentation = callDetails.handlePresentation
                if (presentation != TelecomManager.PRESENTATION_ALLOWED) {
                    rawNumberForLog = "חסוי"
                    val shouldForwardPrivate = RulePreferences.shouldForwardPrivateNumbers(applicationContext)
                    if (shouldForwardPrivate) {
                        shouldReject = true
                        appDecision = "דחייה מבוקשת (הפניה ל-$normalizedTarget)"
                        decisionReason = "שיחה חסויה - מוגדרת להפניה ליעד"
                    } else {
                        shouldReject = false
                        decisionReason = "שיחה חסויה - מאושרת לצלצול רגיל במכשיר"
                    }
                } else {
                    // 4. חילוץ מספר הטלפון ובדיקת תקינות
                    val handle: Uri? = callDetails.handle
                    val rawNumber = handle?.schemeSpecificPart

                    if (rawNumber.isNullOrBlank()) {
                        decisionReason = "מספר ריק או לא זמין - מאושר להגנה"
                    } else {
                        rawNumberForLog = rawNumber
                        val incomingNormalized = PhoneNormalizer.normalizeIsraeliNumber(rawNumber)
                        normalizedNumberForLog = incomingNormalized

                        if (incomingNormalized == null) {
                            decisionReason = "מספר נכנס אינו תקין - מאושר כרגיל"
                        } else {
                            // 5. בדיקת חוקי הסינון שנבחרו (העבר נבחרים / החרג נבחרים)
                            val ruleMode = RulePreferences.getRuleMode(applicationContext)
                            val selectedNumbers = RulePreferences.getSelectedNumbers(applicationContext)
                            val isSelected = selectedNumbers.contains(incomingNormalized)

                            if (ruleMode == RulePreferences.MODE_FORWARD_SELECTED) {
                                // מצב א': העבר אך ורק את המספרים שנבחרו
                                if (isSelected) {
                                    shouldReject = true
                                    appDecision = "דחייה מבוקשת (הפניה ל-$normalizedTarget)"
                                    decisionReason = "המספר ברשימת המורשים להפניה"
                                } else {
                                    decisionReason = "המספר אינו ברשימת ההפניה - צלצול רגיל במכשיר"
                                }
                            } else {
                                // מצב ב': העבר את כולם, למעט המספרים שהוחרגו
                                if (isSelected) {
                                    shouldReject = false
                                    decisionReason = "המספר מוחרג במפורש - צלצול רגיל במכשיר"
                                } else {
                                    shouldReject = true
                                    appDecision = "דחייה מבוקשת (הפניה ל-$normalizedTarget)"
                                    decisionReason = "שיחה שאינה מוחרגת - מופנית כברירת מחדל"
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // הגנת ברזל (Fail-Open): בכל חריגה או שגיאה - לעולם לא לדחות שיחה!
            Log.e(TAG, "חריגה בלוגיקת הסינון - הפעלת הגנת מעבר פתוח", e)
            shouldReject = false
            appDecision = "אישור (הגנת שגיאה פנימית)"
            decisionReason = "שגיאה פנימית (${e.javaClass.simpleName}) - מאושר מטעמי בטיחות"
        }

        // 5. שלב המשלוח - קריאה אחת ויחידה ל-respondToCall
        try {
            val response = if (shouldReject) {
                CallResponse.Builder()
                    .setDisallowCall(true)        // מונע צלצול במכשיר
                    .setRejectCall(true)          // מבקש מ-Telecom לנתק את השיחה ולהפעיל CFB ברשת
                    .setSkipNotification(true)    // מונע התראת שיחה שלא נענתה
                    .setSkipCallLog(false)        // מאפשר רישום ביומן
                    .build()
            } else {
                CallResponse.Builder()
                    .setDisallowCall(false)
                    .build()
            }

            respondToCall(callDetails, response)
            dispatchStatus = "הסתיים ללא חריגה ב-Android"
            Log.d(TAG, "[Telecom] respondToCall הסתיים בהצלחה: shouldReject=$shouldReject")
        } catch (e: Exception) {
            Log.e(TAG, "[Telecom] שגיאה ב-respondToCall", e)
            dispatchStatus = "חריגה בקריאה ל-Telecom: ${e.javaClass.simpleName}"
        }

        // 6. רישום ביומן אירועים מקומי מבודד
        try {
            LocalCallLogger.logEvent(
                context = applicationContext,
                rawNumber = rawNumberForLog,
                normalizedNumber = normalizedNumberForLog,
                appDecision = appDecision,
                decisionReason = decisionReason,
                dispatchStatus = dispatchStatus
            )
        } catch (_: Exception) {
        }
    }
}
