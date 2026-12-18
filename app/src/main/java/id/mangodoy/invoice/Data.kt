package id.mangodoy.invoice

import android.app.Application
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.room.*
import androidx.sqlite.db.SupportSQLiteDatabase
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.KeyStore
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

fun rupiah(value: Long): String =
    "Rp" + NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID")).format(value)

data class BusinessProfile(
    val name: String = "",
    val address: String = "",
    val phone: String = "",
    val email: String = "",
    val payment: String = "",
    val logoPath: String = "",
)

fun getBusinessProfile(ctx: Context): BusinessProfile =
    ctx.getSharedPreferences("profile", Context.MODE_PRIVATE)
        .let {
            BusinessProfile(
                name = it.getString("business_name", "").orEmpty(),
                address = it.getString("business_address", "").orEmpty(),
                phone = it.getString("business_phone", "").orEmpty(),
                email = it.getString("business_email", "").orEmpty(),
                payment = it.getString("business_payment", "").orEmpty(),
                logoPath = it.getString("business_logo", "").orEmpty(),
            )
        }

fun saveBusinessProfile(ctx: Context, profile: BusinessProfile) {
    ctx.getSharedPreferences("profile", Context.MODE_PRIVATE)
        .edit()
        .putString("business_name", profile.name.trim())
        .putString("business_address", profile.address.trim())
        .putString("business_phone", profile.phone.trim())
        .putString("business_email", profile.email.trim())
        .putString("business_payment", profile.payment.trim())
        .putString("business_logo", profile.logoPath)
        .apply()
}

fun getBusinessName(ctx: Context): String = getBusinessProfile(ctx).name

fun saveBusinessName(ctx: Context, name: String) {
    saveBusinessProfile(ctx, getBusinessProfile(ctx).copy(name = name.trim()))
}

data class Item(val name: String, val qty: String, val unit: String, val price: Long) {
    fun amount(): Long {
        val count = BigDecimal(qty.replace(',', '.'))
        require(name.isNotBlank() && unit.isNotBlank() && count.signum() > 0 && price >= 0)
        return count
            .multiply(BigDecimal.valueOf(price))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }
}

data class Sign(
    val role: String,
    val name: String,
    val image: String,
    val time: Long,
    val hash: String,
)

data class Bill(
    val client: String,
    val order: String,
    val received: String,
    val items: List<Item>,
    val discount: Long = 0,
    val draft: Boolean = true,
    val sent: Boolean = false,
    val signs: List<Sign> = emptyList(),
    val reminder: Long = 0,
    val kind: String = "Cetak dan kirim",
    val history: List<Pair<Long, String>> = emptyList(),
) {
    fun total(): Long {
        val sum = items.fold(0L) { a, i -> Math.addExact(a, i.amount()) }
        require(discount in 0..sum)
        return sum - discount
    }

    fun validate() {
        require(client.isNotBlank() && items.isNotEmpty())
        val date = LocalDate.parse(order)
        require(received.isBlank() || !LocalDate.parse(received).isBefore(date))
        total()
    }

    val status
        get() =
            when {
                sent && received.isNotBlank() && signs.any { it.role == "Penerima" } -> "Selesai"
                sent -> "Terkirim"
                received.isNotBlank() -> "Diterima"
                signs.isNotEmpty() -> "Ditandatangani"
                draft -> "Draf"
                else -> "Belum dikirim"
            }

    fun json() =
        JSONObject().apply {
            put("client", client)
            put("order", order)
            put("received", received)
            put("discount", discount)
            put("draft", draft)
            put("sent", sent)
            put("reminder", reminder)
            put("kind", kind)
            put(
                "items",
                JSONArray().apply {
                    items.forEach { put(JSONArray(listOf(it.name, it.qty, it.unit, it.price))) }
                },
            )
            put(
                "history",
                JSONArray().apply {
                    history.forEach { put(JSONArray(listOf(it.first, it.second))) }
                },
            )
            put(
                "signs",
                JSONArray().apply {
                    signs.forEach {
                        put(JSONArray(listOf(it.role, it.name, it.image, it.time, it.hash)))
                    }
                },
            )
        }

    companion object {
        fun read(j: JSONObject): Bill {
            val items = j.getJSONArray("items")
            val signs = j.getJSONArray("signs")
            return Bill(
                j.getString("client"),
                j.getString("order"),
                j.getString("received"),
                List(items.length()) {
                    items.getJSONArray(it).run {
                        Item(getString(0), getString(1), getString(2), getLong(3))
                    }
                },
                j.getLong("discount"),
                j.getBoolean("draft"),
                j.getBoolean("sent"),
                List(signs.length()) {
                    signs.getJSONArray(it).run {
                        Sign(getString(0), getString(1), getString(2), getLong(3), getString(4))
                    }
                },
                j.getLong("reminder"),
                j.getString("kind"),
                j.optJSONArray("history")
                    ?.let { a ->
                        List(a.length()) { a.getJSONArray(it).run { getLong(0) to getString(1) } }
                    }
                    .orEmpty(),
            )
        }
    }
}

