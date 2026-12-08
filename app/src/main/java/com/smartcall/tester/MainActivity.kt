package com.smartcall.tester

import android.Manifest
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    // Tab buttons & containers
    private lateinit var tabDashboard: TextView
    private lateinit var tabContacts: TextView
    private lateinit var tabLogs: TextView
    private lateinit var layoutDashboard: View
    private lateinit var layoutContacts: View
    private lateinit var layoutLogs: View

    // Header & Permissions
    private lateinit var tvHeaderStatusBadge: TextView
    private lateinit var cardOnboardingGuide: View
    private lateinit var btnCloseOnboarding: View
    private lateinit var btnDismissOnboarding: Button
    private lateinit var tvRoleStatus: TextView
    private lateinit var btnEnableRole: Button
    private lateinit var tvContactsPermStatus: TextView
    private lateinit var btnEnableContacts: Button

    // CFB & Rule Mode
    private lateinit var etTargetNumber: EditText
    private lateinit var btnSaveTarget: Button
    private lateinit var btnActivateCfb: Button
    private lateinit var btnDeactivateCfb: Button
    private lateinit var btnQueryCfb: Button
    private lateinit var tvCfbStatusIndicator: TextView
    private lateinit var tvCfbNetworkStatus: TextView
    private lateinit var cbForwardPrivateNumbers: CheckBox
    private lateinit var rgRuleMode: RadioGroup
    private lateinit var rbForwardSelected: RadioButton
    private lateinit var rbExcludeSelected: RadioButton
    private lateinit var tvRuleSummaryLine1: TextView
    private lateinit var tvRuleSummaryLine2: TextView

    // Simulator
    private lateinit var etSimulateNumber: EditText
    private lateinit var btnSimulateCheck: Button
    private lateinit var tvSimulateResult: TextView

    // Contacts Tab
    private lateinit var etSearchContacts: EditText
    private lateinit var btnAddCustomNumber: Button
    private lateinit var tvSelectionCounter: TextView
    private lateinit var btnSelectAll: Button
    private lateinit var btnDeselectAll: Button
    private lateinit var rvContacts: RecyclerView
    private lateinit var tvEmptyContacts: TextView
    private var contactsAdapter: ContactsAdapter? = null
    private var allContactsList: List<ContactItem> = emptyList()

    // Logs Tab (Structured Call Log)
    private lateinit var rvCallLogs: RecyclerView
    private lateinit var tvEmptyCallLogs: TextView
    private lateinit var btnRefreshLogs: Button
    private lateinit var btnClearLogs: Button
    private lateinit var tvToggleTechnicalLog: TextView
    private lateinit var tvLogs: TextView
    private var callLogsAdapter: CallLogsAdapter? = null

    // Background log refresher
    private val handler = Handler(Looper.getMainLooper())
    private val logRunnable = object : Runnable {
        override fun run() {
            refreshLogs()
            updateStatuses()
            handler.postDelayed(this, 3000)
        }
    }

    companion object {
        private const val REQ_ROLE = 1001
        private const val REQ_PERMS = 1002
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initViews()
        setupTabs()
        setupDashboard()
        setupSimulator()
        setupContactsTab()
        setupLogsTab()

        updateStatuses()
        loadContactsInBackground()

        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        updateStatuses()
        refreshLogs()
        handler.post(logRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(logRunnable)
    }

    private fun initViews() {
        tabDashboard = findViewById(R.id.tabDashboard)
        tabContacts = findViewById(R.id.tabContacts)
        tabLogs = findViewById(R.id.tabLogs)
        layoutDashboard = findViewById(R.id.layoutDashboard)
        layoutContacts = findViewById(R.id.layoutContacts)
        layoutLogs = findViewById(R.id.layoutLogs)

        tvHeaderStatusBadge = findViewById(R.id.tvHeaderStatusBadge)
        cardOnboardingGuide = findViewById(R.id.cardOnboardingGuide)
        btnCloseOnboarding = findViewById(R.id.btnCloseOnboarding)
        btnDismissOnboarding = findViewById(R.id.btnDismissOnboarding)
        tvRoleStatus = findViewById(R.id.tvRoleStatus)
        btnEnableRole = findViewById(R.id.btnEnableRole)
        tvContactsPermStatus = findViewById(R.id.tvContactsPermStatus)
        btnEnableContacts = findViewById(R.id.btnEnableContacts)

        etTargetNumber = findViewById(R.id.etTargetNumber)
        btnSaveTarget = findViewById(R.id.btnSaveTarget)
        btnActivateCfb = findViewById(R.id.btnActivateCfb)
        btnDeactivateCfb = findViewById(R.id.btnDeactivateCfb)
        btnQueryCfb = findViewById(R.id.btnQueryCfb)
        tvCfbStatusIndicator = findViewById(R.id.tvCfbStatusIndicator)
        tvCfbNetworkStatus = findViewById(R.id.tvCfbNetworkStatus)
        cbForwardPrivateNumbers = findViewById(R.id.cbForwardPrivateNumbers)
        rgRuleMode = findViewById(R.id.rgRuleMode)
        rbForwardSelected = findViewById(R.id.rbForwardSelected)
        rbExcludeSelected = findViewById(R.id.rbExcludeSelected)
        tvRuleSummaryLine1 = findViewById(R.id.tvRuleSummaryLine1)
        tvRuleSummaryLine2 = findViewById(R.id.tvRuleSummaryLine2)

        etSimulateNumber = findViewById(R.id.etSimulateNumber)
        btnSimulateCheck = findViewById(R.id.btnSimulateCheck)
        tvSimulateResult = findViewById(R.id.tvSimulateResult)

        etSearchContacts = findViewById(R.id.etSearchContacts)
        btnAddCustomNumber = findViewById(R.id.btnAddCustomNumber)
        tvSelectionCounter = findViewById(R.id.tvSelectionCounter)
        btnSelectAll = findViewById(R.id.btnSelectAll)
        btnDeselectAll = findViewById(R.id.btnDeselectAll)
        rvContacts = findViewById(R.id.rvContacts)
        tvEmptyContacts = findViewById(R.id.tvEmptyContacts)

        rvCallLogs = findViewById(R.id.rvCallLogs)
        tvEmptyCallLogs = findViewById(R.id.tvEmptyCallLogs)
        btnRefreshLogs = findViewById(R.id.btnRefreshLogs)
        btnClearLogs = findViewById(R.id.btnClearLogs)
        tvToggleTechnicalLog = findViewById(R.id.tvToggleTechnicalLog)
        tvLogs = findViewById(R.id.tvLogs)
    }

    private fun setupTabs() {
        val selectTab = { tab: Int ->
            tabDashboard.setBackgroundResource(if (tab == 0) R.drawable.bg_tab_selected else R.drawable.bg_tab_unselected)
            tabDashboard.setTextColor(ContextCompat.getColor(this, if (tab == 0) R.color.primary else R.color.text_inactive))

            tabContacts.setBackgroundResource(if (tab == 1) R.drawable.bg_tab_selected else R.drawable.bg_tab_unselected)
            tabContacts.setTextColor(ContextCompat.getColor(this, if (tab == 1) R.color.primary else R.color.text_inactive))

            tabLogs.setBackgroundResource(if (tab == 2) R.drawable.bg_tab_selected else R.drawable.bg_tab_unselected)
            tabLogs.setTextColor(ContextCompat.getColor(this, if (tab == 2) R.color.primary else R.color.text_inactive))

            layoutDashboard.visibility = if (tab == 0) View.VISIBLE else View.GONE
            layoutContacts.visibility = if (tab == 1) View.VISIBLE else View.GONE
            layoutLogs.visibility = if (tab == 2) View.VISIBLE else View.GONE

            if (tab == 1 && allContactsList.isEmpty()) {
                loadContactsInBackground()
            }
            if (tab == 2) {
                refreshLogs()
            }
        }

        tabDashboard.setOnClickListener { selectTab(0) }
        tabContacts.setOnClickListener { selectTab(1) }
        tabLogs.setOnClickListener { selectTab(2) }
    }

    private fun setupDashboard() {
        setupOnboardingGuide()

        tvHeaderStatusBadge.setOnClickListener {
            var isRoleHeld = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = getSystemService(RoleManager::class.java)
                isRoleHeld = roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
            }
            val hasContacts = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

            if (!isRoleHeld) {
                requestCallScreeningRole()
            } else if (!hasContacts) {
                requestAllPermissions()
            } else {
                val newState = !RulePreferences.isServiceEnabled(this)
                RulePreferences.setServiceEnabled(this, newState)
                updateStatuses()
                val msg = if (newState) "השירות הופעל מחדש ✅" else "השירות כובה לגמרי - כל השיחות יצלצלו כרגיל ⛔"
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
        }

        val savedTarget = RulePreferences.getForwardTarget(this)
        etTargetNumber.setText(savedTarget)

        btnSaveTarget.setOnClickListener {
            val input = etTargetNumber.text.toString().trim()
            if (input.isEmpty()) {
                RulePreferences.setForwardTarget(this, "")
                Toast.makeText(this, "מספר היעד נוקה", Toast.LENGTH_SHORT).show()
                updateRuleSummary()
                return@setOnClickListener
            }

            val normalized = PhoneNormalizer.normalizeIsraeliNumber(input)
            if (!normalized.isNullOrEmpty()) {
                RulePreferences.setForwardTarget(this, normalized)
                etTargetNumber.setText(normalized)
                Toast.makeText(this, "מספר היעד נשמר", Toast.LENGTH_SHORT).show()
                updateRuleSummary()
            } else {
                Toast.makeText(this, "שגיאה: מספר היעד אינו תקין", Toast.LENGTH_LONG).show()
            }
        }

        btnActivateCfb.setOnClickListener {
            val target = etTargetNumber.text.toString().trim()
            if (target.isEmpty()) {
                Toast.makeText(this, "אנא הזן ושמור מספר יעד תחילה", Toast.LENGTH_SHORT).show()
            } else {
                CarrierMmiHelper.activateCfb(this, target)
                Handler(Looper.getMainLooper()).postDelayed({
                    updateCfbNetworkStatus()
                    updateRuleSummary()
                }, 3600)
            }
        }

        btnDeactivateCfb.setOnClickListener {
            CarrierMmiHelper.deactivateCfb(this)
            updateCfbNetworkStatus()
            updateRuleSummary()
        }

        btnQueryCfb.setOnClickListener {
            CarrierMmiHelper.queryCfbStatus(this, object : CarrierMmiHelper.StatusCallback {
                override fun onStatusResult(rawResponse: String, parsedMessage: String, isActive: Boolean, targetNumber: String?) {
                    runOnUiThread {
                        updateCfbNetworkStatus()
                        updateRuleSummary()
                    }
                }
            })
        }

        cbForwardPrivateNumbers.isChecked = RulePreferences.shouldForwardPrivateNumbers(this)
        cbForwardPrivateNumbers.setOnCheckedChangeListener { _, isChecked ->
            RulePreferences.setForwardPrivateNumbers(this, isChecked)
            updateRuleSummary()
        }

        val currentMode = RulePreferences.getRuleMode(this)
        if (currentMode == RulePreferences.MODE_EXCLUDE_SELECTED) {
            rbExcludeSelected.isChecked = true
        } else {
            rbForwardSelected.isChecked = true
        }

        rgRuleMode.setOnCheckedChangeListener { _, checkedId ->
            val newMode = if (checkedId == R.id.rbExcludeSelected) {
                RulePreferences.MODE_EXCLUDE_SELECTED
            } else {
                RulePreferences.MODE_FORWARD_SELECTED
            }
            RulePreferences.setRuleMode(this, newMode)
            updateRuleSummary()
        }

        btnEnableRole.setOnClickListener {
            requestCallScreeningRole()
        }

        btnEnableContacts.setOnClickListener {
            requestAllPermissions()
        }

        updateRuleSummary()
    }

    private fun setupOnboardingGuide() {
        if (RulePreferences.isOnboardingDismissed(this)) {
            cardOnboardingGuide.visibility = View.GONE
            return
        }

        val dismissAction = {
            RulePreferences.setOnboardingDismissed(this, true)
            cardOnboardingGuide.animate()
                .alpha(0f)
                .setDuration(200)
                .withEndAction {
                    cardOnboardingGuide.visibility = View.GONE
                }
                .start()
        }

        btnDismissOnboarding.setOnClickListener { dismissAction() }
        btnCloseOnboarding.setOnClickListener { dismissAction() }
    }

    private fun setupSimulator() {
        btnSimulateCheck.setOnClickListener {
            val input = etSimulateNumber.text.toString().trim()
            val isServiceEnabled = RulePreferences.isServiceEnabled(this)
            val isCfbActive = RulePreferences.isCfbVerifiedActive(this)
            val target = RulePreferences.getForwardTarget(this)
            val forwardPrivate = RulePreferences.shouldForwardPrivateNumbers(this)

            if (!isServiceEnabled) {
                tvSimulateResult.text = "⛔ תוצאה: השיחה תאושר ותצלצל כרגיל במכשיר!\nהסיבה: השירות כבוי ידנית (לחץ על 'שירות: כבוי' למעלה להפעלה מחדש)."
                tvSimulateResult.setTextColor(0xFFDC2626.toInt())
                return@setOnClickListener
            }

            // בדיקת שיחה חסויה בסימולטור
            if (input.equals("חסוי", ignoreCase = true) || input.equals("unknown", ignoreCase = true) || input == "0") {
                if (!isCfbActive) {
                    tvSimulateResult.text = "🔔 תוצאה: שיחה חסויה תצלצל רגיל במכשיר.\nהסיבה: הניתוב ברשת כבוי (הגנת ברזל: שום שיחה אינה נדחית)."
                    tvSimulateResult.setTextColor(0xFF2563EB.toInt())
                } else if (forwardPrivate) {
                    tvSimulateResult.text = "↪️ תוצאה: שיחה חסויה תידחה ותופנה ליעד ($target)!\nהסיבה: מוגדר להפנות שיחות ממספרים חסויים כשההפניה פעילה."
                    tvSimulateResult.setTextColor(0xFF16A34A.toInt())
                } else {
                    tvSimulateResult.text = "🔔 תוצאה: שיחה חסויה תצלצל רגיל במכשיר.\nהסיבה: לא הוגדרה הפניה למספרים חסויים."
                    tvSimulateResult.setTextColor(0xFF2563EB.toInt())
                }
                return@setOnClickListener
            }

            val normalized = PhoneNormalizer.normalizeIsraeliNumber(input)
            if (normalized.isNullOrEmpty()) {
                tvSimulateResult.text = "⚠️ המספר שהוזן אינו תקין. במצב כזה השיחה תאושר כרגיל לצלצול במכשיר."
                tvSimulateResult.setTextColor(0xFFDC2626.toInt())
                return@setOnClickListener
            }

            if (!isCfbActive) {
                tvSimulateResult.text = "🔔 תוצאה: השיחה תאושר ותצלצל כרגיל במכשיר!\nהסיבה: הגנת ברזל - הניתוב ברשת (CFB) כבוי או לא אומת. האפליקציה אינה דוחה אף שיחה."
                tvSimulateResult.setTextColor(0xFF2563EB.toInt())
                return@setOnClickListener
            }

            if (target.isEmpty()) {
                tvSimulateResult.text = "⚠️ לא הוגדר מספר יעד להפניה. כל השיחות יאושרו ויצלצלו במכשיר."
                tvSimulateResult.setTextColor(0xFFD97706.toInt())
                return@setOnClickListener
            }

            val ruleMode = RulePreferences.getRuleMode(this)
            val selected = RulePreferences.getSelectedNumbers(this)
            val isSelected = selected.contains(normalized)

            if (ruleMode == RulePreferences.MODE_FORWARD_SELECTED) {
                if (isSelected) {
                    tvSimulateResult.text = "↪️ תוצאה: השיחה תידחה ללא צלצול ותופנה ליעד ($target)!\nהסיבה: המספר $normalized נבחר ברשימת ההפניה והניתוב ברשת פעיל."
                    tvSimulateResult.setTextColor(0xFF16A34A.toInt())
                } else {
                    tvSimulateResult.text = "🔔 תוצאה: השיחה תאושר ותצלצל רגיל במכשיר.\nהסיבה: המספר $normalized אינו ברשימת הנבחרים."
                    tvSimulateResult.setTextColor(0xFF2563EB.toInt())
                }
            } else {
                if (isSelected) {
                    tvSimulateResult.text = "🔔 תוצאה: השיחה תאושר ותצלצל רגיל במכשיר.\nהסיבה: המספר $normalized מוחרג במפורש (הגנה על מספר חשוב)."
                    tvSimulateResult.setTextColor(0xFF2563EB.toInt())
                } else {
                    tvSimulateResult.text = "↪️ תוצאה: השיחה תידחה ללא צלצול ותופנה ליעד ($target)!\nהסיבה: המספר $normalized אינו מוחרג, ולכן מופנה כברירת מחדל."
                    tvSimulateResult.setTextColor(0xFF16A34A.toInt())
                }
            }
        }
    }

    private fun setupContactsTab() {
        rvContacts.layoutManager = LinearLayoutManager(this)

        etSearchContacts.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                contactsAdapter?.filter(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnAddCustomNumber.setOnClickListener {
            showAddCustomNumberDialog(null)
        }

        btnSelectAll.setOnClickListener {
            val allNumbers = allContactsList.map { it.normalizedNumber }.toSet()
            RulePreferences.setSelectedNumbers(this, allNumbers)
            contactsAdapter?.selectAll(true)
            updateSelectionCounter()
            updateRuleSummary()
        }

        btnDeselectAll.setOnClickListener {
            RulePreferences.setSelectedNumbers(this, emptySet())
            contactsAdapter?.selectAll(false)
            updateSelectionCounter()
            updateRuleSummary()
        }
    }

    private fun setupLogsTab() {
        rvCallLogs.layoutManager = LinearLayoutManager(this)
        callLogsAdapter = CallLogsAdapter(LocalCallLogger.getCallRecords(this)) { record ->
            openContactInDeviceApp(record)
        }
        rvCallLogs.adapter = callLogsAdapter

        btnRefreshLogs.setOnClickListener { refreshLogs() }
        btnClearLogs.setOnClickListener {
            LocalCallLogger.clear(this)
            refreshLogs()
        }

        tvToggleTechnicalLog.setOnClickListener {
            if (tvLogs.visibility == View.VISIBLE) {
                tvLogs.visibility = View.GONE
                tvToggleTechnicalLog.text = "▶ הצג לוג טכני מלא (למפתחים)"
            } else {
                tvLogs.visibility = View.VISIBLE
                tvToggleTechnicalLog.text = "▼ הסתר לוג טכני"
            }
        }
    }

    /**
     * פותח דיאלוג להוספת מספר טלפון ידני (מחוץ לאנשי הקשר)
     */
    private fun showAddCustomNumberDialog(initialNumber: String?) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_custom_number, null)
        val etPhone = dialogView.findViewById<EditText>(R.id.etCustomPhone)
        val etName = dialogView.findViewById<EditText>(R.id.etCustomName)

        if (!initialNumber.isNullOrBlank()) {
            etPhone.setText(initialNumber)
        }

        AlertDialog.Builder(this)
            .setView(dialogView)
            .setPositiveButton("הוסף לרשימה") { _, _ ->
                val phoneInput = etPhone.text.toString().trim()
                val nameInput = etName.text.toString().trim()

                val normalized = PhoneNormalizer.normalizeIsraeliNumber(phoneInput)
                if (normalized.isNullOrEmpty()) {
                    Toast.makeText(this, "שגיאה: המספר שהוזן אינו תקין", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }

                RulePreferences.addCustomContact(this, normalized, nameInput)
                // טוסט נקי ומדויק לפי בקשת המשתמש
                Toast.makeText(this, "המספר נוסף לרשימה", Toast.LENGTH_SHORT).show()
                loadContactsInBackground()
            }
            .setNegativeButton("ביטול", null)
            .show()
    }

    /**
     * מטפל באינטגרציה מערכתית: שיתוף מספר מאפליקציה חיצונית או בחירת טקסט במערכת
     */
    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        var potentialNumber: String? = null

        when (intent.action) {
            Intent.ACTION_SEND -> {
                if ("text/plain" == intent.type) {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                    if (!sharedText.isNullOrBlank()) {
                        potentialNumber = extractPotentialPhoneNumber(sharedText)
                    }
                }
            }
            Intent.ACTION_PROCESS_TEXT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val selectedText = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
                    if (!selectedText.isNullOrBlank()) {
                        potentialNumber = extractPotentialPhoneNumber(selectedText)
                    }
                }
            }
            Intent.ACTION_DIAL, Intent.ACTION_VIEW -> {
                val dataUri = intent.data
                if (dataUri != null && "tel" == dataUri.scheme) {
                    potentialNumber = dataUri.schemeSpecificPart
                }
            }
        }

        if (!potentialNumber.isNullOrBlank()) {
            tabContacts.performClick()
            showAddCustomNumberDialog(potentialNumber)
        }
    }

    private fun extractPotentialPhoneNumber(text: String): String {
        val trimmed = text.trim()
        val normalized = PhoneNormalizer.normalizeIsraeliNumber(trimmed)
        if (normalized != null) return normalized

        val phonePattern = Regex("""(?:\+972|00972|0)[0-9\-\s]{7,15}""")
        val match = phonePattern.find(trimmed)
        return match?.value?.trim() ?: trimmed
    }

    private fun loadContactsInBackground() {
        tvEmptyContacts.visibility = View.VISIBLE
        tvEmptyContacts.text = "טוען נתונים מהמכשיר..."

        Thread {
            val contacts = ContactsRepository.loadContacts(this)
            runOnUiThread {
                allContactsList = contacts
                contactsAdapter = ContactsAdapter(
                    allContacts = contacts,
                    onSelectionChanged = { item, isSelected ->
                        RulePreferences.toggleNumber(this, item.normalizedNumber, isSelected)
                        updateSelectionCounter()
                        updateRuleSummary()
                    },
                    onDeleteCustom = { customItem ->
                        AlertDialog.Builder(this)
                            .setTitle("מחיקת מספר ידני")
                            .setMessage("האם למחוק את המספר ${customItem.normalizedNumber} (${customItem.name}) מהרשימה?")
                            .setPositiveButton("מחק") { _, _ ->
                                RulePreferences.removeCustomContact(this, customItem.normalizedNumber)
                                loadContactsInBackground()
                            }
                            .setNegativeButton("ביטול", null)
                            .show()
                    },
                    onOpenContact = { contactItem ->
                        openDeviceContact(contactItem)
                    }
                )
                rvContacts.adapter = contactsAdapter
                tvEmptyContacts.visibility = if (contacts.isEmpty()) View.VISIBLE else View.GONE
                if (contacts.isEmpty()) {
                    tvEmptyContacts.text = "לא נמצאו אנשי קשר בעלי מספר טלפון במכשיר."
                }
                updateSelectionCounter()
                updateRuleSummary()
            }
        }.start()
    }

    private fun updateSelectionCounter() {
        val selectedCount = RulePreferences.getSelectedNumbers(this).size
        val totalCount = allContactsList.size
        tvSelectionCounter.text = "נבחרו: $selectedCount מתוך $totalCount"
    }

    /**
     * חלוקה מדויקת ל-2 שורות כפי שהמשתמש ביקש:
     * שורה 1: כלל ההעברה ומספר המסומנים
     * שורה 2: "כל שאר השיחות יצלצלו כרגיל במכשיר."
     */
    private fun updateRuleSummary() {
        val count = RulePreferences.getSelectedNumbers(this).size
        val mode = RulePreferences.getRuleMode(this)
        val target = RulePreferences.getForwardTarget(this)
        val isCfbActive = RulePreferences.isCfbVerifiedActive(this)
        val forwardPrivate = RulePreferences.shouldForwardPrivateNumbers(this)

        val isServiceEnabled = RulePreferences.isServiceEnabled(this)
        val targetText = if (target.isNotBlank()) "ליעד $target" else "לא הוגדר יעד"
        val privateText = if (forwardPrivate) " (כולל חסויים)" else ""

        if (!isServiceEnabled) {
            tvRuleSummaryLine1.text = "השירות כבוי ידנית: האפליקציה אינה מסננת שיחות."
            tvRuleSummaryLine2.text = "כל השיחות יצלצלו כרגיל במכשיר (לחץ על 'שירות: כבוי' למעלה להפעלה)."
        } else if (!isCfbActive) {
            tvRuleSummaryLine1.text = "מצב בטוח: ההפניה ברשת כבויה - אין חסימת שיחות!"
            tvRuleSummaryLine2.text = "כל השיחות (כולל $count המסומנים ברשימה) יצלצלו כרגיל במכשיר."
        } else if (mode == RulePreferences.MODE_FORWARD_SELECTED) {
            tvRuleSummaryLine1.text = "מצב פעיל: העברת $count מספרי טלפון נבחרים$privateText $targetText."
            tvRuleSummaryLine2.text = "כל שאר השיחות יצלצלו כרגיל במכשיר."
        } else {
            tvRuleSummaryLine1.text = "מצב פעיל: החרגת $count מספרי טלפון לצלצול רגיל (שאר השיחות$privateText $targetText)."
            tvRuleSummaryLine2.text = "כל שאר השיחות יצלצלו כרגיל במכשיר."
        }
    }

    private fun updateCfbNetworkStatus() {
        val isCfbActive = RulePreferences.isCfbVerifiedActive(this)
        val verifiedTarget = RulePreferences.getCfbVerifiedTarget(this)

        if (isCfbActive && verifiedTarget.isNotBlank()) {
            tvCfbStatusIndicator.backgroundTintList = ContextCompat.getColorStateList(this, R.color.success_green)
            tvCfbNetworkStatus.text = "סטטוס ברשת: ההפניה פעילה ומאומתת אל $verifiedTarget"
            tvCfbNetworkStatus.setTextColor(0xFF15803D.toInt())
        } else {
            tvCfbStatusIndicator.backgroundTintList = ContextCompat.getColorStateList(this, R.color.text_inactive)
            tvCfbNetworkStatus.text = "סטטוס ברשת: כבוי (הגנת מעבר פתוח: כל השיחות מצלצלות במכשיר)"
            tvCfbNetworkStatus.setTextColor(0xFF64748B.toInt())
        }
    }

    private fun updateStatuses() {
        var isRoleHeld = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            isRoleHeld = roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        }

        tvRoleStatus.text = if (isRoleHeld) "ברירת מחדל לסינון שיחות: 🟢 מורשה ופעיל" else "ברירת מחדל לסינון שיחות: 🔴 לא מורשה (יש להפעיל)"
        btnEnableRole.visibility = if (isRoleHeld) View.GONE else View.VISIBLE

        val hasContacts = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        tvContactsPermStatus.text = if (hasContacts) "הרשאת אנשי קשר: 🟢 מאושרת" else "הרשאת אנשי קשר: ⚠️ לא מאושרת"
        btnEnableContacts.visibility = if (hasContacts) View.GONE else View.VISIBLE

        val isServiceEnabled = RulePreferences.isServiceEnabled(this)
        if (isRoleHeld && hasContacts) {
            if (isServiceEnabled) {
                tvHeaderStatusBadge.text = "שירות: פעיל ✅"
                tvHeaderStatusBadge.setTextColor(0xFF10B981.toInt())
                tvHeaderStatusBadge.setBackgroundColor(0xFF1E293B.toInt())
            } else {
                tvHeaderStatusBadge.text = "שירות: כבוי ⛔"
                tvHeaderStatusBadge.setTextColor(0xFFFCA5A5.toInt())
                tvHeaderStatusBadge.setBackgroundColor(0xFF7F1D1D.toInt())
            }
        } else {
            tvHeaderStatusBadge.text = "שירות: לא מוגדר ⚠️"
            tvHeaderStatusBadge.setTextColor(0xFFEF4444.toInt())
            tvHeaderStatusBadge.setBackgroundColor(0xFF1E293B.toInt())
        }

        updateCfbNetworkStatus()
        updateRuleSummary()
    }

    private fun requestCallScreeningRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true) {
                if (!roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                    val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                    startActivityForResult(intent, REQ_ROLE)
                } else {
                    Toast.makeText(this, "השירות כבר מוגדר כברירת מחדל", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun requestAllPermissions() {
        val perms = arrayOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE
        )
        ActivityCompat.requestPermissions(this, perms, REQ_PERMS)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        updateStatuses()
        loadContactsInBackground()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        updateStatuses()
    }

    private fun refreshLogs() {
        val records = LocalCallLogger.getCallRecords(this)
        if (callLogsAdapter == null) {
            callLogsAdapter = CallLogsAdapter(records) { record ->
                openContactInDeviceApp(record)
            }
            rvCallLogs.adapter = callLogsAdapter
        } else {
            callLogsAdapter?.updateData(records)
        }

        tvEmptyCallLogs.visibility = if (records.isEmpty()) View.VISIBLE else View.GONE
        tvLogs.text = LocalCallLogger.getLogs(this)
    }

    /**
     * פותח את כרטיס איש הקשר באפליקציית אנשי הקשר של המכשיר
     */
    private fun openContactInDeviceApp(record: CallRecord) {
        val number = record.normalizedNumber.ifBlank { record.rawNumber }
        if (number.isBlank()) {
            Toast.makeText(this, "אין מספר טלפון זמין", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            var contactLookupUri: Uri? = null
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            val projection = arrayOf(ContactsContract.PhoneLookup._ID, ContactsContract.PhoneLookup.LOOKUP_KEY)

            contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup._ID))
                    val key = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup.LOOKUP_KEY))
                    contactLookupUri = ContactsContract.Contacts.getLookupUri(id, key)
                }
            }

            if (contactLookupUri != null) {
                val intent = Intent(Intent.ACTION_VIEW, contactLookupUri).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(intent)
            } else {
                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}")).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(dialIntent)
            }
        } catch (_: Exception) {
            try {
                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}")).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(dialIntent)
            } catch (_: Exception) {
                Toast.makeText(this, "לא ניתן לפתוח איש קשר", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * פותח את איש הקשר מתוך רשימת אנשי הקשר / חיפוש
     */
    private fun openDeviceContact(contact: ContactItem) {
        try {
            if (contact.id > 0 && !contact.lookupKey.isNullOrBlank()) {
                val uri = ContactsContract.Contacts.getLookupUri(contact.id, contact.lookupKey)
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(intent)
                return
            } else if (contact.id > 0) {
                val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contact.id)
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(intent)
                return
            }
        } catch (_: Exception) {}

        try {
            val number = contact.normalizedNumber.ifBlank { contact.rawNumber }
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            val projection = arrayOf(ContactsContract.PhoneLookup._ID, ContactsContract.PhoneLookup.LOOKUP_KEY)
            var contactLookupUri: Uri? = null

            contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val cid = cursor.getLong(cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup._ID))
                    val ckey = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup.LOOKUP_KEY))
                    contactLookupUri = ContactsContract.Contacts.getLookupUri(cid, ckey)
                }
            }

            if (contactLookupUri != null) {
                val intent = Intent(Intent.ACTION_VIEW, contactLookupUri).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(intent)
            } else {
                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}")).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(dialIntent)
            }
        } catch (_: Exception) {
            Toast.makeText(this, "לא ניתן לפתוח איש קשר", Toast.LENGTH_SHORT).show()
        }
    }
}
