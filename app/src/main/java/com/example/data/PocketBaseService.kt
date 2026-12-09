package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.widget.LendenWidget
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

internal class LedgerApiError(val status: Int) : Exception("Ledger request failed ($status)")
class LedgerRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("lenden_owner", Context.MODE_PRIVATE)
    private val endpoint = "https://efljudb.duckdns.org"
    private val client = OkHttpClient.Builder().callTimeout(9, TimeUnit.SECONDS).build()
    private val json = "application/json".toMediaType()
    private val alias = "lenden_owner_session"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return (store.getKey(alias, null) as? SecretKey) ?: KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore"
        ).apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun saveToken(token: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val sealed = cipher.iv + cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        prefs.edit().putString("session", Base64.encodeToString(sealed, Base64.NO_WRAP)).apply()
    }
    private fun token(): String? = runCatching {
        val saved = prefs.getString("session", null) ?: return null
        val sealed = Base64.decode(saved, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, sealed.copyOfRange(0, 12)))
        }
        val token = String(cipher.doFinal(sealed.copyOfRange(12, sealed.size)), Charsets.UTF_8)
        token.takeIf { expiration(it) * 1000 > System.currentTimeMillis() }
    }.getOrNull()

    private fun expiration(token: String): Long = JSONObject(
        String(Base64.decode(token.split('.')[1], Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
    ).getLong("exp")

    fun hasSession() = token() != null
    fun signOut() {
        prefs.edit().remove("session").apply()
        LendenWidget.clear(context)
    }
    private fun records(collection: String, id: String = "") =
        "/api/collections/$collection/records" + if (id.isEmpty()) "" else "/$id"

    private suspend fun request(path: String, method: String = "GET", body: JSONObject? = null, guest: Boolean = false): JSONObject =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(endpoint + path)
            if (!guest) builder.header("Authorization", token() ?: throw LedgerApiError(401))
            builder.method(method, if (method == "GET" || method == "DELETE") null else (body ?: JSONObject()).toString().toRequestBody(json))
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) throw LedgerApiError(response.code)
                val text = response.body?.string().orEmpty()
                if (text.isEmpty()) JSONObject() else JSONObject(text)
            }
        }

    suspend fun requestCode(email: String): String = request(
        "/api/collections/lenden_owner/request-otp", "POST", JSONObject().put("email", email.trim()), guest = true
    ).getString("otpId")

    suspend fun confirmCode(otpId: String, code: String) {
        val res = request("/api/collections/lenden_owner/auth-with-otp", "POST",
            JSONObject().put("otpId", otpId).put("password", code), guest = true)
        saveToken(res.getString("token"))
    }
    suspend fun refreshToken() {
        val res = request("/api/collections/lenden_owner/auth-refresh", "POST")
        saveToken(res.getString("token"))
    }

    private suspend fun all(collection: String, sort: String = "id"): List<JSONObject> {
        val list = mutableListOf<JSONObject>()
        var page = 1
        do {
            val response = request(records(collection) + "?page=$page&perPage=150&sort=$sort")
            val rows = response.getJSONArray("items")
            for (index in 0 until rows.length()) list.add(rows.getJSONObject(index))
            page++
        } while (page <= response.getInt("totalPages"))
        return list
    }
    suspend fun load(): Ledger? = coroutineScope {
        val settings = try { request(records("lenden_settings", "currentbaseline")) }
        catch (error: LedgerApiError) { if (error.status == 404) return@coroutineScope null else throw error }
        val contacts = async { all("people", "name") }
        val balances = async { all("lenden_balances").associate { it.getString("id") to it.getDouble("balance").cents() } }
        val expenses = async { all("personal_expenses").map(::expense) }
        val debts = async { all("transactions").map(::transaction) }
        val values = balances.await()
        val contactRows = contacts.await()
        val fileToken = if (contactRows.any { it.optString("photo").isNotEmpty() }) {
            try { request("/api/files/token", "POST").getString("token") }
            catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                null
            }
        } else null
        val people = contactRows.map {
            val id = it.getString("id")
            val filename = it.optString("photo")
            val photo = if (fileToken != null && filename.isNotEmpty()) {
                endpoint.toHttpUrl().newBuilder()
                    .addPathSegments("api/files").addPathSegment(it.getString("collectionId"))
                    .addPathSegment(id).addPathSegment(filename)
                    .addQueryParameter("thumb", "80x80").addQueryParameter("token", fileToken).build().toString()
            } else null
            Person(id, it.getString("name"), it.optDouble("opening_balance", 0.0), values[id] ?: 0, photo)
        }
        val ledger = Ledger(
            settings.getDouble("opening_cash"), settings.getString("start_date").take(10),
            people, (expenses.await() + debts.await()).sortedWith(compareByDescending<Entry> { it.day }.thenByDescending { it.created })
        )
        val activeToken = token() ?: throw LedgerApiError(401)
        LendenWidget.publish(context, ledger, expiration(activeToken))
        ledger
    }

    private fun date(row: JSONObject) = row.optString("entry_date").ifEmpty { row.getString("created") }.take(10)
    private fun expense(row: JSONObject) = Entry(
        row.getString("id"), row.getDouble("amount"), row.getString("category").let { if (it == "shoping") "shopping" else it },
        row.optString("note"), date(row), row.getString("created")
    )
    private fun transaction(row: JSONObject) = Entry(
        row.getString("id"), row.getDouble("amount"), row.getString("trx_type"), row.optString("note"),
        date(row), row.getString("created"), row.getString("people_id"), row.optString("method")
    )

    private suspend fun save(collection: String, id: String, existing: Boolean, body: JSONObject) {
        if (existing) {
            request(records(collection, id), "PATCH", body)
        } else {
            try { request(records(collection), "POST", body.put("id", id)) }
            catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                try { request(records(collection, id)) }
                catch (lookup: Exception) {
                    if (lookup is kotlinx.coroutines.CancellationException) throw lookup
                    throw error
                }
            }
        }
    }
    suspend fun saveStart(cash: Double, date: String) {
        save("lenden_settings", "currentbaseline", false,
            JSONObject().put("opening_cash", cash).put("start_date", storedDate(date)))
    }
    suspend fun saveEntry(entry: Entry, existing: Boolean) {
        val body = JSONObject().put("amount", entry.amount).put("note", entry.note).put("entry_date", storedDate(entry.day))
        if (entry.debt) {
            body.put("people_id", entry.personId).put("trx_type", entry.category).put("method", entry.method)
            save("transactions", entry.id, existing, body)
        } else {
            body.put("category", entry.category)
            save("personal_expenses", entry.id, existing, body)
        }
    }
    suspend fun addPerson(name: String) = request(records("people"), "POST", JSONObject().put("name", name))
    suspend fun saveOpening(person: Person, balance: Double) =
        request(records("people", person.id), "PATCH", JSONObject().put("opening_balance", balance))
    private fun storedDate(date: String) = "$date 12:00:00.000Z"
}

fun entryId(): String = UUID.randomUUID().toString().replace("-", "").take(15)
