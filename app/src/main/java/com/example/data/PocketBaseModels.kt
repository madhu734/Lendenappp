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

fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("Asia/Dhaka")
}.format(Date())

fun money(cents: Long): String = (if (cents < 0) "−" else "") + "BDT " +
    java.text.NumberFormat.getNumberInstance(Locale.forLanguageTag("en-US")).apply {
        maximumFractionDigits = 2
    }.format(kotlin.math.abs(cents) / 100.0)

fun Double.cents(): Long = (this * 100).roundToLong()

data class Person(val id: String, val name: String, val opening: Double, val balance: Long, val photoUrl: String? = null)
data class Entry(
    val id: String, val amount: Double, val category: String, val note: String,
    val day: String, val created: String, val personId: String = "", val method: String = ""
) {
    val debt get() = personId.isNotEmpty()
    val addsCash get() = category == "income" || category == "Received"
}
data class Ledger(
    val startingCash: Double, val startDate: String, val people: List<Person>, val entries: List<Entry>
) {
    val cash get() = startingCash.cents() + entries.sumOf { if (it.addsCash) it.amount.cents() else -it.amount.cents() }
    val receivable get() = -people.filter { it.balance < 0 }.sumOf { it.balance }
    val payable get() = people.filter { it.balance > 0 }.sumOf { it.balance }
    fun spending(period: String) = entries.filter { !it.debt && !it.addsCash && it.day.startsWith(period) }.sumOf { it.amount.cents() }
}
