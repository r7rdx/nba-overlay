package br.com.placarflutuante.nba

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.Executors

class OverlayService : Service() {
    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private var wm: WindowManager? = null
    private var bubbleView: View? = null
    private var params: WindowManager.LayoutParams? = null

    private var gameId = ""
    private var away = "AWY"
    private var home = "HME"
    private var meta = 232
    private var gameDate = ""
    private var minimized = false

    private lateinit var tvHeader: TextView
    private lateinit var tvTiming: TextView
    private lateinit var tvScore: TextView
    private lateinit var tvTotal: TextView
    private lateinit var tvDiff: TextView
    private lateinit var bodyContainer: LinearLayout

    private val pollRunnable = object : Runnable {
        override fun run() {
            fetchAndRender()
            handler.postDelayed(this, 5000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        gameId = intent?.getStringExtra("game_id") ?: gameId
        away = intent?.getStringExtra("away") ?: away
        home = intent?.getStringExtra("home") ?: home
        meta = intent?.getIntExtra("meta", meta) ?: meta
        gameDate = intent?.getStringExtra("game_date") ?: gameDate

        startForegroundCompact()
        if (bubbleView == null) createOverlay()
        renderValues(0, 0, "Carregando...")
        handler.removeCallbacks(pollRunnable)
        handler.post(pollRunnable)
        return START_STICKY
    }

    private fun startForegroundCompact() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channelId = "nba_overlay_channel"
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(channelId, "Placar Flutuante NBA", NotificationManager.IMPORTANCE_LOW)
            )
            val notif: Notification = Notification.Builder(this, channelId)
                .setContentTitle("$away x $home")
                .setContentText("Painel flutuante ativo")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .build()
            startForeground(101, notif)
        }
    }

    private fun createOverlay() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 32
            y = 180
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 20, 24, 20)
            background = GradientDrawable().apply {
                setColor(0xEE0B1017.toInt())
                cornerRadius = 28f
                setStroke(2, 0xFF334155.toInt())
            }
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        tvHeader = TextView(this).apply {
            text = "$away x $home"
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        topBar.addView(tvHeader, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val btnMin = TextView(this).apply {
            text = "  −  "
            setTextColor(0xFF94A3B8.toInt())
            textSize = 18f
            setOnClickListener {
                minimized = !minimized
                bodyContainer.visibility = if (minimized) View.GONE else View.VISIBLE
            }
        }
        val btnClose = TextView(this).apply {
            text = "  ✕  "
            setTextColor(0xFFF87171.toInt())
            textSize = 16f
            setOnClickListener { stopSelf() }
        }
        topBar.addView(btnMin)
        topBar.addView(btnClose)
        root.addView(topBar)

        tvTiming = TextView(this).apply {
            text = "Aguardando..."
            setTextColor(0xFF38BDF8.toInt())
            textSize = 12f
            setPadding(0, 4, 0, 8)
        }
        root.addView(tvTiming)

        bodyContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        tvScore = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 20f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        tvTotal = TextView(this).apply {
            setTextColor(0xFFCBD5E1.toInt())
            textSize = 13f
            setPadding(0, 6, 0, 4)
        }
        tvDiff = TextView(this).apply {
            textSize = 15f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }

        bodyContainer.addView(tvScore)
        bodyContainer.addView(tvTotal)
        bodyContainer.addView(tvDiff)
        root.addView(bodyContainer)

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f

        topBar.setOnTouchListener { _, event ->
            val lp = params ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x
                    startY = lp.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = startX + (event.rawX - touchX).toInt()
                    lp.y = startY + (event.rawY - touchY).toInt()
                    wm?.updateViewLayout(bubbleView, lp)
                    true
                }
                else -> false
            }
        }

        bubbleView = root
        wm?.addView(bubbleView, params)
    }

    private fun fetchAndRender() {
        executor.execute {
            try {
                val game = NbaApi.gameById(gameDate, gameId)
                handler.post {
                    if (game != null) {
                        renderValues(game.awayScore, game.homeScore, game.timingLine)
                    } else {
                        renderValues(0, 0, "Sem dados")
                    }
                }
            } catch (_: Exception) {
                handler.post { renderValues(0, 0, "Erro de rede") }
            }
        }
    }

    private fun renderValues(awayPts: Int, homePts: Int, timing: String) {
        if (!::tvScore.isInitialized) return
        val total = awayPts + homePts
        val diff = meta - total
        tvHeader.text = "$away x $home"
        tvTiming.text = timing
        tvScore.text = "$away $awayPts   $home $homePts"
        tvTotal.text = "TOTAL: $total / META: $meta"
        if (diff > 0) {
            tvDiff.text = "FALTAM $diff PONTOS"
            tvDiff.setTextColor(0xFF22C55E.toInt())
        } else {
            tvDiff.text = "META BATIDA (+${total - meta})"
            tvDiff.setTextColor(0xFF38BDF8.toInt())
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(pollRunnable)
        bubbleView?.let { runCatching { wm?.removeView(it) } }
        executor.shutdownNow()
        super.onDestroy()
    }
}
