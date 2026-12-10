package com.federis.edge.sample

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class MoneyDirection { DEBIT, CREDIT }
enum class MoneyInstrument { CARD, CREDIT_CARD, DEBIT_CARD, ACCOUNT }
data class SmsEnvelope(val id: String, val sender: String, val body: String, val receivedMillis: Long)
data class SmsTransaction(val sourceId: String, val receivedMillis: Long, val amount: BigDecimal,
    val direction: MoneyDirection, val kind: MoneyInstrument, val lastFour: String, val bank: String?,
    val merchant: String?, val reference: String?, val sender: String, val source: String) {
    val instrument: String get() = "${bank ?: "Unknown bank"} ${kind.name.lowercase().replace('_', ' ')} ••$lastFour"
}
data class SmsScan(val transactions: List<SmsTransaction>, val review: List<SmsEnvelope>, val ignored: Int)

/** Conservative INR patterns. Sender text is an unverified assertion, not bank authentication. */
object SmsTransactionParser {
    private val amount = Regex("(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)(?![0-9.])", RegexOption.IGNORE_CASE)
    private val instrument = Regex("\\b(credit\\s+card|debit\\s+card|card|a/c|acct|account)\\s*(?:(?:ending(?:\\s+(?:in|with))?|no\\.?|number|xx+|x+|[*]+|[-:#])\\s*)*([0-9]{4,18})\\b", RegexOption.IGNORE_CASE)
    private val verb = Regex("\\b(debited|credited|spent|paid|withdrawn|received|refunded|reversed|used)\\b", RegexOption.IGNORE_CASE)
    private val excluded = Regex("\\b(otp|one.time.password|verification.code|declined|failed|unsuccessful|due|outstanding|offer|cashback.offer|will.be|scheduled|autopay.reminder)\\b", RegexOption.IGNORE_CASE)
    private val banks = listOf("HDFC", "ICICI", "SBI", "AXIS", "KOTAK", "IDFC", "INDUSIND", "YES BANK", "PNB", "BOB", "CANARA", "UNION BANK", "FEDERAL")
    fun isFinancialCandidate(text: String): Boolean = text.length <= 4096 && !excluded.containsMatchIn(text) && amount.containsMatchIn(text) && verb.containsMatchIn(text)
    fun parse(sms: SmsEnvelope): SmsTransaction? {
        val text = sms.body
        if (!isFinancialCandidate(text)) return null
        val instruments = instrument.findAll(text).toList()
        if (instruments.size != 1) return null // Ambiguous account/card payment notices need review.
        val account = instruments.single()
        val kind = when (account.groupValues[1].lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")) {
            "credit card" -> MoneyInstrument.CREDIT_CARD
            "debit card" -> MoneyInstrument.DEBIT_CARD
            "card" -> MoneyInstrument.CARD
            else -> MoneyInstrument.ACCOUNT
        }
        val directions = mutableSetOf<MoneyDirection>()
        if (Regex("\\b(credited|received|refunded|reversed)\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)) directions.add(MoneyDirection.CREDIT)
        if (Regex("\\b(debited|spent|paid|withdrawn)\\b", RegexOption.IGNORE_CASE).containsMatchIn(text) || (kind != MoneyInstrument.ACCOUNT && text.contains("used", true))) directions.add(MoneyDirection.DEBIT)
        if (directions.size != 1) return null
        val verbs = verb.findAll(text).toList()
        val amounts = amount.findAll(text).filter { match ->
            val prefix = text.substring(maxOf(0, match.range.first - 35), match.range.first)
            !Regex("(?:balance|bal|limit|due|outstanding)\\s*[:=.-]?\\s*$", RegexOption.IGNORE_CASE).containsMatchIn(prefix)
        }.toList()
        if (amounts.size != 1) return null // Multiple transaction amounts cannot be safely reconciled here.
        val ranked = amounts.map { match -> match to verbs.minOf { minOf(kotlin.math.abs(match.range.first - it.range.last), kotlin.math.abs(it.range.first - match.range.last)) } }.sortedBy { it.second }
        if (ranked.isEmpty() || ranked.first().second > 90 || (ranked.size > 1 && ranked[0].second == ranked[1].second)) return null
        val rawAmount = ranked.first().first.groupValues[1]
        if (rawAmount.length > 22 || !rawAmount.substringBefore('.').matches(Regex("(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,2}(?:,[0-9]{2})*,[0-9]{3})"))) return null
        if (Regex("\\b(USD|EUR|GBP|AED)\\b|[$]", RegexOption.IGNORE_CASE).containsMatchIn(text)) return null
        val value = try { BigDecimal(rawAmount.replace(",", "")).setScale(2, RoundingMode.UNNECESSARY) } catch (_: Exception) { return null }
        if (value <= BigDecimal.ZERO || value > BigDecimal("1000000000000")) return null
        val senderAliases = mapOf("HDFCBK" to "HDFC", "ICICIB" to "ICICI", "SBIINB" to "SBI", "SBIPSG" to "SBI", "AXISBK" to "AXIS", "KOTAKB" to "KOTAK", "IDFCFB" to "IDFC")
        val bank = banks.firstOrNull { name -> Regex("\\b${Regex.escape(name)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(text + " " + sms.sender) } ?: sms.sender.uppercase(Locale.ROOT).split('-', '_').firstNotNullOfOrNull { senderAliases[it] }
        if (!ranked.first().first.value.startsWith("INR", true) && !ranked.first().first.value.startsWith("₹") && bank == null) return null
        val merchant = Regex("\\b(?:at|to)\\s+([A-Za-z][A-Za-z0-9 &._-]{1,45}?)(?=\\s+(?:on|using|via|ref|txn|avl|available)\\b|[.;]|$)", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.trim()
        val reference = Regex("\\b(?:UPI\\s*Ref|Ref(?:erence)?|UTR|Txn(?:\\s*ID)?)\\s*[:#.-]?\\s*([A-Za-z0-9]{6,30})\\b", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)
        return SmsTransaction(sms.id, sms.receivedMillis, value, directions.single(), kind, account.groupValues[2].takeLast(4), bank, merchant, reference, sms.sender, text)
    }
    fun scan(messages: List<SmsEnvelope>): SmsScan {
        val rows = mutableListOf<SmsTransaction>(); val review = mutableListOf<SmsEnvelope>(); var ignored = 0
        val seenIds = mutableSetOf<String>(); val references = mutableSetOf<String>()
        for (sms in messages) {
            if (!seenIds.add(sms.id)) continue
            val row = parse(sms)
            if (row == null) { if (isFinancialCandidate(sms.body)) review.add(sms) else ignored++; continue }
            val key = row.reference?.let { "${row.bank}|${row.kind}|${row.lastFour}|${row.direction}|${row.amount}|$it" }
            if (key != null && !references.add(key)) continue
            rows.add(row)
        }
        return SmsScan(rows.sortedByDescending { it.receivedMillis }, review, ignored)
    }
}

data class TransactionQuery(val direction: MoneyDirection, val month: YearMonth, val kind: MoneyInstrument?, val suffix: String?, val bank: String?)
data class TransactionAnswer(val query: TransactionQuery, val matches: List<SmsTransaction>) {
    val total: BigDecimal get() = matches.fold(BigDecimal.ZERO.setScale(2)) { sum, row -> sum + row.amount }
}
object TransactionQuestions {
    fun parse(text: String, today: LocalDate): TransactionQuery? {
        if (text.isBlank() || text.toByteArray().size > 600) return null
        val t = text.lowercase(Locale.ROOT)
        val debit = Regex("\\b(spend|spent|spending|debit|debited|paid|expense|expenses)\\b").containsMatchIn(t)
        val credit = Regex("\\b(credit|credited|credits|received|income)\\b").containsMatchIn(t.replace("credit card", "card"))
        if (debit == credit) return null
        if (Regex("\\b(balance|average|largest|minimum|maximum|forecast|why|excluding|except|between|since|before|after|not|weekly|daily)\\b").containsMatchIn(t)) return null
        val month = when {
            t.contains("last month") -> YearMonth.from(today).minusMonths(1)
            t.contains("this month") -> YearMonth.from(today)
            else -> {
                val date = Regex("\\b(20[0-9]{2})-(0[1-9]|1[0-2])\\b").find(t) ?: return null
                YearMonth.parse(date.value)
            }
        }
        val kind = when { t.contains("credit card") -> MoneyInstrument.CREDIT_CARD; t.contains("debit card") -> MoneyInstrument.DEBIT_CARD; t.contains("card") -> MoneyInstrument.CARD; t.contains("account") || t.contains("a/c") || t.contains("bank") -> MoneyInstrument.ACCOUNT; else -> null }
        val suffix = Regex("(?<![0-9-])([0-9]{4})(?![0-9-])").findAll(t.replace(Regex("20[0-9]{2}-(0[1-9]|1[0-2])"), "")).map { it.value }.toList()
        if (suffix.size > 1) return null
        val bank = Regex("\\b(hdfc|icici|sbi|axis|kotak|idfc|indusind|pnb|bob|canara|federal|yes bank|union bank)\\b").find(t)?.value?.uppercase(Locale.ROOT)
        return TransactionQuery(if (debit) MoneyDirection.DEBIT else MoneyDirection.CREDIT, month, kind, suffix.singleOrNull(), bank)
    }
    fun answer(query: TransactionQuery, rows: List<SmsTransaction>, zone: ZoneId): TransactionAnswer = TransactionAnswer(query, rows.filter { row ->
        row.direction == query.direction && YearMonth.from(Instant.ofEpochMilli(row.receivedMillis).atZone(zone)) == query.month &&
            (query.kind == null || row.kind == query.kind || (query.kind == MoneyInstrument.CARD && row.kind != MoneyInstrument.ACCOUNT)) && (query.suffix == null || row.lastFour == query.suffix) && (query.bank == null || row.bank == query.bank)
    })
    fun planRequest(question: String, today: LocalDate): com.federis.edge.Request {
        require(question.isNotBlank() && question.toByteArray().size <= 600)
        return com.federis.edge.Request("Convert a monthly transaction-total question into exactly one line, no explanation:\n" +
            "TOTAL|DEBIT or CREDIT|CREDIT_CARD or DEBIT_CARD or CARD or ACCOUNT or ALL|last four digits or ALL|YYYY-MM|bank name or ALL\n" +
            "Today is $today. Credit-card spending is DEBIT. Only total spending or incoming credits is supported. " +
            "Use UNSUPPORTED if no clear direction/month or a balance, comparison or advice is requested. Do not invent account identifiers.\nQuestion: $question", "assistant", "internal")
    }
    fun parsePlan(text: String, question: String, today: LocalDate): TransactionQuery? {
        val values = text.trim().split('|'); if (values.size != 6 || values[0] != "TOTAL") return null
        val direction = runCatching { MoneyDirection.valueOf(values[1]) }.getOrNull() ?: return null
        val kind = if (values[2] == "ALL") null else runCatching { MoneyInstrument.valueOf(values[2]) }.getOrNull() ?: return null
        val suffix = values[3].takeUnless { it == "ALL" }
        if (suffix != null && (!suffix.matches(Regex("[0-9]{4}")) || !question.contains(suffix))) return null
        val month = runCatching { YearMonth.parse(values[4], DateTimeFormatter.ofPattern("uuuu-MM")) }.getOrNull() ?: return null
        if (month.isAfter(YearMonth.from(today)) || month.isBefore(YearMonth.from(today).minusMonths(3))) return null
        val bank = values[5].takeUnless { it == "ALL" }?.uppercase(Locale.ROOT)
        if (bank != null && (!bank.matches(Regex("[A-Z ]{2,20}")) || !question.contains(bank, true))) return null
        return TransactionQuery(direction, month, kind, suffix, bank)
    }
}
