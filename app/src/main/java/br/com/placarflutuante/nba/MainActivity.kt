package br.com.placarflutuante.nba

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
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
    private lateinit var selectedInfo: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val bgMain = 0xFF0B1017.toInt()
        val cardBg = 0xFF131C27.toInt()
        val accent = 0xFF22C55E.toInt()
        val muted = 0xFF94A3B8.toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 32, 24, 32)
            setBackgroundColor(bgMain)
        }

        fun sectionTitle(s: String) = TextView(this).apply {
            text = s.uppercase(Locale.ROOT)
            textSize = 12f
            setTextColor(muted)
            letterSpacing = 0.08f
            setPadding(0, 18, 0, 8)
        }

        fun cardBox(): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 16)
            background = GradientDrawable().apply {
                setColor(cardBg)
                cornerRadius = 24f
                setStroke(2, 0xFF1E293B.toInt())
            }
        }

        root.addView(TextView(this).apply {
            text = "NBA PLACAR FLUTUANTE"
            textSize = 22f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(this).apply {
            text = "Horário de Brasília (BRT) • Relógio e meta ao vivo"
            textSize = 13f
            setTextColor(muted)
            setPadding(0, 4, 0, 12)
        })

        val mainCard = cardBox()

        mainCard.addView(sectionTitle("Data dos jogos"))
        dateButton = Button(this).apply {
            text = dateLabel()
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(0xFF1E293B.toInt())
                cornerRadius = 18f
            }
            setPadding(16, 20, 16, 20)
            setOnClickListener { chooseDate() }
        }
        mainCard.addView(dateButton)

        mainCard.addView(sectionTitle("Escolha a partida"))
        list = Spinner(this).apply {
            background = GradientDrawable().apply {
                setColor(0xFF0F172A.toInt())
                cornerRadius = 18f
                setStroke(2, 0xFF334155.toInt())
            }
            setPadding(16, 12, 16, 12)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    updateSelectedInfo()
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }
        mainCard.addView(list, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))

        selectedInfo = TextView(this).apply {
            text = "Nenhuma partida selecionada"
            textSize = 13f
            setTextColor(0xFF38BDF8.toInt())
            setPadding(4, 10, 4, 4)
        }
        mainCard.addView(selectedInfo)

        val reload = Button(this).apply {
            text = "ATUALIZAR PARTIDAS"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(0xFF2563EB.toInt())
                cornerRadius = 18f
            }
            setPadding(16, 20, 16, 20)
            setOnClickListener { loadGames() }
        }
        mainCard.addView(reload, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = 14
        })

        mainCard.addView(sectionTitle("Meta de pontos"))
        meta = EditText(this).apply {
            setText("232")
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
            hint = "Ex.: 232"
            background = GradientDrawable().apply {
                setColor(0xFF0F172A.toInt())
                cornerRadius = 18f
                setStroke(2, 0xFF334155.toInt())
            }
            setPadding(20, 18, 20, 18)
        }
        mainCard.addView(meta)

        val start = Button(this).apply {
            text = "INICIAR PAINEL FLUTUANTE"
            setTextColor(0xFF052E16.toInt())
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(accent)
                cornerRadius = 20f
            }
            setPadding(16, 24, 16, 24)
            setOnClickListener { startOverlay() }
        }
        mainCard.addView(start, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = 20
        })

        status = TextView(this).apply {
            text = "Carregando jogos..."
            textSize = 13f
            setTextColor(muted)
            setPadding(4, 14, 4, 4)
        }
        mainCard.addView(status)

        root.addView(mainCard)

        root.addView(TextView(this).apply {
            text = "Toque na caixa da partida para abrir a lista completa. O painel mostra placar, quarto/relógio NBA, total e pontos restantes."
            textSize = 12f
            setTextColor(muted)
            setPadding(4, 14, 4, 0)
        })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(bgMain)
            addView(root)
        })
        loadGames()
    }

    private fun updateSelectedInfo() {
        val g = games.getOrNull(list.selectedItemPosition) ?: return
        selectedInfo.text = "Selecionado: ${g.label}  •  ${g.timingLine}"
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
                    val labels = found.map { "${it.label}  •  ${it.timingLine}" }
                    val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, labels) {
                        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                            val v = super.getView(position, convertView, parent) as TextView
                            v.setTextColor(Color.WHITE)
                            v.textSize = 15f
                            v.setPadding(12, 14, 12, 14)
                            return v
                        }

                        override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                            val v = super.getDropDownView(position, convertView, parent) as TextView
                            v.setBackgroundColor(0xFF0F172A.toInt())
                            v.setTextColor(Color.WHITE)
                            v.textSize = 15f
                            v.setPadding(24, 24, 24, 24)
                            return v
                        }
                    }
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    list.adapter = adapter
                    updateSelectedInfo()
                    status.text = if (found.isEmpty()) {
                        "Nenhuma partida disponível agora. Tente atualizar."
                    } else {
                        "${found.size} partida(s) encontrada(s) — toque para escolher."
                    }
                }
            } catch (_: Exception) {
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
