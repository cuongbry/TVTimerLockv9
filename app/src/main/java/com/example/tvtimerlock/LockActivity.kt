package com.example.tvtimerlock

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class LockActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var enteredPin = ""

    private fun getPrefs() = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        createDeviceProtectedStorageContext()
    } else {
        this
    }).getSharedPreferences("TVLockPrefs", Context.MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
        setContentView(R.layout.overlay_lock)

        val prefs = getPrefs()
        val dailyMinutes = prefs.getLong("daily_limit_minutes", 30L)
        val savedPin = prefs.getString("pin", "0000")

        val tvLockTitle = findViewById<TextView>(R.id.tvLockTitle)
        val tvLockMessage = findViewById<TextView>(R.id.tvLockMessage)
        val tvCountdown = findViewById<TextView>(R.id.tvCountdown)
        val layoutPinPad = findViewById<View>(R.id.layoutPinPad)
        val btnShowPin = findViewById<Button>(R.id.btnShowPin)
        val btnHidePin = findViewById<Button>(R.id.btnHidePin)
        val tvPinDisplay = findViewById<TextView>(R.id.tvPinDisplay)
        val tvError = findViewById<TextView>(R.id.tvError)

        val defaultMsg = "Hôm nay đã xem $dailyMinutes phút, tối đa $dailyMinutes phút. Nghỉ mắt thôi nào!"
        tvLockTitle.text = prefs.getString("lock_title", "Đã xem quá thời gian quy định")
        tvLockMessage.text = prefs.getString("lock_message", defaultMsg)

        var secondsLeft = 60
        val countdownRunnable = object : Runnable {
            override fun run() {
                if (isFinishing) return
                if (secondsLeft > 0) {
                    tvCountdown.text = "Tự tắt TV sau $secondsLeft giây"
                    secondsLeft--
                    handler.postDelayed(this, 1000)
                } else {
                    tvCountdown.text = "Đang tự động tắt TV..."
                    TvSleepAccessibilityService.triggerSleep(this@LockActivity)
                }
            }
        }
        handler.post(countdownRunnable)

        btnShowPin.setOnClickListener { layoutPinPad.visibility = View.VISIBLE }
        btnHidePin.setOnClickListener { layoutPinPad.visibility = View.GONE }

        val numberIds = listOf(
            R.id.btn0, R.id.btn1, R.id.btn2, R.id.btn3, R.id.btn4,
            R.id.btn5, R.id.btn6, R.id.btn7, R.id.btn8, R.id.btn9
        )
        for (id in numberIds) {
            findViewById<Button>(id).setOnClickListener { btn ->
                if (enteredPin.length < 4) {
                    enteredPin += (btn as Button).text.toString()
                    tvPinDisplay.text = "•".repeat(enteredPin.length)
                    tvError.text = ""
                }
            }
        }

        findViewById<Button>(R.id.btnClear).setOnClickListener {
            enteredPin = ""
            tvPinDisplay.text = ""
            tvError.text = ""
        }

        findViewById<Button>(R.id.btnOk).setOnClickListener {
            if (enteredPin == savedPin) {
                prefs.edit()
                    .putBoolean("is_locked", false)
                    .putLong("end_time", 0L)
                    .commit()
                stopService(android.content.Intent(this, TimerService::class.java))
                finish()
            } else {
                tvError.text = "Sai mã PIN! Vui lòng thử lại."
                enteredPin = ""
                tvPinDisplay.text = ""
            }
        }
    }

    override fun onBackPressed() {
        // Chặn nút Back khi đang bị khóa
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }
}
