package com.example.nodepay

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.example.nodepay.databinding.ActivityLoginBinding
import com.example.nodepay.databinding.DialogRecoverPasswordBinding

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var prefs: PrefsHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        UiHelper.setupScreen(this, binding.loginRoot, 20)
        // убираем системную перекраску, чтобы галочка на чекбоксе была видна
        binding.cbRemember.buttonTintList = null
        prefs = PrefsHelper(this)

        val gotLink = saveKeyFromLink(intent)
        if (prefs.isRemembered() && prefs.getCurrentUserEmail().isNotEmpty()) {
            openMain()
            return
        }
        if (gotLink) {
            UiHelper.toast(this, "Ключ Pro сохранён — войдите, чтобы активировать")
        }

        binding.btnLogin.setOnClickListener { tryLogin() }
        binding.btnGoRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
        binding.tvForgot.setOnClickListener { showRecoveryDialog() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (saveKeyFromLink(intent)) {
            if (prefs.isRemembered() && prefs.getCurrentUserEmail().isNotEmpty()) {
                openMain()
            } else {
                UiHelper.toast(this, "Ключ Pro сохранён — войдите, чтобы активировать")
            }
        }
    }

    // ловим ссылку nodepay://activate?key=NP-PRO-XXXX с сайта
    private fun saveKeyFromLink(intent: Intent?): Boolean {
        if (intent?.action != Intent.ACTION_VIEW) return false
        val uri = intent.data ?: return false
        if (uri.scheme != "nodepay") return false
        val key = uri.getQueryParameter("key")?.trim().orEmpty()
        intent.data = null
        if (key.isNotEmpty()) {
            prefs.savePendingKey(key)
            return true
        }
        return false
    }

    private fun tryLogin() {
        val email = binding.etEmail.text.toString().trim()
        val pass = binding.etPassword.text.toString().trim()

        // скрытый вход для проверки уведомлений
        if (email.equals("admin", true) && pass == "admin") {
            startActivity(Intent(this, AdminTestActivity::class.java))
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = "Введите корректный Email"
            return
        }
        if (pass.length < 6) {
            binding.etPassword.error = "Минимум 6 символов"
            return
        }

        val name = prefs.loginUser(email, pass)
        if (name != null) {
            prefs.saveSession(email, name, binding.cbRemember.isChecked)
            UiHelper.toast(this, "Добро пожаловать, $name!")
            openMain()
        } else {
            UiHelper.toast(this, "Неверный Email или пароль")
        }
    }

    private fun showRecoveryDialog() {
        val db = DialogRecoverPasswordBinding.inflate(LayoutInflater.from(this))
        val typedEmail = binding.etEmail.text.toString().trim()
        if (typedEmail.isNotEmpty() && !typedEmail.equals("admin", true)) {
            db.etRecoverEmail.setText(typedEmail)
        }

        val dialog = UiHelper.showDialog(this, db.root, withKeyboard = true)
        db.btnRecoverCancel.setOnClickListener { dialog.dismiss() }
        db.btnRecoverConfirm.setOnClickListener {
            val email = db.etRecoverEmail.text.toString().trim()
            val secret = db.etRecoverSecret.text.toString().trim()
            val newPass = db.etRecoverNewPassword.text.toString().trim()

            val error = when {
                email.isEmpty() -> "Введите Email"
                !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> "Введите корректный Email"
                secret.isEmpty() -> "Введите секретное слово"
                newPass.length < 6 -> "Новый пароль минимум 6 символов"
                !prefs.resetPassword(email, secret, newPass) -> "Неверный Email или секретное слово"
                else -> null
            }

            if (error != null) {
                db.tvRecoverError.text = error
                db.tvRecoverError.visibility = View.VISIBLE
            } else {
                binding.etEmail.setText(email)
                binding.etPassword.setText(newPass)
                UiHelper.toast(this, "Пароль успешно изменён")
                dialog.dismiss()
            }
        }
    }

    private fun openMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        startActivity(intent)
        finish()
    }
}