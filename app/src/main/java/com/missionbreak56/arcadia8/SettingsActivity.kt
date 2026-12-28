package com.missionbreak56.arcadia8

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Central access to library options, usable with a TV remote or gamepad. */
class SettingsActivity : ComponentActivity() {
    private lateinit var metadataSummary: TextView
    private var scanning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = AppUi.page(this)
        page.addView(AppUi.header(this, getString(R.string.settings_title)) { finish() })
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        val scroll = ScrollView(this).apply { addView(list) }
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        addRow(list, "Controles", "Configure os botões de cada console.") {
            startActivity(Intent(this, ControllerSettingsActivity::class.java))
        }
        addRow(list, "Backup de saves", "Exporte ou restaure seus salvamentos.") {
            startActivity(Intent(this, SaveBackupActivity::class.java))
        }
        val metadataRow = addRow(list, "Buscar capas e dados", "Atualize as informações dos jogos pela internet.") { scanMetadata() }
        metadataSummary = metadataRow.getChildAt(1) as TextView
        addRow(list, "RetroAchievements", "Conecte sua conta e consulte a sessão.") {
            startActivity(Intent(this, RetroAchievementsActivity::class.java))
        }
        setContentView(page)
        list.getChildAt(0).requestFocus()
    }

    private fun addRow(list: LinearLayout, title: String, description: String, action: () -> Unit): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setBackgroundResource(R.drawable.tv_button_bg)
            isFocusable = true
            isClickable = true
            addView(TextView(this@SettingsActivity).apply {
                text = title
                AppUi.typography(this, 600)
                textSize = 19f
                setTextColor(0xffffffff.toInt())
            })
            addView(TextView(this@SettingsActivity).apply {
                text = description
                AppUi.typography(this, 400)
                textSize = 14f
                setTextColor(0xffc4cbd5.toInt())
            })
            setOnFocusChangeListener { _, focused ->
                (getChildAt(0) as TextView).setTextColor(if (focused) 0xff111111.toInt() else 0xffffffff.toInt())
                (getChildAt(1) as TextView).setTextColor(if (focused) 0xff343434.toInt() else 0xffc4cbd5.toInt())
            }
            setOnClickListener { action() }
        }
        list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        return row
    }

    private fun scanMetadata() {
        if (scanning) return
        scanning = true
        metadataSummary.text = "Preparando biblioteca…"
        lifecycleScope.launch {
            try {
                val canRead = checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
                val games = withContext(Dispatchers.IO) { Library.load(applicationContext, canRead) }
                var updated = 0
                for ((index, game) in games.withIndex()) {
                    metadataSummary.text = "Buscando " + (index + 1) + " de " + games.size + "…"
                    if (withContext(Dispatchers.IO) {
                            runCatching { MetadataScraper.refresh(applicationContext, game, force = true) }.getOrDefault(false)
                        }) updated++
                }
                metadataSummary.text = if (games.isEmpty()) "Nenhum jogo na biblioteca."
                    else "Pesquisa concluída · $updated de " + games.size + " jogos atualizados."
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                metadataSummary.text = "Não foi possível concluir a pesquisa."
            } finally {
                scanning = false
            }
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
