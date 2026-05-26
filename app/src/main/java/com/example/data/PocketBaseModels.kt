package com.example.data

import com.squareup.moshi.Json

data class Envelope<T>(
    @Json(name = "page") val page: Int,
    @Json(name = "perPage") val perPage: Int,
    @Json(name = "totalItems") val totalItems: Int,
    @Json(name = "totalPages") val totalPages: Int,
    @Json(name = "items") val items: List<T>
)

data class Person(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "net_balance") val net_balance: Any? = null,
    @Json(name = "photo") val photo: String? = null
) {
    val balance: Double
        get() {
            if (net_balance == null) return 0.0
            if (net_balance is Number) return net_balance.toDouble()
            if (net_balance is String) {
                return net_balance.toDoubleOrNull() ?: 0.0
            }
            return 0.0
        }
}

data class Transaction(
    @Json(name = "id") val id: String,
    @Json(name = "amount") val amount: Any? = null,
    @Json(name = "trx_type") val trx_type: String, // "Gave" or "Received"
    @Json(name = "method") val method: String, // "Cash", "Bkash", or "3rd party"
    @Json(name = "note") val note: String? = null,
    @Json(name = "people_id") val people_id: Any? = null,
    @Json(name = "person_id") val person_id: Any? = null,
    @Json(name = "person") val person: Any? = null,
    @Json(name = "created") val created: String? = null
) {
    val amountDouble: Double
        get() {
            if (amount == null) return 0.0
            if (amount is Number) return amount.toDouble()
            if (amount is String) {
                return amount.toDoubleOrNull() ?: 0.0
            }
            return 0.0
        }

    val resolvedPersonId: String
        get() = extractString(people_id) ?: extractString(person_id) ?: extractString(person) ?: ""

    private fun extractString(value: Any?): String? {
        if (value == null) return null
        if (value is List<*>) {
            val element = value.firstOrNull() ?: return null
            return if (element is Map<*, *>) {
                element["id"]?.toString()
            } else {
                element.toString()
            }
        }
        val strValue = if (value is String) value else if (value is Map<*, *>) {
            value["id"]?.toString()
        } else {
            value.toString()
        }
        return if (strValue.isNullOrBlank()) null else strValue
    }
}

data class PersonalExpense(
    @Json(name = "id") val id: String,
    @Json(name = "amount") val amount: Any? = null,
    @Json(name = "category") val category: String, // "income", "food", "transport", "shopping", "extra"
    @Json(name = "note") val note: String? = null,
    @Json(name = "created") val created: String? = null
) {
    val amountDouble: Double
        get() {
            if (amount == null) return 0.0
            if (amount is Number) return amount.toDouble()
            if (amount is String) {
                return amount.toDoubleOrNull() ?: 0.0
            }
            return 0.0
        }
}
