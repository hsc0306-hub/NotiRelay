package com.hsc.notirelay.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.hsc.notirelay.data.Store
import com.hsc.notirelay.engine.RuleEngine
import com.hsc.notirelay.model.NotiItem
import com.hsc.notirelay.model.SMS_LABEL
import com.hsc.notirelay.model.SMS_PKG
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 문자를 알림이 아니라 원문 그대로 받는다 (RECEIVE_SMS 권한 필요) */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        Store.init(context.applicationContext)

        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (parts.isEmpty()) return
        val sender = parts.first().displayOriginatingAddress.orEmpty()
        val body = parts.joinToString("") { it.displayMessageBody.orEmpty() }

        val item = NotiItem(pkg = SMS_PKG, appLabel = SMS_LABEL, title = sender, text = body)
        Store.addNoti(item)

        val pending = goAsync()
        scope.launch {
            try {
                RuleEngine.process(item)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
