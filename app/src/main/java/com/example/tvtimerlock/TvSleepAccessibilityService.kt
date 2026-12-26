package com.example.tvtimerlock

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.view.accessibility.AccessibilityEvent

class TvSleepAccessibilityService : AccessibilityService() {

    private val sleepReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == ACTION_SLEEP_TV) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    // Android 9+: Khóa màn hình / đưa TV về chế độ nghỉ (standby)
                    performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                } else {
                    // Fallback Android < 9: Mở màn hình tắt/nguồn hoặc về Home
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val filter = IntentFilter(ACTION_SLEEP_TV)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(sleepReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(sleepReceiver, filter)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Không cần theo dõi sự kiện giao diện
    }

    override fun onInterrupt() {
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(sleepReceiver)
        } catch (_: Exception) {
        }
    }

    companion object {
        const val ACTION_SLEEP_TV = "com.example.tvtimerlock.ACTION_SLEEP_TV"

        fun triggerSleep(context: Context) {
            // 1. Gửi broadcast tới AccessibilityService để khóa/tắt màn hình TV
            val intent = Intent(ACTION_SLEEP_TV).apply {
                setPackage(context.packageName)
            }
            context.sendBroadcast(intent)

            // 2. Gửi lệnh hệ thống dự phòng (hoạt động nếu thiết bị đã cấp quyền hoặc root)
            try {
                Runtime.getRuntime().exec(arrayOf("sh", "-c", "input keyevent 223"))
            } catch (_: Exception) {
            }
        }
    }
}
