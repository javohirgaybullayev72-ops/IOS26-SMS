package uz.ios26.sms

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val byAddr = LinkedHashMap<String, StringBuilder>()
        for (m in msgs) {
            byAddr.getOrPut(m.originatingAddress ?: "") { StringBuilder() }.append(m.messageBody ?: "")
        }
        val now = System.currentTimeMillis()
        for ((addr, sb) in byAddr) {
            try {
                val v = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, addr)
                    put(Telephony.Sms.BODY, sb.toString())
                    put(Telephony.Sms.DATE, now)
                    put(Telephony.Sms.READ, 0)
                    put(Telephony.Sms.SEEN, 0)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
                }
                ctx.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, v)
            } catch (_: Exception) { }
            notifyIncoming(ctx, addr, sb.toString())
        }
    }

    private fun notifyIncoming(ctx: Context, addr: String, body: String) {
        try {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel("sms", "SMS xabarlar", NotificationManager.IMPORTANCE_HIGH)
            )
            val open = Intent(ctx, MainActivity::class.java)
                .putExtra("address", addr)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pi = PendingIntent.getActivity(
                ctx, addr.hashCode(), open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = android.app.Notification.Builder(ctx, "sms")
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle(lookupName(ctx, addr) ?: addr)
                .setContentText(body)
                .setStyle(android.app.Notification.BigTextStyle().bigText(body))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            nm.notify(addr.hashCode(), n)
        } catch (_: Exception) { }
    }
}

/** MMS qabul qilish hozircha qo'llab-quvvatlanmaydi, lekin birlamchi ilova uchun majburiy. */
class MmsReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) { }
}

class RespondService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
