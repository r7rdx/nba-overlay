package br.com.placarflutuante.nba

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.*
import android.widget.*
import java.util.concurrent.Executors

class OverlayService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var wm: WindowManager
    private var panel: View? = null
    private var gameId=""; private var away=""; private var home=""; private var gameDate=""; private var target=232
    private var minimized=false
    private lateinit var content: LinearLayout
    private lateinit var scoreText: TextView
    private lateinit var totalText: TextView
    private lateinit var remainingText: TextView
    private lateinit var statusText: TextView
    private val refresh = object : Runnable { override fun run() { fetch(); handler.postDelayed(this, 5000) } }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") { stopSelf(); return START_NOT_STICKY }
        gameId=intent?.getStringExtra("game_id") ?: gameId; away=intent?.getStringExtra("away") ?: away; home=intent?.getStringExtra("home") ?: home; gameDate=intent?.getStringExtra("game_date") ?: gameDate; target=intent?.getIntExtra("meta", target) ?: target
        createNotification(); showPanel(); handler.removeCallbacks(refresh); handler.post(refresh)
        return START_STICKY
    }
    private fun createNotification() {
        val channel="nba_overlay_channel"
        if (Build.VERSION.SDK_INT >= 26) { val nm=getSystemService(NotificationManager::class.java); nm.createNotificationChannel(NotificationChannel(channel,"NBA placar ao vivo",NotificationManager.IMPORTANCE_LOW)) }
        val stop=PendingIntent.getService(this,1,Intent(this,OverlayService::class.java).setAction("STOP"),PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT>=23) PendingIntent.FLAG_IMMUTABLE else 0)
        val n=if (Build.VERSION.SDK_INT>=26) Notification.Builder(this,channel) else Notification.Builder(this)
        startForeground(7,n.setContentTitle("NBA Placar Flutuante").setContentText("Acompanhando $away x $home").setSmallIcon(android.R.drawable.ic_media_play).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Encerrar",stop).build())
    }
    private fun showPanel() {
        wm=getSystemService(WINDOW_SERVICE) as WindowManager
        val bg=GradientDrawable().apply { setColor(Color.rgb(23,27,33)); cornerRadius=24f; setStroke(2,Color.rgb(75,85,99)) }
        content=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(18,14,18,14); background=bg }
        val header=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        val title=TextView(this).apply { text="$away  x  $home"; textSize=15f; setTextColor(Color.WHITE); setTypeface(null,1) }
        val close=TextView(this).apply { text="  ×  "; textSize=22f; setTextColor(Color.WHITE); setOnClickListener { stopSelf() } }
        val min=TextView(this).apply { text="  −  "; textSize=22f; setTextColor(Color.WHITE); setOnClickListener { minimized=!minimized; content.getChildAt(1).visibility=if(minimized) View.GONE else View.VISIBLE; content.getChildAt(2).visibility=if(minimized) View.GONE else View.VISIBLE; content.getChildAt(3).visibility=if(minimized) View.GONE else View.VISIBLE } }
        header.addView(title,LinearLayout.LayoutParams(0,-2,1f)); header.addView(min); header.addView(close); content.addView(header)
        scoreText=makeText("$away  0       $home  0",20f,true); content.addView(scoreText)
        totalText=makeText("TOTAL: 0  /  META: $target",14f,false); content.addView(totalText)
        remainingText=makeText("FALTAM $target PONTOS",19f,true,Color.rgb(74,222,128)); content.addView(remainingText)
        statusText=makeText("Conectando à ESPN...",11f,false,Color.LTGRAY); content.addView(statusText)
        val params=WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,if(Build.VERSION.SDK_INT>=26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply { gravity=Gravity.TOP or Gravity.END; x=20; y=160 }
        var sx=0f; var sy=0f; var ox=0; var oy=0
        content.setOnTouchListener { _,e -> when(e.action) { MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; ox=params.x; oy=params.y; true }; MotionEvent.ACTION_MOVE -> { params.x=ox+(sx-e.rawX).toInt(); params.y=oy+(e.rawY-sy).toInt(); wm.updateViewLayout(content,params); true }; else -> false } }
        panel=content; wm.addView(content,params)
    }
    private fun makeText(s:String,size:Float,bold:Boolean,color:Int=Color.WHITE)=TextView(this).apply { text=s; textSize=size; setTextColor(color); setPadding(0,7,0,7); if(bold)setTypeface(null,1) }
    private fun fetch() { executor.execute { try { val g=NbaApi.game(gameId, gameDate); if(g!=null) handler.post { scoreText.text="${g.away}  ${g.awayScore}       ${g.home}  ${g.homeScore}"; totalText.text="TOTAL: ${g.total}  /  META: $target"; val left=target-g.total; remainingText.text=if(left>0) "FALTAM $left PONTOS" else "META ATINGIDA  (+${-left})"; statusText.text=g.status.ifBlank { "Atualizado automaticamente" } } else handler.post { statusText.text="Jogo indisponível na fonte" } } catch (_:Exception) { handler.post { statusText.text="Sem atualização; tentando novamente..." } } } }
    override fun onDestroy() { handler.removeCallbacks(refresh); if(panel!=null) try { wm.removeView(panel) } catch (_:Exception) {}; stopForeground(STOP_FOREGROUND_REMOVE); super.onDestroy() }
    override fun onBind(intent:Intent?):IBinder?=null
}
