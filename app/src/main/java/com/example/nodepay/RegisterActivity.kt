package com.example.nodepay

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import androidx.appcompat.app.AppCompatActivity
import com.example.nodepay.databinding.ActivityRegisterBinding

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private lateinit var prefs: PrefsHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        UiHelper.setupScreen(this, binding.registerRoot, 24)
        prefs = PrefsHelper(this)

        binding.btnRegister.setOnClickListener { tryRegister() }
        binding.btnGoLogin.setOnClickListener { finish() }
    }

    private fun tryRegister() {
        val name = binding.etName.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()
        val pass = binding.etPassword.text.toString().trim()
        val confirm = binding.etConfirmPassword.text.toString().trim()
        val secret = binding.etSecret.text.toString().trim()

        when {
            name.isEmpty() -> binding.etName.error = "Введите имя"
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> binding.etEmail.error = "Введите корректный Email"
            pass.length < 6 -> binding.etPassword.error = "Минимум 6 символов"
            pass != confirm -> binding.etConfirmPassword.error = "Пароли не совпадают"
            secret.isEmpty() -> binding.etSecret.error = "Введите секретное слово"
            !prefs.registerUser(name, email, pass, secret) -> UiHelper.toast(this, "Такой Email уже зарегистрирован")
            else -> {
                prefs.saveSession(email, name, true)
                UiHelper.toast(this, "Аккаунт создан!")
                val intent = Intent(this, MainActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
        }
    }
}