package uz.ios26.sms

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager

data class Conv(
    val threadId: Long,
    val address: String,
    val name: String,
    val snippet: String,
    val date: Long,
    val unread: Int
)

data class Msg(
    val id: Long,
    val body: String,
    val date: Long,
    val outgoing: Boolean,
    val failed: Boolean
)

data class Ct(val name: String, val number: String)

fun digitsOf(s: String): String = s.filter { it.isDigit() }

private val nameCache = HashMap<String, String?>()

fun lookupName(ctx: Context, number: String): String? {
    if (number.isBlank()) return null
    if (nameCache.containsKey(number)) return nameCache[number]
    var res: String? = null
    try {
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        ctx.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) res = it.getString(0)
        }
    } catch (_: Exception) { }
    nameCache[number] = res
    return res
}

fun clearNameCache() = nameCache.clear()

fun isDefaultSms(ctx: Context): Boolean =
    try { Telephony.Sms.getDefaultSmsPackage(ctx) == ctx.packageName } catch (_: Exception) { false }

fun loadConversations(ctx: Context): List<Conv> {
    val map = LinkedHashMap<Long, Conv>()
    val unread = HashMap<Long, Int>()
    try {
        ctx.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(
                Telephony.Sms._ID, Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE, Telephony.Sms.READ
            ),
            null, null, "date DESC"
        )?.use { c ->
            while (c.moveToNext()) {
                val tid = c.getLong(1)
                if (c.getInt(6) == 0 && c.getInt(5) == Telephony.Sms.MESSAGE_TYPE_INBOX) {
                    unread[tid] = (unread[tid] ?: 0) + 1
                }
                if (!map.containsKey(tid)) {
                    val addr = c.getString(2) ?: ""
                    map[tid] = Conv(tid, addr, lookupName(ctx, addr) ?: addr, c.getString(3) ?: "", c.getLong(4), 0)
                }
            }
        }
    } catch (_: Exception) { }
    return map.values.map { it.copy(unread = unread[it.threadId] ?: 0) }
}

fun loadThread(ctx: Context, threadId: Long): List<Msg> {
    if (threadId <= 0) return emptyList()
    val out = ArrayList<Msg>()
    try {
        ctx.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(Telephony.Sms._ID, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE),
            "thread_id=?", arrayOf(threadId.toString()), "date ASC"
        )?.use { c ->
            while (c.moveToNext()) {
                val type = c.getInt(3)
                out.add(
                    Msg(
                        c.getLong(0), c.getString(1) ?: "", c.getLong(2),
                        type != Telephony.Sms.MESSAGE_TYPE_INBOX,
                        type == Telephony.Sms.MESSAGE_TYPE_FAILED
                    )
                )
            }
        }
    } catch (_: Exception) { }
    return out
}

fun threadIdFor(ctx: Context, address: String): Long {
    try {
        val id = Telephony.Threads.getOrCreateThreadId(ctx, address)
        if (id > 0) return id
    } catch (_: Exception) { }
    try {
        ctx.contentResolver.query(
            Telephony.Sms.CONTENT_URI, arrayOf(Telephony.Sms.THREAD_ID),
            "address=?", arrayOf(address), "date DESC LIMIT 1"
        )?.use { if (it.moveToFirst()) return it.getLong(0) }
    } catch (_: Exception) { }
    return -1L
}

fun loadContacts(ctx: Context): List<Ct> {
    val out = LinkedHashMap<String, Ct>()
    try {
        ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE LOCALIZED ASC"
        )?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(0) ?: continue
                val num = c.getString(1) ?: continue
                val key = digitsOf(num).takeLast(9)
                if (key.isNotEmpty() && !out.containsKey(key)) out[key] = Ct(name, num)
            }
        }
    } catch (_: Exception) { }
    return out.values.toList()
}

fun sendSms(ctx: Context, address: String, body: String, threadId: Long): Boolean {
    return try {
        val sm: SmsManager = if (Build.VERSION.SDK_INT >= 31) {
            ctx.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION") SmsManager.getDefault()
        }
        val parts = sm.divideMessage(body)
        if (parts.size > 1) sm.sendMultipartTextMessage(address, null, parts, null, null)
        else sm.sendTextMessage(address, null, body, null, null)
        if (isDefaultSms(ctx)) {
            val v = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, System.currentTimeMillis())
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.SEEN, 1)
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                if (threadId > 0) put(Telephony.Sms.THREAD_ID, threadId)
            }
            ctx.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, v)
        }
        true
    } catch (e: Exception) {
        false
    }
}

fun markThreadRead(ctx: Context, threadId: Long) {
    if (threadId <= 0 || !isDefaultSms(ctx)) return
    try {
        val v = ContentValues().apply { put(Telephony.Sms.READ, 1); put(Telephony.Sms.SEEN, 1) }
        ctx.contentResolver.update(Telephony.Sms.CONTENT_URI, v, "thread_id=? AND read=0", arrayOf(threadId.toString()))
    } catch (_: Exception) { }
}

fun deleteThread(ctx: Context, threadId: Long): Boolean {
    if (threadId <= 0 || !isDefaultSms(ctx)) return false
    return try {
        ctx.contentResolver.delete(Telephony.Sms.CONTENT_URI, "thread_id=?", arrayOf(threadId.toString()))
        true
    } catch (_: Exception) { false }
}
