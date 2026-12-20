package com.example.nodepay

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.nodepay.databinding.ActivityLoginBinding

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var prefsHelper: PrefsHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefsHelper = PrefsHelper(this)

        // если галочка запомнить меня была включена сразу пускаем внутрь
        if (prefsHelper.isRemembered() && prefsHelper.getCurrentUserEmail().isNotEmpty()) {
            openMainScreen()
            return
        }

        binding.btnLogin.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val pass = binding.etPassword.text.toString().trim()

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                binding.etEmail.error = "Введите корректный Email"
                return@setOnClickListener
            }
            if (pass.length < 6) {
                binding.etPassword.error = "Минимум 6 символов"
                return@setOnClickListener
            }

            val name = prefsHelper.loginUser(email, pass)
            if (name != null) {
                prefsHelper.saveSession(email, name, binding.cbRemember.isChecked)
                Toast.makeText(this, "Добро пожаловать, $name!", Toast.LENGTH_SHORT).show()
                openMainScreen()
            } else {
                Toast.makeText(this, "Неверный Email или пароль", Toast.LENGTH_SHORT).show()
            }
        }

        binding.tvRegister.setOnClickListener {
            val intent = Intent(this, RegisterActivity::class.java)
            startActivity(intent)
        }

        binding.tvForgot.setOnClickListener {
            showRecoveryDialog()
        }
    }

    private fun showRecoveryDialog() {
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.setBackgroundColor(Color.WHITE)
        layout.setPadding(50, 30, 50, 10)

        val etEmail = EditText(this)
        etEmail.hint = "Ваш Email"
        etEmail.setTextColor(Color.BLACK)
        etEmail.setHintTextColor(Color.DKGRAY)
        etEmail.inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS

        val etSecret = EditText(this)
        etSecret.hint = "Секретное слово"
        etSecret.setTextColor(Color.BLACK)
        etSecret.setHintTextColor(Color.DKGRAY)

        val etNewPass = EditText(this)
        etNewPass.hint = "Новый пароль (от 6 символов)"
        etNewPass.setTextColor(Color.BLACK)
        etNewPass.setHintTextColor(Color.DKGRAY)
        etNewPass.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD

        layout.addView(etEmail)
        layout.addView(etSecret)
        layout.addView(etNewPass)

        AlertDialog.Builder(this)
            .setTitle("Восстановление пароля")
            .setView(layout)
            .setPositiveButton("Сбросить") { _, _ ->
                val email = etEmail.text.toString().trim()
                val secret = etSecret.text.toString().trim()
                val newPass = etNewPass.text.toString().trim()

                if (email.isEmpty() || secret.isEmpty()) {
                    Toast.makeText(this, "Заполните все поля", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (newPass.length < 6) {
                    Toast.makeText(this, "Новый пароль минимум 6 символов", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val ok = prefsHelper.resetPassword(email, secret, newPass)
                if (ok) {
                    Toast.makeText(this, "Пароль успешно изменен!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Неверный Email или секретное слово", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun openMainScreen() {
        val intent = Intent(this, MainActivity::class.java)
        startActivity(intent)
        finish()
    }
}