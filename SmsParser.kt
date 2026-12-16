package com.mangobd.smsreader

object SmsParser {
    data class Parsed(val trxId: String?, val amount: Double?, val method: String?, val number: String?)

    private val trxRe = Regex(
        "(?:Trx\\s?ID|Txn\\s?ID|Transaction\\s?ID)\\s*[:#]?\\s*([A-Za-z0-9]{6,20})",
        RegexOption.IGNORE_CASE
    )
    private val amtRe = Regex(
        "(?:Tk|BDT|\u09F3)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
        RegexOption.IGNORE_CASE
    )
    private val numRe = Regex("(01[3-9][0-9]{8})")

    fun parse(body: String, sender: String): Parsed {
        val trx = trxRe.find(body)?.groupValues?.get(1)?.uppercase()
        val amount = amtRe.find(body)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
        val both = (body + " " + sender).lowercase()
        val method = when {
            both.contains("bkash") -> "bkash"
            both.contains("nagad") -> "nagad"
            both.contains("rocket") || both.contains("dbbl") || sender.contains("16216") -> "rocket"
            else -> null
        }
        val number = numRe.find(body)?.groupValues?.get(1)
        return Parsed(trx, amount, method, number)
    }

    fun senderAllowed(sender: String, allowed: String): Boolean {
        val s = sender.lowercase()
        val tokens = allowed.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        return tokens.any { s == it || s.contains(it) }
    }
}
