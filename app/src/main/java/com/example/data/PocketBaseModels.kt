package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

val categories = linkedMapOf(
    "food" to "Food", "transport" to "Transport", "shopping" to "Shopping",
    "extra" to "Other", "income" to "Income"
)
val paymentMethods = linkedMapOf("Cash" to "Cash", "Bkash" to "bKash", "3rd party" to "Third party")

private fun dhakaFormat(pattern: String) = SimpleDateFormat(pattern, Locale.US).apply {
    timeZone = TimeZone.getTimeZone("Asia/Dhaka")
}
fun today(): String = dhakaFormat("yyyy-MM-dd").format(Date())

fun serverTimestamp(value: String): Date =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.parse(value.replace('T', ' '))!!

fun money(cents: Long): String = (if (cents < 0) "−" else "") + "BDT " +
    java.text.NumberFormat.getNumberInstance(Locale.forLanguageTag("en-US")).apply {
        maximumFractionDigits = 2
    }.format(kotlin.math.abs(cents) / 100.0)

fun Double.cents(): Long = (this * 100).roundToLong()

internal fun parseAmount(text: String, allowZero: Boolean = false): Double? {
    val raw = text.trim().map { it.digitToIntOrNull()?.digitToChar() ?: it }.joinToString("")
    if (!Regex("""(?:[0-9]{1,12}(?:[.][0-9]{0,2})?|[.][0-9]{1,2})""").matches(raw)) return null
    return raw.toDoubleOrNull()?.takeIf { it > 0.0 || allowZero }
}

data class Person(val id: String, val name: String, val opening: Double, val balance: Long, val photoUrl: String? = null)
data class Entry(
    val id: String, val amount: Double, val category: String, val note: String,
    val created: Date?, val personId: String = "", val method: String = ""
) {
    val day = created?.let { dhakaFormat("yyyy-MM-dd").format(it) }.orEmpty()
    val timeLabel = created?.let { dhakaFormat("MMM d, yyyy · h:mm a").format(it) }.orEmpty()
    val debt get() = personId.isNotEmpty()
    val addsCash get() = category == "income" || category == "Received"
}
data class Ledger(
    val startingCash: Double, val people: List<Person>, val entries: List<Entry>
) {
    val cash = startingCash.cents() + entries.sumOf { if (it.addsCash) it.amount.cents() else -it.amount.cents() }
    val receivable = -people.filter { it.balance < 0 }.sumOf { it.balance }
    val payable = people.filter { it.balance > 0 }.sumOf { it.balance }
    val contactsById = people.associateBy(Person::id)
    fun spending(period: String) = entries.asSequence().filter { !it.debt && !it.addsCash && it.day.startsWith(period) }.sumOf { it.amount.cents() }
}
