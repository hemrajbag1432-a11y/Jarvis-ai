package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.device.IncomingSmsBus
import com.example.device.IncomingSmsEvent

class SmsReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
    val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
    val grouped = linkedMapOf<String, StringBuilder>()
    var timestamp = System.currentTimeMillis()
    for (sms in messages) {
      val sender = sms.originatingAddress ?: "Unknown"
      timestamp = sms.timestampMillis
      grouped.getOrPut(sender) { StringBuilder() }.append(sms.messageBody.orEmpty())
    }
    for ((sender, body) in grouped) {
      IncomingSmsBus.emit(
        IncomingSmsEvent(sender = sender, body = body.toString(), timestampMs = timestamp)
      )
    }
  }
}
