package com.example.tvtimerlock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class BootReceiver : BroadcastReceiver() {

    private fun getTodayString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    private fun isValidSystemDate(): Boolean {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        return year >= 2025
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val allowedActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_REBOOT,
            Intent.ACTION_SCREEN_ON,
            Intent.ACTION_USER_PRESENT,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED
        )
        if (action !in allowedActions) return

        val storageContext = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.createDeviceProtectedStorageContext()
        } else {
            context
        }
        val prefs = storageContext.getSharedPreferences("TVLockPrefs", Context.MODE_PRIVATE)

        val isLocked = prefs.getBoolean("is_locked", false)
        val endTime = prefs.getLong("end_time", 0L)
        val lastDate = prefs.getString("last_date", "") ?: ""
        val today = getTodayString()
        val autoStartNextDay = prefs.getBoolean("auto_start_next_day", true)
        val dailyMinutes = prefs.getLong("daily_limit_minutes", 30L)

        // Chỉ reset sang ngày mới khi đồng hồ hệ thống đã đồng bộ hợp lệ (>= 2025) VÀ ngày mới > ngày đã lưu
        if (isValidSystemDate() && lastDate.isNotEmpty() && today > lastDate) {
            val newEndTime = if (autoStartNextDay && dailyMinutes > 0L) {
                System.currentTimeMillis() + (dailyMinutes * 60 * 1000L)
            } else {
                0L
            }
            prefs.edit()
                .putString("last_date", today)
                .putBoolean("is_locked", false)
                .putLong("end_time", newEndTime)
                .commit()

            if (newEndTime > 0L) {
                startTimerServiceAndWatchdog(context)
            }
            return
        }

        // Nếu đang bị khóa hoặc vẫn còn bộ đếm giờ đang chạy -> bật service + watchdog + ép hiện LockActivity nếu đã khóa
        if (isLocked || endTime > 0L) {
            startTimerServiceAndWatchdog(context)
            if (isLocked) {
                try {
                    val lockIntent = Intent(context, LockActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                    }
                    context.startActivity(lockIntent)
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun startTimerServiceAndWatchdog(context: Context) {
        try {
            val serviceIntent = Intent(context, TimerService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        } catch (_: Exception) {
        }
        WatchdogReceiver.scheduleNext(context, 10_000L)
    }
}
