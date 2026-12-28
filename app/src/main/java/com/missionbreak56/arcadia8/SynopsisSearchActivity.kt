package com.missionbreak56.arcadia8

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Browse sourced text before applying it to the editor. */
class SynopsisSearchActivity : ComponentActivity() {
    private lateinit var query: EditText
    private lateinit var status: TextView
    private lateinit var list: LinearLayout
    private var generation = 0
    private val seen = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = AppUi.page(this, 24, 12)
        page.addView(AppUi.header(this, "Buscar sinopses") { finish() })
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        query = EditText(this).apply {
            setSingleLine()
            setText(intent.getStringExtra("query").orEmpty())
            hint = "Nome do jogo"
            setTextColor(AppUi.TEXT)
            setHintTextColor(AppUi.MUTED)
            AppUi.typography(this, 400)
            setOnEditorActionListener { _, _, _ -> search(); true }
        }
        row.addView(query, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(Button(this).apply {
            text = "Pesquisar"
            AppUi.button(this)
            setOnClickListener { search() }
        })
        page.addView(row)
        status = AppUi.text(this, "", 15, AppUi.MUTED)
        page.addView(status)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(page)
        search()
    }

    private fun search() {
        val term = query.text.toString().trim()
        val request = ++generation
        list.removeAllViews()
        seen.clear()
        if (term.isBlank()) { status.text = "Informe o nome do jogo."; return }
        val sources = listOf<() -> List<SynopsisSearch.Choice>>(
            { SynopsisSearch.hacks(term) }
        ) + SynopsisSearch.hosts.map { host -> { SynopsisSearch.wiki(host, term) } }
        var completed = 0
        var failures = 0
        status.text = "Buscando em ${sources.size} fontes…"
        sources.forEach { source ->
            lifecycleScope.launch {
                val result = withContext(Dispatchers.IO) { runCatching { source() } }
                result.exceptionOrNull()?.let { android.util.Log.w("SynopsisSearch", "Falha ao consultar fonte", it) }
                if (request != generation || isFinishing || isDestroyed) return@launch
                completed++
                if (result.isFailure) failures++
                result.getOrDefault(emptyList()).forEach { choice ->
                    val key = CoverMatch.normalize(choice.text)
                    if (key.isNotBlank() && seen.add(key)) addChoice(choice)
                }
                status.text = when {
                    completed < sources.size -> "${seen.size} opções · consultando fontes ($completed/${sources.size})"
                    seen.isEmpty() && failures > 0 -> "Nenhuma opção disponível · algumas fontes falharam. Tente novamente."
                    seen.isEmpty() -> "Nenhuma sinopse encontrada. Tente outro nome."
                    failures > 0 -> "${seen.size} opções · algumas fontes indisponíveis"
                    else -> "${seen.size} opções · selecione para ler e usar"
                }
            }
        }
    }

    private fun addChoice(choice: SynopsisSearch.Choice) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, AppUi.dp(this@SynopsisSearchActivity, 8), 0, AppUi.dp(this@SynopsisSearchActivity, 8))
        }
        card.addView(AppUi.text(this, "${choice.source} · ${choice.kind}", 15, AppUi.ACCENT))
        card.addView(AppUi.text(this, choice.text, 16).apply {
            maxLines = 4
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        card.addView(Button(this).apply {
            text = "Ler e escolher · ${choice.title}"
            AppUi.button(this)
            setOnClickListener {
                val content = AppUi.text(this@SynopsisSearchActivity, choice.text, 18).apply {
                    setPadding(AppUi.dp(context, 20), AppUi.dp(context, 12), AppUi.dp(context, 20), AppUi.dp(context, 12))
                }
                AlertDialog.Builder(this@SynopsisSearchActivity)
                    .setTitle("${choice.source} · ${choice.kind}")
                    .setView(ScrollView(this@SynopsisSearchActivity).apply { addView(content) })
                    .setNegativeButton("Voltar", null)
                    .setNeutralButton("Ver fonte") { _, _ ->
                        runCatching {
                            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(choice.url)))
                        }.onFailure {
                            android.widget.Toast.makeText(this@SynopsisSearchActivity,
                                "Nenhum navegador disponível.", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                    .setPositiveButton("Usar esta sinopse") { _, _ ->
                        setResult(Activity.RESULT_OK, Intent().putExtra("synopsis", choice.text))
                        finish()
                    }.show().also { AppUi.remote(it) }
            }
        })
        list.addView(card)
    }

    companion object {
        fun intent(context: Context, title: String) =
            Intent(context, SynopsisSearchActivity::class.java).putExtra("query", title)
    }
}
