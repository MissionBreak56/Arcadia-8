package com.missionbreak56.arcadia8

import android.app.AlertDialog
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
        if (uri != null) AlertDialog.Builder(this)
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
            "Exporte ou restaure saves de bateria, estados e miniaturas. Os jogos e a conta ficam de fora.",
            16, AppUi.MUTED).apply { setPadding(0, AppUi.dp(this@SaveBackupActivity, 12), 0, AppUi.dp(this@SaveBackupActivity, 18)) })
        exportButton = Button(this).apply {
            text = "Exportar backup"
            AppUi.button(this)
            setOnClickListener {
                val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                createBackup.launch("Arcadia8-saves-$date.zip")
            }
        }
        restoreButton = Button(this).apply {
            text = "Restaurar backup"
            AppUi.button(this)
            setOnClickListener { openBackup.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }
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

    private fun perform(message: String, restoring: Boolean = false, operation: () -> Int) {
        busy = true
        exportButton.isEnabled = false
        restoreButton.isEnabled = false
        status.text = message
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { operation() } }
            status.text = result.fold(
                onSuccess = { count -> if (restoring) "Restauração concluída · $count arquivos." else "Backup concluído · $count arquivos." },
                onFailure = { "Não foi possível concluir. Verifique o arquivo e o espaço disponível." }
            )
            busy = false
            exportButton.isEnabled = true
            restoreButton.isEnabled = true
        }
    }
}
