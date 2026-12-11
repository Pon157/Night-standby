package com.example.nightstandby

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class StandbyActivity : AppCompatActivity() {

    private lateinit var rootContainer: View
    private lateinit var textClock: TextView
    private lateinit var textDate: TextView
    private lateinit var tvAlarm: TextView
    private lateinit var tvTrackTitle: TextView
    private lateinit var tvTrackArtist: TextView
    private lateinit var btnPlayPause: Button
    private lateinit var btnPrev: Button
    private lateinit var btnNext: Button
    private lateinit var btnNightModeToggle: TextView

    private var isRedNightMode = false
    private var initialY = 0f
    private val burnInHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Полноэкранный режим поверх экрана блокировки
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Скрываем системные кнопки и шторку
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        )

        setContentView(R.layout.activity_standby)
        initViews()
        setupMedia()
        setupAlarmInfo()
        setupBurnInProtection()
        checkNotificationPermission()
    }

    private fun initViews() {
        rootContainer = findViewById(R.id.rootContainer)
        textClock = findViewById(R.id.textClock)
        textDate = findViewById(R.id.textDate)
        tvAlarm = findViewById(R.id.tvAlarm)
        tvTrackTitle = findViewById(R.id.tvTrackTitle)
        tvTrackArtist = findViewById(R.id.tvTrackArtist)
        btnPlayPause = findViewById(R.id.btnPlayPause)
        btnPrev = findViewById(R.id.btnPrev)
        btnNext = findViewById(R.id.btnNext)
        btnNightModeToggle = findViewById(R.id.btnNightModeToggle)

        // Тап по будильнику открывает стандартные часы Huawei
        findViewById<View>(R.id.alarmLayout).setOnClickListener {
            val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
            startActivity(intent)
        }

        // Переключение красного ночного фильтра
        btnNightModeToggle.setOnClickListener {
            isRedNightMode = !isRedNightMode
            val accentColor = if (isRedNightMode) Color.parseColor("#FF2200") else Color.WHITE
            val subColor = if (isRedNightMode) Color.parseColor("#771100") else Color.parseColor("#888888")

            textClock.setTextColor(accentColor)
            textDate.setTextColor(subColor)
            tvTrackTitle.setTextColor(accentColor)
            tvTrackArtist.setTextColor(subColor)
            btnNightModeToggle.text = if (isRedNightMode) {
                "🌙 Красный фильтр: ВКЛ (тап для выключения)"
            } else {
                "🌙 Красный фильтр: ВЫКЛ (тап для включения)"
            }
        }
    }

    private fun setupMedia() {
        MediaNotificationListener.onMetadataChanged = { title, artist, isPlaying ->
            runOnUiThread {
                tvTrackTitle.text = title
                tvTrackArtist.text = artist
                btnPlayPause.text = if (isPlaying) "⏸" else "▶"
            }
        }

        btnPlayPause.setOnClickListener {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
        btnPrev.setOnClickListener {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
        btnNext.setOnClickListener {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
    }

    private fun sendMediaKey(keyCode: Int) {
        val controller = MediaNotificationListener.activeController
        controller?.dispatchMediaButtonEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        controller?.dispatchMediaButtonEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun setupAlarmInfo() {
        try {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val nextAlarm = alarmManager.nextAlarmClock
            if (nextAlarm != null) {
                val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
                tvAlarm.text = "⏰ Будильник: \${sdf.format(Date(nextAlarm.triggerTime))}"
            } else {
                tvAlarm.text = "⏰ Будильник: не заведен"
            }
        } catch (_: Exception) {
            tvAlarm.text = "⏰ Будильник: тап для настройки"
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> initialY = event.y
            MotionEvent.ACTION_MOVE -> {
                val deltaY = initialY - event.y
                val layoutParams = window.attributes
                var brightness = layoutParams.screenBrightness
                if (brightness < 0) brightness = 0.5f

                brightness += deltaY / 3000f
                brightness = brightness.coerceIn(0.01f, 1.0f)

                layoutParams.screenBrightness = brightness
                window.attributes = layoutParams
            }
        }
        return true
    }

    // Защита от выгорания OLED: сдвиг пикселей каждые 2 минуты
    private fun setupBurnInProtection() {
        val runnable = object : Runnable {
            override fun run() {
                val shiftX = Random.nextInt(-6, 6).toFloat()
                val shiftY = Random.nextInt(-6, 6).toFloat()
                rootContainer.translationX = shiftX
                rootContainer.translationY = shiftY
                burnInHandler.postDelayed(this, 120_000)
            }
        }
        burnInHandler.post(runnable)
    }

    private fun checkNotificationPermission() {
        val enabledListeners = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        if (enabledListeners == null || !enabledListeners.contains(packageName)) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        burnInHandler.removeCallbacksAndMessages(null)
    }
}
