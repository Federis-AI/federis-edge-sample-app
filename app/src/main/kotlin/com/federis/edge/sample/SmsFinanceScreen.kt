package com.federis.edge.sample

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.provider.Telephony
import android.text.Editable
import android.text.TextWatcher
import android.widget.*
import com.federis.edge.Completion
import kotlinx.coroutines.*
import java.time.*
import java.time.format.DateTimeFormatter

/** Explicit foreground reads only. No SMS body persistence, telemetry or model input. */
class SmsFinanceScreen(private val activity: Activity, private val changed: () -> Unit,
    private val run: (suspend () -> Unit) -> Unit, private val modelReady: () -> Boolean,
    private val interpret: suspend (String) -> Completion) {
    companion object { const val PERMISSION_REQUEST = 301; const val MAX_SMS = 2000 }
    private var rows = emptyList<SmsTransaction>()
    private var review = emptyList<SmsEnvelope>()
    private var question = "How much did I spend on credit card 1234 this month?"
    private var message = "No SMS read. Enable access or try synthetic demo messages."
    private var consent = false
    private var demo = false
    private var manual = false
    private var pastedText = ""
    private var pastedDate = LocalDate.now().toString()
    private var pastedSender = "MANUAL"
    private var coverageStart: Instant? = null
    private var coverageEnd: Instant? = null
    private var truncated = false
    private var answer: TransactionAnswer? = null
    private var pendingPlan: TransactionQuery? = null
    private var shown = 30
    @Volatile private var epoch = 0L
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private fun granted() = activity.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
    fun permissionResult() { if (!granted()) clear(); message = if (granted()) "Permission granted. Tap Scan recent SMS to read messages." else "SMS access not granted. Demo mode still works; installer or OEM restrictions may also block SMS permission."; changed() }
    fun clear() { epoch++; rows = emptyList(); review = emptyList(); answer = null; pendingPlan = null; consent = false; demo = false; manual = false; pastedText = ""; pastedSender = "MANUAL"; pastedDate = LocalDate.now(zone).toString(); coverageStart = null; coverageEnd = null; truncated = false; question = ""; shown = 30; message = "Transaction session cleared. The original SMS inbox is unchanged." }
    fun onResume() { if (consent && !granted()) { clear(); message = "SMS permission revoked; the transaction session was cleared." } }
    fun render(parent: LinearLayout, busy: Boolean) {
        onResume()
        fun text(value: String, bold: Boolean = false) = parent.addView(TextView(activity).apply {
            text = value; textSize = if (bold) 19f else 14f; setPadding(16, 12, 16, 12)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        fun button(title: String, enabled: Boolean = !busy, action: () -> Unit) = parent.addView(Button(activity).apply {
            text = title; isAllCaps = false; isEnabled = enabled; setOnClickListener { action() }
        })
        text("SMS transaction inbox", true)
        text("Analyse financial SMS on this device. Paste messages manually or try synthetic demo data. No background monitoring, SMS sending, cloud processing or raw-message AI calls. Data is cleared on Clear or app recreation; financial messages and user-entered dates are not bank-verified.")
        text(if (BuildConfig.SMS_INBOX_ENABLED) "SMS TEST BUILD · this separate app requests restricted inbox permission. Read up to 2,000 messages from the last 90 days only after consent and permission. This is not a general-distribution APK." else "Standard build · no SMS inbox permission. Copy selected messages from your SMS app and paste below; automatic inbox scanning is unavailable in this build.")
        fun field(label: String, value: String, limit: Int, multiline: Boolean = false, update: (String) -> Unit) {
            text(label)
            parent.addView(EditText(activity).apply {
                setText(value); isEnabled = !busy; isSaveEnabled = false
                minLines = if (multiline) 3 else 1; maxLines = if (multiline) 6 else 1
                inputType = android.text.InputType.TYPE_CLASS_TEXT or if (multiline) android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0
                filters = arrayOf(android.text.InputFilter.LengthFilter(limit))
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { update(s.toString()) }
                    override fun afterTextChanged(s: Editable?) = Unit
                })
            })
        }
        text("Manual import · one SMS per line, up to 100 messages. The received date below applies to this batch. Import other dates as separate batches. Source/date assertions are unverified; don't paste OTPs.")
        field("Received date · YYYY-MM-DD", pastedDate, 10) { pastedDate = it }
        field("Sender code · optional bank sender, no spaces", pastedSender, 30) { pastedSender = it }
        field("Paste selected financial SMS", pastedText, 20_000, true) { pastedText = it }
        button("Import pasted messages") {
            try {
                val imported = ManualSmsImport.messages(pastedText, pastedDate.trim(), pastedSender.trim().ifEmpty { "MANUAL" }, zone, java.util.UUID.randomUUID().toString())
                val previous = if (manual) rows.map { SmsEnvelope(it.sourceId, it.sender, it.source, it.receivedMillis) } + review else emptyList()
                require(previous.size + imported.size <= MAX_SMS)
                val result = SmsTransactionParser.scan(previous + imported)
                epoch++; rows = result.transactions; review = result.review; manual = true; demo = false; consent = false
                answer = null; pendingPlan = null; pastedText = ""; shown = 30; truncated = false
                val all = previous + imported
                coverageStart = all.minOf { Instant.ofEpochMilli(it.receivedMillis) }; coverageEnd = all.maxOf { Instant.ofEpochMilli(it.receivedMillis) }
                message = "MANUAL IMPORT · ${rows.size} transactions, ${review.size} need review. Only pasted messages count; coverage is incomplete and dates are user-assigned. Repeated pastes without transaction references may duplicate alerts."
                changed()
            } catch (_: Exception) { message = "Import rejected. Use a valid non-future date, sender code, and 1–100 one-line messages within 40,000 UTF-8 bytes. Session limit is 2,000 messages. Previous records retained."; changed() }
        }
        if (BuildConfig.SMS_INBOX_ENABLED) button("Enable SMS access") {
            AlertDialog.Builder(activity).setTitle("Read financial transaction SMS?")
                .setMessage("The app will scan received messages on this device to identify debit/credit alerts. Other messages are skipped; OTPs are excluded. Financial records and review messages remain only in memory. Nothing is uploaded or added to model prompts or audit content. You can revoke access in Android settings and clear this session here.")
                .setNegativeButton(android.R.string.cancel, null).setPositiveButton("Allow local scan") { _, _ ->
                    clear(); consent = true
                    if (!granted()) activity.requestPermissions(arrayOf(Manifest.permission.READ_SMS), PERMISSION_REQUEST)
                    else { message = "Access enabled. Tap Scan recent SMS."; changed() }
                }.show()
        }
        if (BuildConfig.SMS_INBOX_ENABLED) button("Scan recent SMS", !busy && consent && granted()) { scan() }
        button("Try demo transactions · no SMS access needed") {
            epoch++; val today = LocalDate.now(zone); val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
            val sample = listOf(
                SmsEnvelope("demo1", "DEMO-HDFC", "INR 1250.50 spent on HDFC credit card xx1234 at CAFE on today. Ref DEMO001", now),
                SmsEnvelope("demo2", "DEMO-HDFC", "INR 249.50 spent on HDFC credit card xx1234 at SHOP on today. Ref DEMO002", now),
                SmsEnvelope("demo3", "DEMO-ICICI", "ICICI A/c xx5678 credited INR 25000.00 from SALARY. Ref DEMO003", now),
                SmsEnvelope("demo4", "DEMO-ICICI", "ICICI A/c xx5678 debited INR 400.00 to GROCERY. Ref DEMO004", now))
            val result = SmsTransactionParser.scan(sample); rows = result.transactions; review = result.review
            demo = true; manual = false; pastedText = ""; consent = false; coverageStart = today.withDayOfMonth(1).atStartOfDay(zone).toInstant(); coverageEnd = Instant.now()
            truncated = false; question = "How much did I spend on credit card 1234 this month?"; answer = null; pendingPlan = null
            message = "DEMO ONLY · 4 synthetic transactions. Card 1234 spending = INR 1,500.00; account 5678 incoming credits = INR 25,000.00."; changed()
        }
        button("Clear transaction session") { clear(); changed() }
        text(message)
        coverageStart?.let { start -> text("${if (demo) "Synthetic demo" else if (manual) "User-provided batches (not a complete inbox scan)" else "Scanned inbox"} coverage: ${start.atZone(zone).toLocalDate()} to ${coverageEnd?.atZone(zone)?.toLocalDate()}${if (truncated) " · LIMIT REACHED: older messages in this range were not scanned" else ""}. Totals use SMS received dates, not posting dates. Missing, delayed or unrecognised messages can make totals incomplete.") }
        if (rows.isEmpty()) return
        text("Ask about these transactions", true)
        parent.addView(EditText(activity).apply {
            setText(question); hint = "Spending on card 1234 this month, or credits to account 5678 last month"; minLines = 2; maxLines = 4
            isEnabled = !busy; isSaveEnabled = false; filters = arrayOf(android.text.InputFilter.LengthFilter(600))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { question = s.toString(); pendingPlan = null; answer = null; parent.findViewWithTag<android.view.View>("finance-answer")?.visibility = android.view.View.GONE }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        })
        val exampleAccount = rows.firstOrNull { it.kind == MoneyInstrument.ACCOUNT && it.direction == MoneyDirection.CREDIT } ?: rows.firstOrNull { it.kind == MoneyInstrument.ACCOUNT }
        if (exampleAccount != null) button("Example: credits to account ${exampleAccount.lastFour} this month") { question = "How much credit did I receive in ${exampleAccount.bank.orEmpty()} bank account ${exampleAccount.lastFour} this month?"; answer = null; pendingPlan = null; changed() }
        button("Calculate from scanned records") {
            pendingPlan = null
            val parsed = TransactionQuestions.parse(question, LocalDate.now(zone))
            if (parsed == null) { answer = null; message = "Specify spending or incoming credits, this month / last month / YYYY-MM, and optionally a bank and card/account last four digits. Balances and advice are not inferred from SMS. You may try local AI interpretation." }
            else calculate(parsed)
            changed()
        }
        button("Interpret question with local AI", !busy && modelReady()) {
            val input = question; val snapshot = epoch
            if (input.isBlank() || input.toByteArray().size > 600) { message = "Use a question within 600 UTF-8 bytes."; changed() }
            else run {
                val result = interpret(input)
                withContext(Dispatchers.Main.immediate) {
                if (snapshot == epoch && (demo || manual || (consent && granted()))) {
                    when (result) {
                        is Completion.Denied -> { pendingPlan = null; answer = null; message = "Question interpretation denied: ${result.reason.name}. No SMS records were sent to the model." }
                        is Completion.Approved -> {
                            pendingPlan = TransactionQuestions.parsePlan(result.text, input, LocalDate.now(zone))
                            answer = null
                            message = if (pendingPlan == null) "The model did not return a supported filter. Use a monthly spending/credits question or the examples." else "Review the interpretation below, then calculate. No records were sent to AI."
                        }
                    }; changed()
                }
                }
            }
        }
        pendingPlan?.let { plan ->
            text("AI interpretation: ${plan.direction} · ${plan.kind ?: "all instruments"} · ${plan.suffix ?: "all last-four IDs"} · ${plan.bank ?: "all banks"} · ${plan.month}")
            button("Use this interpretation and calculate") { calculate(plan); pendingPlan = null; changed() }
        }
        answer?.let { result ->
            val block = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; tag = "finance-answer" }; parent.addView(block)
            block.addView(TextView(activity).apply { text = "${if (demo) "DEMO · " else if (manual) "MANUAL · " else ""}INR ${result.total.toPlainString()} · ${result.matches.size} matched alerts\n${result.query.direction} · ${result.query.month}\n${result.matches.map { it.instrument }.distinct().joinToString("\n")}\nGross alerts, not net spending, bank balance, or a reconciled statement. Credits include refunds/reversals when recognised."; textSize = 18f; setPadding(16, 16, 16, 16) })
            result.matches.take(30).forEach { row -> block.addView(TextView(activity).apply { text = "${date(row)} · ${row.amount} · ${row.instrument} · ${row.merchant ?: "Merchant unknown"}"; setPadding(16, 6, 16, 6) }) }
            if (result.matches.size > 30) block.addView(TextView(activity).apply { text = "Showing first 30 matched alerts; total includes all ${result.matches.size}." })
        }
        text("Transactions · ${rows.size}", true)
        rows.take(shown).forEach { row ->
            text("${date(row)} · INR ${row.amount} · ${row.direction}\n${row.instrument}\n${row.merchant ?: "Merchant unknown"}")
            button("View source · ${date(row)} · ${row.amount}") { showSource("Unverified source SMS", "Sender: ${row.sender}\n${row.source}") }
        }
        if (rows.size > shown) button("Show 30 more transactions") { shown += 30; changed() }
        if (review.isNotEmpty()) {
            text("Needs review · ${review.size} (excluded from totals)", true)
            review.take(20).forEach { sms -> button("Review unparsed financial SMS · ${Instant.ofEpochMilli(sms.receivedMillis).atZone(zone).toLocalDate()}") { showSource("Not included in totals", "Sender: ${sms.sender}\n${sms.body}") } }
        }
    }
    private fun showSource(title: String, message: String) {
        val dialog = AlertDialog.Builder(activity).setTitle(title).setMessage(message).setPositiveButton(android.R.string.ok, null).create()
        dialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        dialog.show()
    }
    private fun date(row: SmsTransaction) = Instant.ofEpochMilli(row.receivedMillis).atZone(zone).format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm"))
    private fun calculate(query: TransactionQuery) { answer = TransactionQuestions.answer(query, rows, zone); message = "Calculated locally with exact decimal arithmetic. Review matching SMS below; no LLM arithmetic used." }
    private fun scan() {
        val snapshot = epoch
        run {
            try {
                val end = Instant.now(); val start = end.minusSeconds(90L * 86400)
                val messages = withContext(Dispatchers.IO) {
                    if (!BuildConfig.SMS_INBOX_ENABLED || !consent || !granted()) throw SecurityException()
                    val found = mutableListOf<SmsEnvelope>()
                    activity.contentResolver.query(Telephony.Sms.Inbox.CONTENT_URI,
                        arrayOf(Telephony.Sms._ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
                        "${Telephony.Sms.DATE} >= ? AND ${Telephony.Sms.DATE} <= ?", arrayOf(start.toEpochMilli().toString(), end.toEpochMilli().toString()), "${Telephony.Sms.DATE} DESC")?.use { cursor ->
                        while (found.size <= MAX_SMS && cursor.moveToNext()) {
                            currentCoroutineContext().ensureActive()
                            found.add(SmsEnvelope(cursor.getString(0), cursor.getString(1).orEmpty(), cursor.getString(2).orEmpty(), cursor.getLong(3)))
                        }
                    } ?: error("SMS provider unavailable")
                    found
                }
                val result = withContext(Dispatchers.Default) { SmsTransactionParser.scan(messages.take(MAX_SMS)) }
                withContext(Dispatchers.Main.immediate) {
                if (snapshot == epoch && consent && granted()) {
                    rows = result.transactions; review = result.review; answer = null; pendingPlan = null; demo = false; manual = false; shown = 30
                    if (question.isBlank()) rows.firstOrNull { it.kind == MoneyInstrument.CREDIT_CARD }?.let { question = "How much did I spend on ${it.bank.orEmpty()} credit card ${it.lastFour} this month?" }
                    coverageStart = start; coverageEnd = end; truncated = messages.size > MAX_SMS
                    message = "Scanned ${minOf(messages.size, MAX_SMS)} SMS: ${rows.size} transactions, ${review.size} need review, ${result.ignored} skipped. Only parsed rows count toward totals."
                    changed()
                }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { withContext(Dispatchers.Main.immediate) { if (snapshot == epoch) { clear(); message = "SMS scan unavailable or permission revoked. No previous totals retained. Try the demo or check Android permissions."; changed() } } }
        }
    }
}