object Vault {
    private val key: SecretKey by lazy {
        val alias = "invoice-records-v1"
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        store.getKey(alias, null) as? SecretKey
            ?: KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
                init(
                    KeyGenParameterSpec.Builder(
                            alias,
                            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                        )
                        .setBlockModes("GCM")
                        .setEncryptionPaddings("NoPadding")
                        .build()
                )
                generateKey()
            }
    }

    fun seal(b: Bill) = encrypt(b.json().toString().toByteArray())

    fun encrypt(data: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, key)
            iv + doFinal(data)
        }

    fun open(bytes: ByteArray) = Bill.read(JSONObject(String(decrypt(bytes), Charsets.UTF_8)))

    fun decrypt(bytes: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 0, 12))
            doFinal(bytes, 12, bytes.size - 12)
        }
}

@Entity data class Record(@PrimaryKey val number: String, val encrypted: ByteArray)

@Dao
abstract class Ledger {
    @Query("SELECT * FROM Product ORDER BY name COLLATE NOCASE")
    abstract fun products(): Flow<List<Product>>

    @Query("SELECT * FROM Product WHERE name=:name")
    abstract fun getProduct(name: String): Product?

    @Upsert abstract fun putProduct(p: Product)

    @Query("UPDATE Product SET isActive=0 WHERE name=:name")
    abstract fun removeProduct(name: String)

    @Transaction
    open fun saveProduct(previousName: String?, product: Product) {
        if (previousName != null && previousName != product.name) {
            require(getProduct(product.name)?.isActive != true) {
                "Nama barang sudah digunakan oleh barang lain."
            }
            val previous = getProduct(previousName)
            putProduct(
                previous?.copy(isActive = false)
                    ?: Product(previousName, product.unit, 0, hasPrice = false, isActive = false)
            )
        }
        putProduct(product.copy(isActive = true))
    }

    @Query("SELECT * FROM Record ORDER BY number DESC") abstract fun observe(): Flow<List<Record>>

    @Query("SELECT * FROM Record") abstract fun all(): List<Record>

    @Query("SELECT * FROM Record WHERE number=:id") abstract fun get(id: String): Record?

    @Query("SELECT number FROM Record WHERE number LIKE :prefix || '%' ORDER BY number DESC LIMIT 1")
    abstract fun lastNumber(prefix: String): String?

    @Insert abstract fun insert(row: Record)

    @Update abstract fun update(row: Record)

    @Query("DELETE FROM Record WHERE number=:id") abstract fun deleteRecord(id: String)

    @Query("DELETE FROM Record WHERE number IN (:ids)") abstract fun deleteRecords(ids: List<String>)

    @Transaction
    open fun create(b: Bill): String {
        b.validate()
        val prefix = "INV-" + LocalDate.now().toString().replace("-", "") + "-"
        val nextSeq = (lastNumber(prefix)?.substringAfterLast('-')?.toIntOrNull() ?: 0) + 1
        val id = prefix + nextSeq.toString().padStart(3, '0')
        insert(
            Record(
                id,
                Vault.seal(b.copy(history = listOf(System.currentTimeMillis() to "Invoice dibuat"))),
            )
        )
        return id
    }

    @Transaction
    open fun change(id: String, transform: (Bill) -> Bill): Bill {
        val current = Vault.open(requireNotNull(get(id)).encrypted)
        val next = transform(current)
        next.validate()
        if (current.signs.isNotEmpty())
            require(
                next.items == current.items &&
                    next.discount == current.discount &&
                    next.client == current.client &&
                    next.order == current.order
            )
        val event =
            when {
                current.received != next.received ->
                    "Tanggal terima diperbarui: " +
                        next.received.takeIf { it.isNotBlank() }?.let(::displayDate).orEmpty()
                            .ifBlank { "Belum diterima" }
                !current.sent && next.sent -> "Invoice ditandai terkirim"
                current.signs != next.signs -> "Ditandatangani " + next.signs.last().name
                current.status != next.status -> next.status
                else -> null
            }
        val result =
            if (event == null) next
            else next.copy(history = next.history + (System.currentTimeMillis() to event))
        update(Record(id, Vault.seal(result)))
        return result
    }
}

@Database(entities = [Record::class, Product::class], version = 3, exportSchema = false)
abstract class Store : RoomDatabase() {
    abstract fun ledger(): Ledger
}

class InvoiceApp : Application() {
    val ledger by lazy {
        Room.databaseBuilder(this, Store::class.java, "invoice.db")
            .addMigrations(
                object : androidx.room.migration.Migration(1, 2) {
                    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS Product (name TEXT NOT NULL PRIMARY KEY, unit TEXT NOT NULL, price INTEGER NOT NULL)"
                        )
                    }
                },
                object : androidx.room.migration.Migration(2, 3) {
                    override fun migrate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "ALTER TABLE Product ADD COLUMN hasPrice INTEGER NOT NULL DEFAULT 1"
                        )
                        db.execSQL(
                            "ALTER TABLE Product ADD COLUMN isActive INTEGER NOT NULL DEFAULT 1"
                        )
                    }
                },
            )
            .build()
            .ledger()
    }
}
