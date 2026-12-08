package com.smartcall.tester

import android.Manifest
import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import android.view.LayoutInflater
import android.view.View
import android.view.Window
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat

object CarrierMmiHelper {

    interface StatusCallback {
        fun onStatusResult(rawResponse: String, parsedMessage: String, isActive: Boolean, targetNumber: String?)
    }

    private var activeLoadingDialog: Dialog? = null

    /**
     * מציג חלון טעינה אלגנטי בזמן תקשורת מול הרשת
     */
    fun showLoading(context: Context, title: String, message: String) {
        dismissLoading()
        try {
            val dialog = Dialog(context)
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val view = LayoutInflater.from(context).inflate(R.layout.dialog_loading, null)
            view.findViewById<TextView>(R.id.tvLoadingTitle).text = title
            view.findViewById<TextView>(R.id.tvLoadingMessage).text = message

            dialog.setContentView(view)
            dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            dialog.setCancelable(true)
            dialog.show()
            activeLoadingDialog = dialog
        } catch (_: Exception) {}
    }

    fun dismissLoading() {
        try {
            activeLoadingDialog?.dismiss()
            activeLoadingDialog = null
        } catch (_: Exception) {}
    }

    /**
     * מפעיל הפניית שיחות ברשת הסלולר.
     */
    fun activateCfb(context: Context, targetNumber: String) {
        val normalized = PhoneNormalizer.normalizeIsraeliNumber(targetNumber)
        if (normalized.isNullOrEmpty()) {
            Toast.makeText(context, "שגיאה: מספר היעד אינו תקין", Toast.LENGTH_LONG).show()
            return
        }

        val mmiCode = "**67*$normalized#"
        showLoading(context, "מפעיל הפניה...", "מעדכן את ההגדרות מול חברת הסלולר, אנא המתן...")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            try {
                val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                if (telephonyManager != null) {
                    val handler = Handler(Looper.getMainLooper())
                    telephonyManager.sendUssdRequest(
                        mmiCode,
                        object : TelephonyManager.UssdResponseCallback() {
                            override fun onReceiveUssdResponse(
                                telephonyManager: TelephonyManager?,
                                request: String?,
                                response: CharSequence?
                            ) {
                                dismissLoading()
                                RulePreferences.setCfbVerified(context, true, normalized)
                                showActionDialog(
                                    context = context,
                                    title = "ההפניה הופעלה בהצלחה",
                                    description = "שיחות נבחרות שיידחו יועברו כעת אל:",
                                    target = PhoneNormalizer.formatForDisplay(normalized),
                                    isSuccess = true
                                )
                            }

                            override fun onReceiveUssdResponseFailed(
                                telephonyManager: TelephonyManager?,
                                request: String?,
                                failureCode: Int
                            ) {
                                dismissLoading()
                                executeMmi(context, mmiCode)
                            }
                        },
                        handler
                    )
                    return
                }
            } catch (_: Exception) {
                dismissLoading()
            }
        }

