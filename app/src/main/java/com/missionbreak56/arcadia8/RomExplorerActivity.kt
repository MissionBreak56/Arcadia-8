package com.missionbreak56.arcadia8

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.LinkedHashSet
import java.util.zip.ZipInputStream

/** TV-friendly ROM browser with batch import and remote Back navigation. */
class RomExplorerActivity : ComponentActivity() {
    private lateinit var content: LinearLayout
    private lateinit var location: TextView
    private var current = Environment.getExternalStorageDirectory()
    private val selected = LinkedHashSet<File>()
    private var duplicatesSkipped = 0
    private var importing = false
    private val storageRoot by lazy { Environment.getExternalStorageDirectory().canonicalFile }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val parent = current.parentFile
                if (parent != null && current.canonicalFile != storageRoot) {
                    selected.clear()
                    navigate(parent)
                } else {
                    finish()
                }
            }
        })

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(42), dp(26), dp(42), dp(24))
            setBackgroundColor(Color.rgb(9, 11, 15))
        }
        root.addView(TextView(this).apply {
            text = getString(R.string.rom_explorer_title); setTextColor(Color.WHITE)
            textSize = 27f; typeface = Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(-1, -2))
        location = TextView(this).apply {
            setTextColor(0xFF9DA8B8.toInt()); textSize = 14f
            setPadding(0, dp(8), 0, dp(12))
        }
        root.addView(location)

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(action("Selecionar todos") { selectAll() })
        actions.addView(action("Limpar seleção") { selected.clear(); render() })
        actions.addView(action("Importar selecionados") { importSelected() })
        actions.addView(action("Início") { selected.clear(); navigate(storageRoot) })
        actions.addView(action("Downloads") { selected.clear(); navigate(File(storageRoot, "Download")) })
        actions.addView(action("Atualizar") { render() })
        actions.addView(action("Fechar") { finish() })
        root.addView(actions)

        val scroll = ScrollView(this).apply { isFillViewport = true; clipToPadding = false }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(20))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        render()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun render() {
        location.text = current.absolutePath
        content.removeAllViews()
        current.parentFile?.takeIf { current.canonicalFile != storageRoot }?.let { parent ->
            content.addView(entry("↰  Pasta anterior", "Voltar um nível") { selected.clear(); navigate(parent) })
        }
        val children = current.listFiles()
            ?.filter { !it.name.startsWith(".") && (it.isDirectory || isRom(it) || isZip(it)) }
            ?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
        if (children.isNullOrEmpty()) {
            content.addView(TextView(this).apply {
                text = getString(R.string.rom_explorer_empty)
                setTextColor(0xFF9DA8B8.toInt()); textSize = 17f
                setPadding(dp(12), dp(22), dp(12), dp(22))
            })
            return
        }
        children.forEach { file ->
            val folder = file.isDirectory
            val selectable = !folder
            val isSelected = selected.contains(file)
            val icon = when {
                folder -> "📁"
                isZip(file) -> "🗜"
                else -> "🎮"
            }
            val subtitle = when {
                folder -> "Pasta · abrir"
                isZip(file) -> "ZIP · selecionar para extrair ROMs compatíveis"
                else -> systemLabel(file) + " - " + formatSize(file.length()) + if (isAlreadyImported(file)) " - DUPLICADA: ja importada" else " - selecionar para importar"
            }
            val prefix = if (selectable && isSelected) "☑  " else if (selectable) "☐  " else ""
            content.addView(entry("$icon  $prefix${file.name}", subtitle, isSelected) {
                if (folder) {
                    selected.clear()
                    navigate(file)
                } else {
                    if (!selected.add(file)) selected.remove(file)
                    render()
                }
            })
        }
    }

    private fun entry(title: String, subtitle: String, selected: Boolean = false, click: () -> Unit): View {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(10))
            background = panel(false, selected)
            isFocusable = true; isClickable = true
            minimumHeight = dp(68)
            setOnFocusChangeListener { v, focused ->
                v.background = panel(focused, selected)
                v.scaleX = if (focused) 1.025f else 1f
                v.scaleY = if (focused) 1.025f else 1f
            }
            setOnClickListener { click() }
        }
        wrap.addView(TextView(this).apply {
            text = title; setTextColor(Color.WHITE); textSize = 17f
            typeface = Typeface.DEFAULT_BOLD; maxLines = 1
        })
        wrap.addView(TextView(this).apply {
            text = subtitle; setTextColor(0xFFADB7C5.toInt()); textSize = 12f
            maxLines = 1
        })
        wrap.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
        return wrap
    }

    private fun action(label: String, click: () -> Unit): Button = Button(this).apply {
        text = label; isAllCaps = false; textSize = 13f
        setTextColor(Color.WHITE); background = panel(false)
        isFocusable = true; isClickable = true
        minHeight = dp(48); minimumWidth = dp(112)
        setPadding(dp(10), 0, dp(10), 0)
        setOnFocusChangeListener { v, focused ->
            v.background = panel(focused)
            v.scaleX = if (focused) 1.04f else 1f
            v.scaleY = if (focused) 1.04f else 1f
        }
        setOnClickListener { click() }
        layoutParams = LinearLayout.LayoutParams(-2, dp(50)).apply { marginEnd = dp(8) }
    }

    private fun panel(focused: Boolean, selected: Boolean = false) = GradientDrawable().apply {
        cornerRadius = dp(12).toFloat()
        when {
            focused -> { setColor(0xFF526780.toInt()); setStroke(dp(2), Color.WHITE) }
            selected -> { setColor(0xFF263D35.toInt()); setStroke(dp(2), 0xFF69C99B.toInt()) }
            else -> { setColor(0xFF202833.toInt()); setStroke(dp(1), 0xFF465365.toInt()) }
        }
    }

    private fun isWithinStorageRoot(directory: File): Boolean = runCatching {
        val rootPath = storageRoot.canonicalPath
        val targetPath = directory.canonicalPath
        targetPath == rootPath || targetPath.startsWith(rootPath + File.separator)
    }.getOrDefault(false)

    private fun navigate(dir: File) {
        if (!isWithinStorageRoot(dir) || !dir.isDirectory || !dir.canRead()) {
            Toast.makeText(this, "Não foi possível abrir esta pasta.", Toast.LENGTH_SHORT).show()
            return
        }
        current = dir.canonicalFile
        render()
    }

    private fun selectAll() {
        current.listFiles()?.filter { it.isFile && (isRom(it) || isZip(it)) }?.forEach { selected.add(it) }
        render()
    }

    private fun importSelected() {
        if (importing) return
        if (selected.isEmpty()) {
            Toast.makeText(this, "Selecione uma ou mais ROMs ou arquivos ZIP.", Toast.LENGTH_SHORT).show()
            return
        }
        importing = true
        duplicatesSkipped = 0
        val files = selected.toList()
        Toast.makeText(this, "Importação iniciada. Aguarde...", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                var imported = 0
                var failed = 0
                for (file in files) {
                    try {
                        if (!file.exists() || !file.isFile) throw IllegalArgumentException("Arquivo indisponível")
                        if (isZip(file)) {
                            val (count, hadFailure) = extractZip(file)
                            imported += count
                            if (hadFailure) failed++
                        } else if (importRomFile(file)) {
                            imported++
                        }
                    } catch (_: Exception) {
                        failed++
                    }
                }
                Triple(imported, failed, duplicatesSkipped)
            }
            importing = false
            selected.clear()
            val (imported, failed, duplicates) = result
            if (imported > 0) setResult(Activity.RESULT_OK)
            Toast.makeText(this@RomExplorerActivity,
                "Importadas: " + imported + " | Duplicadas ignoradas: " + duplicates + " | Falhas: " + failed,
                Toast.LENGTH_LONG).show()
            if (imported > 0) finish() else render()
        }
    }

    private fun importRomFile(source: File): Boolean {
        val system = ConsoleSystem.fromFileName(source.name) ?: throw IllegalArgumentException("Formato nao suportado")
        if (source.length() <= 16 || source.length() > 64L * 1024 * 1024) throw IllegalArgumentException("Tamanho de ROM invalido")
        val folder = Paths.importedRoms(this)
        val sourceLength = source.length()
        val sourceModified = source.lastModified()
        val digest = sha256(source)
        val duplicate = folder.listFiles()?.any { it.isFile && ConsoleSystem.fromFileName(it.name) == system && it.length() == sourceLength && runCatching { sha256(it) == digest }.getOrDefault(false) } == true
        if (duplicate) { duplicatesSkipped++; return false }
        val target = uniqueTarget(folder, source.name, system.romExtension)
        val temporary = File(folder, "." + target.name + "." + System.nanoTime() + ".tmp")
        try {
            source.inputStream().buffered().use { input ->
                temporary.outputStream().buffered().use { output -> input.copyTo(output) }
            }
            if (source.length() != sourceLength || source.lastModified() != sourceModified ||
                temporary.length() != sourceLength || temporary.length() <= 16 ||
                temporary.length() > 64L * 1024 * 1024 || sha256(temporary) != digest) {
                throw IllegalArgumentException("O arquivo foi alterado ou copiado incorretamente")
            }
            if (!temporary.renameTo(target)) throw IllegalStateException("Não foi possível concluir a importação")
            return true
        } finally {
            temporary.delete()
        }
    }

    private fun sha256(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(32768)
            while (true) { val count = input.read(buffer); if (count < 0) break; digest.update(buffer, 0, count) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
    private fun isAlreadyImported(file: File): Boolean {
        val system = ConsoleSystem.fromFileName(file.name) ?: return false
        val digest = runCatching { sha256(file) }.getOrNull() ?: return false
        return Paths.importedRoms(this).listFiles()?.any { other ->
            other.isFile && ConsoleSystem.fromFileName(other.name) == system &&
                other.length() == file.length() && runCatching { sha256(other) == digest }.getOrDefault(false)
        } == true
    }
    private fun extractZip(archive: File): Pair<Int, Boolean> {
        var imported = 0
        var totalBytes = 0L
        var hadFailure = false
        val destination = Paths.importedRoms(this)
        try {
            ZipInputStream(archive.inputStream().buffered()).use { zip ->
                var entries = 0
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries++
                    if (entries > 100) throw IllegalArgumentException("ZIP contém arquivos demais")
                    if (!entry.isDirectory) {
                        val safeName = entry.name.replace('\\', '/').substringAfterLast('/').trim()
                        val system = ConsoleSystem.fromFileName(safeName)
                        val shouldImport = system != null && safeName.isNotBlank() && safeName != "." && safeName != ".."
                        val target = if (shouldImport) uniqueTarget(destination, safeName, system!!.romExtension) else null
                        val temporary = target?.let { File(destination, "." + it.name + "." + System.nanoTime() + ".tmp") }
                        var fileBytes = 0L
                        try {
                            val output = temporary?.outputStream()?.buffered()
                            try {
                                val buffer = ByteArray(16 * 1024)
                                while (true) {
                                    val count = zip.read(buffer)
                                    if (count < 0) break
                                    fileBytes += count
                                    totalBytes += count
                                    if (fileBytes > 64L * 1024 * 1024 || totalBytes > 128L * 1024 * 1024) {
                                        throw IllegalArgumentException("ZIP excede o limite de extração")
                                    }
                                    output?.write(buffer, 0, count)
                                }
                            } finally {
                                output?.close()
                            }
                            if (temporary != null && target != null) {
                                if (fileBytes <= 16L) {
                                    temporary.delete()
                                } else {
                                    val selectedSystem = system!!
                                    val digest = sha256(temporary)
                                    val duplicate = destination.listFiles()?.any { other ->
                                        other != temporary && other.isFile &&
                                            ConsoleSystem.fromFileName(other.name) == selectedSystem &&
                                            other.length() == temporary.length() &&
                                            runCatching { sha256(other) == digest }.getOrDefault(false)
                                    } == true
                                    if (duplicate) {
                                        temporary.delete()
                                        duplicatesSkipped++
                                    } else {
                                        if (!temporary.renameTo(target)) throw IllegalStateException("Não foi possível concluir a extração")
                                        imported++
                                    }
                                }
                            }
                        } finally {
                            temporary?.delete()
                        }
                    }
                    zip.closeEntry()
                }
            }
        } catch (_: Exception) {
            // Preserve the count of entries committed before a corrupt or oversized ZIP entry.
            hadFailure = true
        }
        return imported to hadFailure
    }

    private fun uniqueTarget(directory: File, originalName: String, extension: String): File {
        val base = File(originalName).nameWithoutExtension
            .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
            .trim().ifBlank { "rom" }
        var target = File(directory, base + "." + extension)
        var suffix = 1
        while (target.exists()) {
            target = File(directory, base + "_" + System.currentTimeMillis() + "_" + suffix++ + "." + extension)
        }
        return target
    }

    private fun isZip(file: File) = file.isFile && file.extension.equals("zip", true)
    private fun isRom(file: File) = ConsoleSystem.fromFileName(file.name) != null
    private fun systemLabel(file: File) = when (ConsoleSystem.fromFileName(file.name)) {
        ConsoleSystem.NES -> "NES"
        ConsoleSystem.GBA -> "Game Boy Advance"
        ConsoleSystem.SNES -> "Super Nintendo"
        else -> "ROM"
    }
    private fun formatSize(size: Long): String =
        if (size >= 1024 * 1024) "%.1f MB".format(size / 1048576.0) else "${size / 1024} KB"
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
