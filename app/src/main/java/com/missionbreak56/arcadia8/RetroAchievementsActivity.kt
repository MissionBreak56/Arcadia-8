package com.missionbreak56.arcadia8

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.swordfish.libretrodroid.LibretroDroid

class RetroAchievementsActivity : ComponentActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var username: EditText
    private lateinit var password: EditText
    private lateinit var status: TextView
    private lateinit var account: TextView
    private lateinit var login: Button
    private var savedToken = ""
    private val refresh = object : Runnable {
        override fun run() {
            updateStatus()
            handler.postDelayed(this, 900)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(13, 16, 23)
        window.navigationBarColor = Color.rgb(13, 16, 23)
        buildUi()
        val session = RetroAchievementsStore.load(this)
        if (session != null) {
            username.setText(session.username)
            password.hint = getString(R.string.ra_token_saved_hint)
            login.text = getString(R.string.ra_reconnect)
            runCatching { LibretroDroid.raLogin(session.username, session.token, true) }
                .onFailure { status.text = getString(R.string.ra_start_error, it.message.orEmpty()) }
        }
        handler.post(refresh)
    }

    private fun buildUi() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(40), dp(28), dp(40), dp(24))
            setBackgroundColor(Color.rgb(13, 16, 23))
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        content.addView(label("RETROACHIEVEMENTS", 13, 0xFF7DD3FC.toInt(), true))
        content.addView(label("Conquistas nos seus jogos", 30, Color.WHITE, true), margin(0, 4, 0, 8))
        content.addView(label("Conecte sua conta para carregar os conjuntos oficiais de conquistas. A senha é usada somente durante o login; o token retornado é armazenado criptografado no Android Keystore.", 15, 0xFFB8C0CC.toInt(), false), margin(0, 0, 0, 18))

        username = EditText(this).apply {
            hint = "Nome de usuário"
            isSingleLine = true
            setTextColor(Color.WHITE)
            setHintTextColor(0xFF8892A2.toInt())
            setPadding(dp(16), dp(10), dp(16), dp(10))
            setBackgroundColor(0xFF252B36.toInt())
        }
        content.addView(username, matchWidth(dp(52)))
        password = EditText(this).apply {
            hint = "Senha da conta"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            isSingleLine = true
            setTextColor(Color.WHITE)
            setHintTextColor(0xFF8892A2.toInt())
            setPadding(dp(16), dp(10), dp(16), dp(10))
            setBackgroundColor(0xFF252B36.toInt())
        }
        content.addView(password, margin(0, 10, 0, 0).also { it.width = -1; it.height = dp(52) })

        login = button("Entrar no RetroAchievements") {
            val user = username.text.toString().trim()
            val secret = password.text.toString()
            if (user.isBlank() || secret.isBlank()) {
                Toast.makeText(this, R.string.ra_enter_credentials, Toast.LENGTH_SHORT).show()
                return@button
            }
            status.text = getString(R.string.ra_connecting)
            runCatching { LibretroDroid.raLogin(user, secret, false) }
                .onFailure { status.text = getString(R.string.ra_login_start_error, it.message.orEmpty()) }
            password.text?.clear()
            password.hint = getString(R.string.ra_waiting_auth)
        }
        content.addView(login, margin(0, 14, 0, 0).also { it.width = -1; it.height = dp(52) })
        content.addView(button("Desconectar e apagar token salvo") {
            runCatching { LibretroDroid.raLogout() }
            RetroAchievementsStore.clear(this)
            password.hint = getString(R.string.ra_password_hint)
            login.text = getString(R.string.ra_login)
            account.text = getString(R.string.ra_no_account)
            status.text = getString(R.string.ra_disconnected)
        }, margin(0, 8, 0, 0).also { it.width = -1; it.height = dp(48) })

        account = label("Nenhuma conta conectada", 18, Color.WHITE, true)
        content.addView(account, margin(0, 24, 0, 0))
        status = label("O modo Casual está ativo. Hardcore permanece desativado para preservar os salvamentos do Arcadia 8.", 14, 0xFFB8C0CC.toInt(), false)
        content.addView(status, margin(0, 8, 0, 0))
        content.addView(label("O reconhecimento do jogo e a lista de conquistas são carregados quando uma ROM compatível é iniciada.", 13, 0xFF8993A3.toInt(), false), margin(0, 16, 0, 0))
        scroll.addView(content)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(button("Voltar") { finish() }, margin(0, 12, 0, 0).also { it.width = dp(180); it.height = dp(48) })
        setContentView(page)
    }

    private fun updateStatus() {
        val parts = runCatching { LibretroDroid.raGetStatus().split('\n') }.getOrNull() ?: return
        val state = parts.getOrNull(0).orEmpty()
        val user = parts.getOrNull(1).orEmpty()
        val token = parts.getOrNull(2).orEmpty()
        val game = parts.getOrNull(3).orEmpty()
        val unlocked = parts.getOrNull(4).orEmpty()
        val total = parts.getOrNull(5).orEmpty()
        val event = parts.getOrNull(6).orEmpty()
        if (state == "Conectado" && user.isNotBlank() && token.isNotBlank()) {
            if (token != savedToken) {
                runCatching { RetroAchievementsStore.save(this, username.text.toString().ifBlank { user }, token) }
                savedToken = token
            }
            password.hint = getString(R.string.ra_token_protected_hint)
            login.text = getString(R.string.ra_connected)
        }
        account.text = if (user.isNotBlank()) getString(R.string.ra_account_name, user) else getString(R.string.ra_no_account)
        status.text = buildString {
            append(state.ifBlank { "Desconectado" })
            if (game.isNotBlank()) append("\nJogo: $game")
            if (total.isNotBlank() && total != "0") append("\nConquistas: $unlocked / $total")
            if (event.isNotBlank()) append("\n$event")
        }
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        this.text = text
        textSize = size.toFloat()
        setTextColor(color)
        typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD) else Typeface.create("sans-serif", Typeface.NORMAL)
        gravity = Gravity.CENTER
        setLineSpacing(dp(3).toFloat(), 1f)
    }

    private fun button(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text
        isAllCaps = false
        textSize = 15f
        setOnClickListener { action() }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun matchWidth(height: Int) = LinearLayout.LayoutParams(-1, height)
    private fun margin(left: Int, top: Int, right: Int, bottom: Int) = LinearLayout.LayoutParams(-2, -2).apply {
        setMargins(dp(left), dp(top), dp(right), dp(bottom))
    }

    override fun onResume() { super.onResume(); handler.post(refresh) }
    override fun onPause() { handler.removeCallbacks(refresh); super.onPause() }
    override fun onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy() }
}