        executeMmi(context, mmiCode)
        Handler(Looper.getMainLooper()).postDelayed({
            dismissLoading()
        }, 3500)
    }

    /**
     * מבטל הפניית שיחות ברשת הסלולר.
     */
    fun deactivateCfb(context: Context) {
        val mmiCode = "##67#"
        showLoading(context, "מבטל הפניה...", "מעדכן את ההגדרות מול חברת הסלולר, אנא המתן...")
        // הגנה מיידית: סימון הניתוב ככבוי באפליקציה למניעת דחיית שיחות בזמן ביטול
        RulePreferences.setCfbVerified(context, false, "")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            try {
                val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                if (telephonyManager != null) {
                    val handler = Handler(Looper.getMainLooper())
                    telephonyManager.sendUssdRequest(
                        mmiCode,
                        object : TelephonyManager.UssdResponseCallback() {
                            override fun onReceiveUssdResponse(
                                telephonyManager: TelephonyManager?,
                                request: String?,
                                response: CharSequence?
                            ) {
                                dismissLoading()
                                RulePreferences.setCfbVerified(context, false, "")
                                showActionDialog(
                                    context = context,
                                    title = "ההפניה בוטלה בהצלחה",
                                    description = "כל השיחות יצלצלו כרגיל במכשיר.",
                                    target = null,
                                    isSuccess = true
                                )
                            }

                            override fun onReceiveUssdResponseFailed(
                                telephonyManager: TelephonyManager?,
                                request: String?,
                                failureCode: Int
                            ) {
                                dismissLoading()
                                RulePreferences.setCfbVerified(context, false, "")
                                executeMmi(context, mmiCode)
                            }
                        },
                        handler
                    )
                    return
                }
            } catch (_: Exception) {
                dismissLoading()
            }
        }

        executeMmi(context, mmiCode)
        Handler(Looper.getMainLooper()).postDelayed({
            dismissLoading()
        }, 3500)
    }

    /**
     * בודק את מצב הפניית השיחות מול הספק.
     */
    fun queryCfbStatus(context: Context, callback: StatusCallback? = null) {
        val mmiCode = "*#67#"
        showLoading(context, "בודק מצב הפניה...", "מקבל את נתוני השיחות מחברת הסלולר, אנא המתן...")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {

            try {
                val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                if (telephonyManager != null) {
                    val handler = Handler(Looper.getMainLooper())
                    telephonyManager.sendUssdRequest(
                        mmiCode,
                        object : TelephonyManager.UssdResponseCallback() {
                            override fun onReceiveUssdResponse(
                                telephonyManager: TelephonyManager?,
                                request: String?,
                                response: CharSequence?
                            ) {
                                dismissLoading()
                                val rawText = response?.toString() ?: ""
                                showCleanStatusDialog(context, rawText, callback)
                            }

                            override fun onReceiveUssdResponseFailed(
                                telephonyManager: TelephonyManager?,
                                request: String?,
                                failureCode: Int
                            ) {
                                dismissLoading()
                                RulePreferences.setCfbVerified(context, false, "")
                                fallbackDialQuery(context)
                            }
                        },
                        handler
                    )
                    return
                }
            } catch (_: Exception) {
                dismissLoading()
            }
        }

        dismissLoading()
        fallbackDialQuery(context)
    }

    private fun fallbackDialQuery(context: Context) {
        executeMmi(context, "*#67#")
    }

    /**
     * מציג דיאלוג מודרני בעיצוב Material 3 בשפה פשוטה לחלוטין וללא עיגולים מכוערים
     */
    private fun showCleanStatusDialog(context: Context, rawText: String, callback: StatusCallback?) {
        val voiceRegex = Regex("""(?:קול|Voice):\s*(\+?[0-9]+|ללא העברה|Not forwarded|Disabled)""", RegexOption.IGNORE_CASE)
        val match = voiceRegex.find(rawText)

        var isActive = false
        var target: String? = null

        if (match != null) {
            val statusValue = match.groupValues[1].trim()
            if (statusValue.contains("ללא") || statusValue.contains("Not", ignoreCase = true) || statusValue.contains("Disable", ignoreCase = true)) {
                isActive = false
            } else {
                isActive = true
                target = PhoneNormalizer.formatForDisplay(statusValue)
            }
        } else {
            if (!rawText.contains("ללא העברה", ignoreCase = true)) {
                val numMatch = Regex("""\+?972[0-9]{8,9}|0[2-9][0-9]{7,8}""").find(rawText)
                if (numMatch != null) {
                    isActive = true
                    target = PhoneNormalizer.formatForDisplay(numMatch.value)
                }
            }
        }

        callback?.onStatusResult(rawText, if (isActive) "פעילה" else "כבויה", isActive, target)

        // סנכרון מצב מאומת מול הרשת ב-RulePreferences (הגנת Fail-Open מוחלטת)
        RulePreferences.setCfbVerified(context, isActive, target)

        if (isActive && !target.isNullOrBlank()) {
            showActionDialog(
                context = context,
                title = "ההפניה פעילה",
                description = "שיחות נבחרות מועברות כעת למספר:",
                target = target,
                isSuccess = true
            )
        } else {
            showActionDialog(
                context = context,
                title = "ההפניה כבויה",
                description = "כל השיחות מגיעות ומצלצלות כרגיל בטלפון.",
                target = null,
                isSuccess = false
            )
        }
    }

    private fun showActionDialog(
        context: Context,
        title: String,
        description: String,
        target: String?,
        isSuccess: Boolean
    ) {
        try {
            val dialog = Dialog(context)
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val view = LayoutInflater.from(context).inflate(R.layout.dialog_status_result, null)

            val tvIcon = view.findViewById<TextView>(R.id.tvStatusIcon)
            val tvTitle = view.findViewById<TextView>(R.id.tvStatusTitle)
            val tvDesc = view.findViewById<TextView>(R.id.tvStatusDescription)
            val tvTargetPill = view.findViewById<TextView>(R.id.tvStatusTargetPill)
            val btnClose = view.findViewById<Button>(R.id.btnStatusClose)

            if (isSuccess && !target.isNullOrBlank()) {
                tvIcon.text = "✓"
                tvIcon.setBackgroundResource(R.drawable.bg_avatar_circle)
                tvIcon.backgroundTintList = ContextCompat.getColorStateList(context, R.color.success_green)
                tvTitle.text = title
                tvDesc.text = description
                tvTargetPill.visibility = View.VISIBLE
                tvTargetPill.text = target
            } else if (isSuccess) {
                tvIcon.text = "✓"
                tvIcon.setBackgroundResource(R.drawable.bg_avatar_circle)
                tvIcon.backgroundTintList = ContextCompat.getColorStateList(context, R.color.success_green)
                tvTitle.text = title
                tvDesc.text = description
                tvTargetPill.visibility = View.GONE
            } else {
                tvIcon.text = "–"
                tvIcon.setBackgroundResource(R.drawable.bg_avatar_circle)
                tvIcon.backgroundTintList = ContextCompat.getColorStateList(context, R.color.text_inactive)
                tvTitle.text = title
                tvDesc.text = description
                tvTargetPill.visibility = View.GONE
            }

            btnClose.setOnClickListener {
                dialog.dismiss()
            }

            dialog.setContentView(view)
            dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            dialog.show()
        } catch (_: Exception) {
            AlertDialog.Builder(context)
                .setTitle(title)
                .setMessage(if (!target.isNullOrBlank()) "$description $target" else description)
                .setPositiveButton("הבנתי", null)
                .show()
        }
    }

    private fun executeMmi(context: Context, mmiCode: String) {
        try {
            val encoded = Uri.encode(mmiCode)
            val callUri = Uri.parse("tel:$encoded")

            val intent = Intent(Intent.ACTION_CALL, callUri).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (_: SecurityException) {
            try {
                val encoded = Uri.encode(mmiCode)
                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$encoded")).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(dialIntent)
            } catch (e: Exception) {
                Toast.makeText(context, "שגיאה בשיגור פקודה: ${e.message}", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "שגיאה בשיגור פקודה: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
