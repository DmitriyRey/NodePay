package com.example.nodepay

import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.nodepay.databinding.ActivityRegisterBinding

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private lateinit var prefsHelper: PrefsHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefsHelper = PrefsHelper(this)

        binding.btnRegister.setOnClickListener {
            val name = binding.etName.text.toString().trim()
            val email = binding.etEmail.text.toString().trim()
            val pass = binding.etPassword.text.toString().trim()
            val confirm = binding.etConfirmPassword.text.toString().trim()
            val secret = binding.etSecret.text.toString().trim()

            if (name.length < 2) {
                binding.etName.error = "Введите имя"
                return@setOnClickListener
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                binding.etEmail.error = "Некорректный формат Email"
                return@setOnClickListener
            }
            if (pass.length < 6) {
                binding.etPassword.error = "Минимум 6 символов"
                return@setOnClickListener
            }
            if (pass != confirm) {
                binding.etConfirmPassword.error = "Пароли не совпадают"
                return@setOnClickListener
            }
            if (secret.isEmpty()) {
                binding.etSecret.error = "Укажите секретное слово"
                return@setOnClickListener
            }

            val created = prefsHelper.registerUser(name, email, pass, secret)
            if (created) {
                Toast.makeText(this, "Аккаунт успешно создан!", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                binding.etEmail.error = "Этот Email уже зарегистрирован"
            }
        }

        binding.tvBackToLogin.setOnClickListener {
            finish()
        }
    }
}