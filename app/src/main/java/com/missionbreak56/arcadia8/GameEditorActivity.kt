package com.missionbreak56.arcadia8

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Environment
import android.view.KeyEvent
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

/** Remote-friendly editor. Text entry uses the Android input method. */
class GameEditorActivity : ComponentActivity() {
    private lateinit var key: String
    private lateinit var initial: JSONObject
    private lateinit var edits: JSONObject
    private val fields = linkedMapOf<String, Button>()
    private val values = linkedMapOf<String, String>()
    private var cover = ""
    private var image: ByteArray? = null
    private var restoreCover = false
    private lateinit var preview: ImageView
    private var previewGeneration = 0
    private val synopsisSearch = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val selected = result.data?.getStringExtra("synopsis")
        if (result.resultCode == RESULT_OK && !selected.isNullOrBlank()) {
            values["description"] = selected
            fields["description"]?.text = selected
            Toast.makeText(this, "Sinopse selecionada.", Toast.LENGTH_SHORT).show()
        }
    }
    private val coverSearch = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val selected = result.data?.getStringExtra("cover")
        if (result.resultCode == RESULT_OK && selected?.startsWith("https://") == true) {
            cover = selected
            image = null
            restoreCover = false
            updatePreview(selected)
            Toast.makeText(this, "Capa selecionada.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        key = intent.getStringExtra("key").orEmpty()
        if (!GameEdits.validKey(key)) { finish(); return }
        initial = runCatching { JSONObject(intent.getStringExtra("data").orEmpty()) }.getOrDefault(JSONObject())
        edits = runCatching { JSONObject(GameEdits.dataFile(this, key).readText()) }.getOrDefault(JSONObject())
        labels.forEach { (name, _) -> values[name] = initial.optString(name) }
        cover = initial.optString("cover")
        val page = AppUi.page(this)
        page.addView(AppUi.header(this, "Editar jogo") { leave() })
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, AppUi.dp(this@GameEditorActivity, 12), 0, AppUi.dp(this@GameEditorActivity, 12))
        }
        val scroll = ScrollView(this).apply { isFillViewport = false; addView(body) }
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val top = LinearLayout(this).apply { gravity = Gravity.TOP }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val frame = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(0xff202833.toInt())
                cornerRadius = AppUi.dp(this@GameEditorActivity, 14).toFloat()
                setStroke(AppUi.dp(this@GameEditorActivity, 1), 0xff586779.toInt())
            }
            clipToOutline = true
            addView(AppUi.text(this@GameEditorActivity, "CAPA", 16, AppUi.MUTED),
                FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        }
        preview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Prévia da capa"
        }
        frame.addView(preview, FrameLayout.LayoutParams(-1, -1))
        left.addView(frame, LinearLayout.LayoutParams(-1, AppUi.dp(this, 140)))
        left.addView(button("Alterar capa") { chooseCover() })
        top.addView(left, LinearLayout.LayoutParams(AppUi.dp(this, 170), -2).apply {
            marginEnd = AppUi.dp(this@GameEditorActivity, 18)
        })
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listOf("title", "year", "author", "genre").forEach { name ->
            addField(right, name, labels.getValue(name))
        }
        top.addView(right, LinearLayout.LayoutParams(0, -2, 1f))
        body.addView(top)
        addField(body, "description", labels.getValue("description"))
        body.addView(button("Buscar sinopses") {
            synopsisSearch.launch(SynopsisSearchActivity.intent(this, values["title"].orEmpty()))
        })
        updatePreview(cover)
        val actions = LinearLayout(this).apply { gravity = Gravity.END }
        actions.addView(button("Restaurar dados automáticos") {
            AlertDialog.Builder(this).setTitle("Restaurar dados automáticos?")
                .setMessage("As personalizações deste jogo serão apagadas.")
                .setNegativeButton("Cancelar", null).setPositiveButton("Restaurar") { _, _ ->
                    GameEdits.clear(this, key)
                    finish()
                }.show().also { AppUi.remote(it) }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = AppUi.dp(this@GameEditorActivity, 6) })
        actions.addView(button("Salvar alterações") { save() }, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(actions)
        setContentView(page)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = leave()
        })
    }

    private fun addField(parent: LinearLayout, name: String, label: String) {
        parent.addView(AppUi.text(this, label, 16, AppUi.MUTED))
        val field = button(values[name].orEmpty().ifBlank { "Editar $label" }) {
            editText(label, values[name].orEmpty(), name == "description") { value ->
                values[name] = value
                fields[name]?.text = value.ifBlank { "Editar $label" }
            }
        }.apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            maxLines = if (name == "description") 3 else 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            if (name == "description") minHeight = AppUi.dp(this@GameEditorActivity, 68)
        }
        fields[name] = field
        parent.addView(field, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = AppUi.dp(this@GameEditorActivity, 5) })
    }

    private fun updatePreview(url: String) {
        val generation = ++previewGeneration
        preview.setImageDrawable(null)
        if (url.startsWith("custom:")) {
            preview.setImageBitmap(BitmapFactory.decodeFile(GameEdits.imageFile(this, key).path))
        } else if (url.startsWith("https://")) lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = CoverProviders.bytes(url, 5 * 1024 * 1024)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 512) sample *= 2
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                }.getOrNull()
            }
            if (generation == previewGeneration && bitmap != null) preview.setImageBitmap(bitmap)
        }
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        AppUi.button(this)
        setOnClickListener { action() }
    }

    private fun editText(label: String, value: String, multiline: Boolean, done: (String) -> Unit) {
        val input = EditText(this).apply {
            setText(value)
            setSelection(text.length)
            if (!multiline) setSingleLine()
            filters = arrayOf(android.text.InputFilter.LengthFilter(if (multiline) 4000 else if (label.contains("HTTPS")) 2048 else 160))
        }
        AlertDialog.Builder(this).setTitle(label).setView(input)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Confirmar") { _, _ -> done(input.text.toString().trim()) }.show().also { AppUi.remote(it) }
        input.requestFocus()
    }

    private fun chooseCover() {
        AlertDialog.Builder(this).setTitle("Alterar capa")
            .setItems(arrayOf("Pesquisar capas", "Escolher imagem local", "Usar endereço HTTPS", "Restaurar capa automática")) { _, index ->
                if (index == 0) coverSearch.launch(CoverSearchActivity.intent(this, key.substringBefore('_'), values["title"].orEmpty()))
                else if (index == 1) browse(Environment.getExternalStorageDirectory())
                else if (index == 2) editText("Endereço HTTPS da capa", if (cover.startsWith("https://")) cover else "", false) { url ->
                    if (url.startsWith("https://")) { cover = url; image = null; restoreCover = false; updatePreview(url) }
                    else Toast.makeText(this, "Informe um endereço HTTPS válido.", Toast.LENGTH_SHORT).show()
                }
                else {
                    restoreCover = true
                    cover = ""
                    image = null
                    updatePreview("")
                }
            }.setNegativeButton("Cancelar", null).show().also { AppUi.remote(it) }
    }

    @Suppress("DEPRECATION")
    private fun browse(dir: File) {
        val root = Environment.getExternalStorageDirectory().canonicalFile
        val current = runCatching { dir.canonicalFile }.getOrNull() ?: return
        if (current != root && !current.path.startsWith(root.path + File.separator)) return
        val entries = current.listFiles().orEmpty().filter {
            !it.name.startsWith(".") && (it.isDirectory || it.extension.lowercase() in setOf("png", "jpg", "jpeg", "webp"))
        }.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
        val items = mutableListOf<String>()
        if (current != root) items.add("Pasta anterior")
        items.addAll(entries.map { if (it.isDirectory) "${it.name}  ›" else it.name })
        AlertDialog.Builder(this).setTitle(current.name.ifBlank { "Armazenamento" })
            .setItems(items.toTypedArray()) { _, index ->
                val offset = if (current != root) 1 else 0
                if (offset == 1 && index == 0) browse(current.parentFile ?: root)
                else {
                    val file = entries[index - offset]
                    if (file.isDirectory) browse(file) else selectImage(file)
                }
            }.setNegativeButton("Cancelar", null).show().also { AppUi.remote(it) }
    }

    private fun selectImage(file: File) {
        val result = runCatching {
            require(file.length() in 1..(20L * 1024 * 1024))
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 768) sample *= 2
            val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: error("Imagem inválida")
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
            bitmap.recycle()
            output.toByteArray().also { require(it.size <= 3 * 1024 * 1024) }
        }
        result.onSuccess {
            image = it
            restoreCover = false
            cover = "custom:$key:${System.currentTimeMillis()}"
            preview.setImageBitmap(BitmapFactory.decodeByteArray(it, 0, it.size))
            previewGeneration++
            Toast.makeText(this, "Capa selecionada.", Toast.LENGTH_SHORT).show()
        }.onFailure { Toast.makeText(this, "Não foi possível abrir a imagem.", Toast.LENGTH_SHORT).show() }
    }

    private fun save() {
        if (values["title"].isNullOrBlank()) {
            Toast.makeText(this, "Informe o nome do jogo.", Toast.LENGTH_SHORT).show()
            return
        }
        values.forEach { (name, value) -> if (value != initial.optString(name)) edits.put(name, value) }
        if (restoreCover) edits.remove("cover")
        else if (cover != initial.optString("cover")) edits.put("cover", cover)
        if (edits.length() == 0 || GameEdits.save(this, key, edits, image)) {
            if (restoreCover && edits.length() == 0) GameEdits.clear(this, key)
            else if (restoreCover || !cover.startsWith("custom:")) GameEdits.imageFile(this, key).delete()
            finish()
        } else Toast.makeText(this, "Não foi possível salvar.", Toast.LENGTH_SHORT).show()
    }

    private fun leave() {
        if (values.any { (name, value) -> value != initial.optString(name) } || cover != initial.optString("cover")) {
            AlertDialog.Builder(this).setMessage("Descartar alterações?")
                .setNegativeButton("Continuar editando", null).setPositiveButton("Descartar") { _, _ -> finish() }.show().also { AppUi.remote(it) }
        } else finish()
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val mapped = when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_DPAD_CENTER
            KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BACK
            else -> return super.dispatchKeyEvent(event)
        }
        return super.dispatchKeyEvent(KeyEvent(event.action, mapped))
    }

    companion object {
        private val labels = linkedMapOf("title" to "Nome do jogo", "year" to "Ano de lançamento",
            "author" to "Desenvolvedora", "genre" to "Gênero",
            "description" to "Sinopse")
        fun intent(c: Context, game: Game) = Intent(c, GameEditorActivity::class.java)
            .putExtra("key", game.key).putExtra("data", GameEdits.snapshot(game).toString())
    }
}
