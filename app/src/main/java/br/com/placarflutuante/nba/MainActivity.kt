package br.com.placarflutuante.nba

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val executor = Executors.newCachedThreadPool()
    private var games: List<Game> = emptyList()

    private lateinit var list: Spinner
    private lateinit var dateButton: Button
    private var selectedDate = SimpleDateFormat("yyyyMMdd", Locale.US).format(Calendar.getInstance().time)
    private lateinit var meta: EditText
    private lateinit var status: TextView

    private lateinit var awayLogoView: ImageView
    private lateinit var homeLogoView: ImageView
    private lateinit var awayNameView: TextView
    private lateinit var homeNameView: TextView
    private lateinit var timingBadgeView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
        }
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = 0xFF070B12.toInt()

        val bgMain = 0xFF070B12.toInt()
        val cardBg = 0xFF111827.toInt()
        val surface = 0xFF1E293B.toInt()
        val nbaOrange = 0xFFF97316.toInt()
        val nbaBlue = 0xFF1D4ED8.toInt()
        val accentGreen = 0xFF22C55E.toInt()
        val muted = 0xFF94A3B8.toInt()

        val scroll = ScrollView(this).apply {
            setBackgroundColor(bgMain)
            clipToPadding = false
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 32)
        }

        scroll.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val mask = WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                val b = insets.getInsets(mask)
                v.setPadding(b.left, b.top + 8, b.right, b.bottom + 12)
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop + 8,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom + 12
                )
            }
            insets
        }

        fun card(strokeColor: Int = 0xFF243247.toInt(), bg: Int = cardBg): LinearLayout =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(18, 18, 18, 18)
                background = GradientDrawable().apply {
                    setColor(bg)
                    cornerRadius = 26f
                    setStroke(2, strokeColor)
                }
            }

        val headerCard = card(strokeColor = 0xFF334155.toInt(), bg = 0xFF0E1624.toInt())
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tag = TextView(this).apply {
            text = "NBA"
            textSize = 12f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(14, 6, 14, 6)
            background = GradientDrawable().apply {
                setColor(nbaOrange)
                cornerRadius = 999f
            }
        }
        topRow.addView(tag)
        topRow.addView(TextView(this).apply {
            text = "  PLACAR FLUTUANTE"
            textSize = 20f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        })
        headerCard.addView(topRow)
        headerCard.addView(TextView(this).apply {
            text = "Horário de Brasília (BRT) • Quarto, relógio e meta ao vivo"
            textSize = 13f
            setTextColor(muted)
            setPadding(0, 8, 0, 0)
        })
        root.addView(headerCard)

        val selectorCard = card().apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 }
        }
        selectorCard.addView(TextView(this).apply {
            text = "DATA DOS JOGOS"
            textSize = 11f
            setTextColor(muted)
            letterSpacing = 0.1f
            setPadding(0, 0, 0, 8)
        })
        dateButton = Button(this).apply {
            text = dateLabel()
            setTextColor(Color.WHITE)
            textSize = 14f
            background = GradientDrawable().apply {
                setColor(surface)
                cornerRadius = 18f
            }
            setPadding(16, 20, 16, 20)
            setOnClickListener { chooseDate() }
        }
        selectorCard.addView(dateButton)

        selectorCard.addView(TextView(this).apply {
            text = "PARTIDA (NOMES COMPLETOS + ESCUDOS)"
            textSize = 11f
            setTextColor(muted)
            letterSpacing = 0.1f
            setPadding(0, 18, 0, 8)
        })
        list = Spinner(this).apply {
            background = GradientDrawable().apply {
                setColor(0xFF0A101A.toInt())
                cornerRadius = 18f
                setStroke(2, 0xFF334155.toInt())
            }
            setPadding(14, 12, 14, 12)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    updateMatchupPreview()
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }
        selectorCard.addView(list, LinearLayout.LayoutParams(-1, -2))

        val previewBox = card(strokeColor = 0xFF2B3A52.toInt(), bg = 0xFF0A101A.toInt()).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 14 }
        }
        val teamsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        fun teamColumn(isAway: Boolean): Pair<ImageView, TextView> {
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            val iv = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(128, 128)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            val tv = TextView(this).apply {
                text = if (isAway) "Visitante" else "Mandante"
                textSize = 13f
                setTextColor(Color.WHITE)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(4, 8, 4, 0)
            }
            col.addView(iv)
            col.addView(tv)
            teamsRow.addView(col)
            return iv to tv
        }

        val (awayIv, awayTv) = teamColumn(true)
        awayLogoView = awayIv
        awayNameView = awayTv

        teamsRow.addView(TextView(this).apply {
            text = "VS"
            textSize = 13f
            setTextColor(nbaOrange)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(12, 0, 12, 0)
        })

        val (homeIv, homeTv) = teamColumn(false)
        homeLogoView = homeIv
        homeNameView = homeTv

        previewBox.addView(teamsRow)
        timingBadgeView = TextView(this).apply {
            text = "Aguardando jogos..."
            textSize = 12f
            setTextColor(0xFF38BDF8.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 0)
        }
        previewBox.addView(timingBadgeView)
        selectorCard.addView(previewBox)

        val reload = Button(this).apply {
            text = "ATUALIZAR PARTIDAS"
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(nbaBlue)
                cornerRadius = 18f
            }
            setPadding(16, 20, 16, 20)
            setOnClickListener { loadGames() }
        }
        selectorCard.addView(reload, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 14 })
        root.addView(selectorCard)

        val actionCard = card().apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 }
        }
        actionCard.addView(TextView(this).apply {
            text = "META DE PONTOS"
            textSize = 11f
            setTextColor(muted)
            letterSpacing = 0.1f
            setPadding(0, 0, 0, 8)
        })
        meta = EditText(this).apply {
            setText("232")
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
            textSize = 16f
            background = GradientDrawable().apply {
                setColor(0xFF0A101A.toInt())
                cornerRadius = 18f
                setStroke(2, 0xFF334155.toInt())
            }
            setPadding(20, 18, 20, 18)
        }
        actionCard.addView(meta)

        val start = Button(this).apply {
            text = "INICIAR PAINEL FLUTUANTE"
            setTextColor(0xFF052E16.toInt())
            typeface = Typeface.DEFAULT_BOLD
            textSize = 15f
            background = GradientDrawable().apply {
                setColor(accentGreen)
                cornerRadius = 20f
            }
            setPadding(16, 24, 16, 24)
            setOnClickListener { startOverlay() }
        }
        actionCard.addView(start, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 })

        status = TextView(this).apply {
            text = "Carregando partidas..."
            textSize = 13f
            setTextColor(muted)
            setPadding(4, 12, 4, 0)
        }
        actionCard.addView(status)
        root.addView(actionCard)

        scroll.addView(root)
        setContentView(scroll)
        loadGames()
    }

    private fun updateMatchupPreview() {
        val g = games.getOrNull(list.selectedItemPosition) ?: return
        awayNameView.text = g.awayFullName.ifBlank { g.away }
        homeNameView.text = g.homeFullName.ifBlank { g.home }
        timingBadgeView.text = "${g.label}  •  ${g.timingLine}"

        executor.execute {
            val awayBmp = LogoLoader.load(this, g.awayLogoUrl)
            val homeBmp = LogoLoader.load(this, g.homeLogoUrl)
            runOnUiThread {
                if (awayBmp != null) awayLogoView.setImageBitmap(awayBmp) else awayLogoView.setImageResource(android.R.drawable.ic_menu_compass)
                if (homeBmp != null) homeLogoView.setImageBitmap(homeBmp) else homeLogoView.setImageResource(android.R.drawable.ic_menu_compass)
            }
        }
    }

    private fun dateLabel(): String {
        val p = selectedDate
        return "Data • ${p.substring(6, 8)}/${p.substring(4, 6)}/${p.substring(0, 4)}"
    }

    private fun chooseDate() {
        val y = selectedDate.substring(0, 4).toInt()
        val m = selectedDate.substring(4, 6).toInt() - 1
        val d = selectedDate.substring(6, 8).toInt()
        DatePickerDialog(this, { _, year, month, day ->
            selectedDate = String.format(Locale.US, "%04d%02d%02d", year, month + 1, day)
            dateButton.text = dateLabel()
            loadGames()
        }, y, m, d).show()
    }

    private fun loadGames() {
        status.text = "Buscando jogos em BRT..."
        executor.execute {
            try {
                val found = NbaApi.games(selectedDate)
                runOnUiThread {
                    games = found
                    val labels = found.map { "${it.fullLabel}  •  ${it.timingLine}" }
                    val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, labels) {
                        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                            val v = super.getView(position, convertView, parent) as TextView
                            v.setTextColor(Color.WHITE)
                            v.textSize = 14f
                            v.setPadding(12, 14, 12, 14)
                            return v
                        }

                        override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                            val v = super.getDropDownView(position, convertView, parent) as TextView
                            v.setBackgroundColor(0xFF0A101A.toInt())
                            v.setTextColor(Color.WHITE)
                            v.textSize = 14f
                            v.setPadding(24, 24, 24, 24)
                            return v
                        }
                    }
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    list.adapter = adapter
                    updateMatchupPreview()
                    status.text = if (found.isEmpty()) "Nenhuma partida encontrada." else "${found.size} partida(s) disponível(is)."
                }
            } catch (_: Exception) {
                runOnUiThread { status.text = "Erro ao buscar partidas." }
            }
        }
    }

    private fun startOverlay() {
        if (games.isEmpty() || list.selectedItemPosition !in games.indices) {
            Toast.makeText(this, "Atualize e escolha uma partida.", Toast.LENGTH_LONG).show()
            return
        }
        val target = meta.text.toString().toIntOrNull()
        if (target == null || target <= 0) {
            meta.error = "Digite uma meta válida"
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            AlertDialog.Builder(this)
                .setTitle("Permitir sobreposição")
                .setMessage("Ative 'Permitir sobreposição a outros apps' para usar o placar flutuante.")
                .setPositiveButton("Abrir configuração") { _, _ ->
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                }
                .setNegativeButton("Cancelar", null)
                .show()
            return
        }
        val g = games[list.selectedItemPosition]
        val i = Intent(this, OverlayService::class.java).apply {
            putExtra("game_id", g.id)
            putExtra("away", g.away)
            putExtra("home", g.home)
            putExtra("meta", target)
            putExtra("game_date", selectedDate)
        }
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        Toast.makeText(this, "Painel iniciado.", Toast.LENGTH_SHORT).show()
    }
}
6, 24)
            setOnClickListener { startOverlay() }
        }
        actionCard.addView(start, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 })

        status = TextView(this).apply {
            text = "Carregando partidas..."
            textSize = 13f
            setTextColor(muted)
            setPadding(4, 12, 4, 0)
        }
        actionCard.addView(status)
        root.addView(actionCard)

        scroll.addView(root)
        setContentView(scroll)
        loadGames()
    }

    private fun updateMatchupPreview() {
        val g = games.getOrNull(list.selectedItemPosition) ?: return
        awayNameView.text = g.awayFullName.ifBlank { g.away }
        homeNameView.text = g.homeFullName.ifBlank { g.home }
        timingBadgeView.text = "${g.label}  •  ${g.timingLine}"

        executor.execute {
            val awayBmp = LogoLoader.load(this, g.awayLogoUrl)
            val homeBmp = LogoLoader.load(this, g.homeLogoUrl)
            runOnUiThread {
                if (awayBmp != null) awayLogoView.setImageBitmap(awayBmp) else awayLogoView.setImageResource(android.R.drawable.ic_menu_compass)
                if (homeBmp != null) homeLogoView.setImageBitmap(homeBmp) else homeLogoView.setImageResource(android.R.drawable.ic_menu_compass)
            }
        }
    }

    private fun dateLabel(): String {
        val p = selectedDate
        return "Data • ${p.substring(6, 8)}/${p.substring(4, 6)}/${p.substring(0, 4)}"
    }

    private fun chooseDate() {
        val y = selectedDate.substring(0, 4).toInt()
        val m = selectedDate.substring(4, 6).toInt() - 1
        val d = selectedDate.substring(6, 8).toInt()
        DatePickerDialog(this, { _, year, month, day ->
            selectedDate = String.format(Locale.US, "%04d%02d%02d", year, month + 1, day)
            dateButton.text = dateLabel()
            loadGames()
        }, y, m, d).show()
    }

    private fun loadGames() {
        status.text = "Buscando jogos em BRT..."
        executor.execute {
            try {
                val found = NbaApi.games(selectedDate)
                runOnUiThread {
                    games = found
                    val labels = found.map { "${it.fullLabel}  •  ${it.timingLine}" }
                    val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, labels) {
                        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                            val v = super.getView(position, convertView, parent) as TextView
                            v.setTextColor(Color.WHITE)
                            v.textSize = 14f
                            v.setPadding(12, 14, 12, 14)
                            return v
                        }

                        override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                            val v = super.getDropDownView(position, convertView, parent) as TextView
                            v.setBackgroundColor(0xFF0A101A.toInt())
                            v.setTextColor(Color.WHITE)
                            v.textSize = 14f
                            v.setPadding(24, 24, 24, 24)
                            return v
                        }
                    }
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    list.adapter = adapter
                    updateMatchupPreview()
                    status.text = if (found.isEmpty()) "Nenhuma partida encontrada." else "${found.size} partida(s) disponível(is)."
                }
            } catch (_: Exception) {
                runOnUiThread { status.text = "Erro ao buscar partidas." }
            }
        }
    }

    private fun startOverlay() {
        if (games.isEmpty() || list.selectedItemPosition !in games.indices) {
            Toast.makeText(this, "Atualize e escolha uma partida.", Toast.LENGTH_LONG).show()
            return
        }
        val target = meta.text.toString().toIntOrNull()
        if (target == null || target <= 0) {
            meta.error = "Digite uma meta válida"
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            AlertDialog.Builder(this)
                .setTitle("Permitir sobreposição")
                .setMessage("Ative 'Permitir sobreposição a outros apps' para usar o placar flutuante.")
                .setPositiveButton("Abrir configuração") { _, _ ->
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                }
                .setNegativeButton("Cancelar", null)
                .show()
            return
        }
        val g = games[list.selectedItemPosition]
        val i = Intent(this, OverlayService::class.java).apply {
            putExtra("game_id", g.id)
            putExtra("away", g.away)
            putExtra("home", g.home)
            putExtra("meta", target)
            putExtra("game_date", selectedDate)
        }
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        Toast.makeText(this, "Painel iniciado.", Toast.LENGTH_SHORT).show()
    }
}
     .setMessage("Ative 'Permitir sobreposição a outros apps' para o painel aparecer sobre o Chrome e outros aplicativos.")
                .setPositiveButton("Abrir configuração") { _, _ ->
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                }
                .setNegativeButton("Cancelar", null)
                .show()
            return
        }
        val g = games[list.selectedItemPosition]
        val i = Intent(this, OverlayService::class.java).apply {
            putExtra("game_id", g.id)
            putExtra("away", g.away)
            putExtra("home", g.home)
            putExtra("meta", target)
            putExtra("game_date", selectedDate)
        }
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        Toast.makeText(this, "Painel iniciado. Você já pode sair do aplicativo.", Toast.LENGTH_LONG).show()
    }
}
