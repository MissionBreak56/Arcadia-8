package com.missionbreak56.arcadia8

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SaveBackupActivity : ComponentActivity() {
    private lateinit var status: TextView
    private lateinit var exportButton: Button
    private lateinit var restoreButton: Button
    private var busy = false
    private val createBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) perform("Criando backup…") { SaveBackup.export(applicationContext, uri) }
    }
    private val openBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmRestore(uri)
    }

    private fun confirmRestore(uri: Uri) {
        AlertDialog.Builder(this)
            .setTitle("Restaurar saves?")
            .setMessage("Os saves correspondentes neste aparelho serão substituídos pelos do backup.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Restaurar") { _, _ ->
                perform("Restaurando saves…", restoring = true) { SaveBackup.restore(applicationContext, uri) }
            }.show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = AppUi.page(this)
        layout.addView(AppUi.header(this, "Backup de saves") { if (!busy) finish() })
        layout.addView(AppUi.text(this,
            "Exporte ou restaure saves, estados, miniaturas e personalizações. Os jogos e a conta ficam de fora.",
            16, AppUi.MUTED).apply { setPadding(0, AppUi.dp(this@SaveBackupActivity, 12), 0, AppUi.dp(this@SaveBackupActivity, 18)) })
        exportButton = Button(this).apply {
            text = "Exportar backup"
            AppUi.button(this)
            setOnClickListener {
                if (TvBackupFiles.hasDocumentPicker(this@SaveBackupActivity, Intent.ACTION_CREATE_DOCUMENT)) {
                    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    createBackup.launch("Arcadia8-saves-$date.zip")
                } else {
                    val date = SimpleDateFormat("yyyy-MM-dd-HHmmss-SSS", Locale.US).format(Date())
                    perform("Criando backup…", local = true) {
                        TvBackupFiles.export(applicationContext, "Arcadia8-saves-$date.zip")
                    }
                }
            }
        }
        restoreButton = Button(this).apply {
            text = "Restaurar backup"
            AppUi.button(this)
            setOnClickListener {
                if (TvBackupFiles.hasDocumentPicker(this@SaveBackupActivity, Intent.ACTION_OPEN_DOCUMENT)) {
                    openBackup.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                } else showLocalBackups()
            }
        }
        layout.addView(exportButton)
        layout.addView(restoreButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = AppUi.dp(this@SaveBackupActivity, 8) })
        status = AppUi.text(this, "", 15, AppUi.ACCENT).apply {
            setPadding(0, AppUi.dp(this@SaveBackupActivity, 12), 0, 0)
            accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        layout.addView(status)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!busy) finish()
            }
        })
        setContentView(layout)
        exportButton.requestFocus()
    }

    private fun showLocalBackups() {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { TvBackupFiles.list(applicationContext) } }
            result.onFailure { status.text = "Não foi possível acessar a pasta de backups." }
            result.onSuccess { backups ->
                if (backups.isEmpty()) {
                    status.text = "Nenhum backup encontrado na pasta Arcadia8 de Downloads."
                } else {
                    AlertDialog.Builder(this@SaveBackupActivity)
                        .setTitle("Escolher backup")
                        .setItems(backups.map { it.name }.toTypedArray()) { _, index -> confirmRestore(backups[index].uri) }
                        .setNegativeButton("Cancelar", null).show()
                }
            }
        }
    }

    private fun perform(message: String, restoring: Boolean = false, local: Boolean = false, operation: () -> Int) {
        busy = true
        exportButton.isEnabled = false
        restoreButton.isEnabled = false
        status.text = message
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { operation() } }
            status.text = result.fold(
                onSuccess = { count ->
                    when {
                        restoring -> "Restauração concluída · $count arquivos."
                        local -> "Backup concluído · $count arquivos. Pasta Arcadia8 em Downloads (ou na pasta do app em versões antigas)."
                        else -> "Backup concluído · $count arquivos."
                    }
                },
                onFailure = { "Não foi possível concluir. Verifique o arquivo e o espaço disponível." }
            )
            busy = false
            exportButton.isEnabled = true
            restoreButton.isEnabled = true
        }
    }
}
