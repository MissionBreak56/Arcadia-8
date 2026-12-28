package com.missionbreak56.arcadia8

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/** Search public artwork catalogs and choose a cover with touch, remote, or gamepad. */
class CoverSearchActivity : ComponentActivity() {
    private lateinit var query: EditText
    private lateinit var status: TextView
    private lateinit var grid: GridView
    private lateinit var system: ConsoleSystem
    private var provider = CoverProviders.Provider.HACKS
    private var generation = 0
    private val workers = Executors.newFixedThreadPool(3)
    private val main = Handler(Looper.getMainLooper())
    private val cache = object : LruCache<String, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private var results = emptyList<CoverProviders.Art>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        system = ConsoleSystem.fromId(intent.getStringExtra("system"))
        val page = AppUi.page(this, 24, 12)
        page.addView(AppUi.header(this, "Buscar capas") { finish() })
        val providers = LinearLayout(this)
        CoverProviders.Provider.entries.forEach { source ->
            Button(this).apply {
                text = source.label
                AppUi.button(this)
                setOnClickListener {
                    provider = source
                    updateProviderButtons(providers)
                    search()
                }
            }.also { providers.addView(it, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = AppUi.dp(this@CoverSearchActivity, 5) }) }
        }
        page.addView(providers)
        updateProviderButtons(providers)
        val row = LinearLayout(this)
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
        grid = GridView(this).apply {
            numColumns = GridView.AUTO_FIT
            columnWidth = AppUi.dp(this@CoverSearchActivity, 125)
            horizontalSpacing = AppUi.dp(this@CoverSearchActivity, 8)
            verticalSpacing = AppUi.dp(this@CoverSearchActivity, 8)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            selector = getDrawable(R.drawable.ui_action_bg)
            isFocusable = true
            onItemClickListener = android.widget.AdapterView.OnItemClickListener { _, _, position, _ ->
                results.getOrNull(position)?.let { art ->
                    setResult(Activity.RESULT_OK, Intent().putExtra("cover", art.url))
                    finish()
                }
            }
        }
        page.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(page)
        search()
    }

    private fun updateProviderButtons(row: LinearLayout) {
        for (i in 0 until row.childCount) {
            val button = row.getChildAt(i)
            button.isSelected = CoverProviders.Provider.entries[i] == provider
        }
    }

    private fun search() {
        val text = query.text.toString().trim()
        val source = provider
        val request = ++generation
        results = emptyList()
        grid.adapter = ArtAdapter()
        status.text = if (text.isEmpty()) "Informe o nome do jogo." else "Buscando em ${source.label}…"
        if (text.isEmpty()) return
        lifecycleScope.launch {
            val found = withContext(Dispatchers.IO) {
                runCatching { CoverProviders.search(applicationContext, source, system, text) }
            }
            if (request != generation || isFinishing || isDestroyed) return@launch
            results = found.getOrDefault(emptyList())
            status.text = when {
                found.isFailure -> "Não foi possível consultar o catálogo. Verifique a conexão e tente novamente."
                results.isEmpty() -> "Nenhuma capa encontrada. Tente outro nome."
            source == CoverProviders.Provider.HACKS ->
                    "${results.size} imagens de hacks e matérias · confira antes de escolher"
                results.any { it.source.contains("jogo-base") } ->
                    "${results.size} opções · inclui sugestões do jogo-base"
                else -> "${results.size} opções · selecione uma capa"
            }
            grid.adapter = ArtAdapter()
        }
    }

    private inner class ArtAdapter : BaseAdapter() {
        override fun getCount() = results.size
        override fun getItem(position: Int) = results[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val art = getItem(position)
            val card = LinearLayout(this@CoverSearchActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(AppUi.dp(context, 6), AppUi.dp(context, 6), AppUi.dp(context, 6), AppUi.dp(context, 6))
            }
            val image = ImageView(this@CoverSearchActivity).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "${art.title}, ${art.source}"
            }
            card.addView(image, LinearLayout.LayoutParams(-1, AppUi.dp(this@CoverSearchActivity, 120)))
            card.addView(AppUi.text(this@CoverSearchActivity, art.title, 13).apply {
                maxLines = 3
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            card.addView(AppUi.text(this@CoverSearchActivity, art.source, 12, AppUi.MUTED).apply { maxLines = 2 })
            cache.get(art.url)?.let { image.setImageBitmap(it); return card }
            workers.execute {
                val bitmap = runCatching {
                    val bytes = CoverProviders.bytes(art.url, 5 * 1024 * 1024)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    require(bounds.outWidth > 0 && bounds.outHeight > 0)
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 320) sample *= 2
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                }.getOrNull()
                if (bitmap != null) {
                    cache.put(art.url, bitmap)
                    main.post { if (!isDestroyed) image.setImageBitmap(bitmap) }
                }
            }
            return card
        }
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_DPAD_CENTER
            KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BACK
            else -> return super.dispatchKeyEvent(event)
        }
        return super.dispatchKeyEvent(KeyEvent(event.action, code))
    }

    override fun onDestroy() {
        generation++
        workers.shutdownNow()
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        fun intent(context: Context, system: String, title: String) =
            Intent(context, CoverSearchActivity::class.java).putExtra("system", system).putExtra("query", title)
    }
}
