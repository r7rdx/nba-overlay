package br.com.placarflutuante.nba

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private var games: List<Game> = emptyList()
    private lateinit var list: Spinner
    private lateinit var dateButton: Button
    private var selectedDate = SimpleDateFormat("yyyyMMdd", Locale.US).format(Calendar.getInstance().time)
    private lateinit var meta: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(0xFF101820.toInt())
        }
        fun text(s: String, size: Float, color: Int = 0xFFFFFFFF.toInt()) = TextView(this).apply {
            text = s
            textSize = size
            setTextColor(color)
            setPadding(0, 8, 0, 12)
        }
        root.addView(text("NBA PLACAR FLUTUANTE", 22f))
        root.addView(text("Escolha uma partida e defina sua meta de pontos.", 14f, 0xFFB9C5D0.toInt()))
        dateButton = Button(this).apply { text = dateLabel(); setOnClickListener { chooseDate() } }
        root.addView(text("Data dos jogos", 15f))
        root.addView(dateButton)
        list = Spinner(this)
        root.addView(list, LinearLayout.LayoutParams(-1, 56))
        val reload = Button(this).apply { text = "ATUALIZAR PARTIDAS"; setOnClickListener { loadGames() } }
        root.addView(reload)
        root.addView(text("Meta de pontos", 15f))
        meta = EditText(this).apply {
            setText("232")
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFFB9C5D0.toInt())
            hint = "Ex.: 232"
        }
        root.addView(meta, LinearLayout.LayoutParams(-1, 56))
        val start = Button(this).apply { text = "INICIAR PAINEL FLUTUANTE"; setOnClickListener { startOverlay() } }
        root.addView(start)
        status = text("Carregando jogos...", 13f, 0xFFB9C5D0.toInt())
        root.addView(status)
        root.addView(
            text(
                "O painel mostra a pontuação de cada time, o total e os pontos restantes. Atualização automática a cada 5 segundos (conforme disponibilidade da fonte ESPN).",
                13f,
                0xFFB9C5D0.toInt()
            )
        )
        setContentView(ScrollView(this).apply { addView(root) })
        loadGames()
    }

    private fun dateLabel(): String {
        val parts = selectedDate
        return "Escolher data • ${parts.substring(6, 8)}/${parts.substring(4, 6)}/${parts.substring(0, 4)}"
    }

    private fun chooseDate() {
        val y = selectedDate.substring(0, 4).toInt()
        val m = selectedDate.substring(4, 6).toInt() - 1
        val d = selectedDate.substring(6, 8).toInt()
        DatePickerDialog(
            this,
            DatePickerDialog.OnDateSetListener { _, year, month, day ->
                selectedDate = String.format(Locale.US, "%04d%02d%02d", year, month + 1, day)
                dateButton.text = dateLabel()
                loadGames()
            },
            y,
            m,
            d
        ).show()
    }

    private fun loadGames() {
        status.text = "Buscando partidas de ${dateLabel()}..."
        executor.execute {
            try {
                val found = NbaApi.games(selectedDate)
                runOnUiThread {
                    games = found
                    list.adapter = ArrayAdapter(
                        this,
                        android.R.layout.simple_spinner_dropdown_item,
                        found.map { "${it.label}  •  ${it.status.ifBlank { "Agendado" }}" }
                    )
                    status.text = if (found.isEmpty()) {
                        "Nenhuma partida disponível agora. Tente atualizar."
                    } else {
                        "${found.size} partida(s) encontrada(s)."
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "Não foi possível carregar os jogos. Verifique a internet e tente novamente."
                }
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
