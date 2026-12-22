package com.example.nodepay

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.nodepay.databinding.ActivityLoginBinding
import com.example.nodepay.databinding.DialogRecoverPasswordBinding

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var prefsHelper: PrefsHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = true

        // Отключаем системную тонировку, чтобы белая галочка на чёрном квадрате не перекрывалась
        binding.cbRemember.buttonTintList = null

        val basePad = (20 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(binding.loginRoot) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(
                basePad + bars.left,
                basePad + bars.top,
                basePad + bars.right,
                basePad + bars.bottom
            )
            insets
        }

        prefsHelper = PrefsHelper(this)

        if (prefsHelper.isRemembered() && prefsHelper.getCurrentUserEmail().isNotEmpty()) {
            openMainScreen()
            return
        }

        binding.btnLogin.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val pass = binding.etPassword.text.toString().trim()

            // Скрытая панель проверки уведомлений
            if (email.equals("admin", ignoreCase = true) && pass == "admin") {
                startActivity(Intent(this, AdminTestActivity::class.java))
                return@setOnClickListener
            }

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

        binding.btnGoRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        binding.tvForgot.setOnClickListener {
            showRecoveryDialog()
        }
    }

    private fun showRecoveryDialog() {
        val db = DialogRecoverPasswordBinding.inflate(LayoutInflater.from(this))
        val typedEmail = binding.etEmail.text?.toString()?.trim().orEmpty()
        if (typedEmail.isNotEmpty() && !typedEmail.equals("admin", ignoreCase = true)) {
            db.etRecoverEmail.setText(typedEmail)
        }

        val dialog = AlertDialog.Builder(this)
            .setView(db.root)
            .create()

        db.btnRecoverCancel.setOnClickListener { dialog.dismiss() }
        db.btnRecoverConfirm.setOnClickListener {
            val email = db.etRecoverEmail.text.toString().trim()
            val secret = db.etRecoverSecret.text.toString().trim()
            val newPass = db.etRecoverNewPassword.text?.toString()?.trim().orEmpty()

            fun showError(msg: String) {
                db.tvRecoverError.text = msg
                db.tvRecoverError.visibility = View.VISIBLE
            }

            when {
                email.isEmpty() -> showError("Введите Email")
                !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> showError("Введите корректный Email")
                secret.isEmpty() -> showError("Введите секретное слово")
                newPass.length < 6 -> showError("Новый пароль минимум 6 символов")
                prefsHelper.resetPassword(email, secret, newPass) -> {
                    binding.etEmail.setText(email)
                    binding.etPassword.setText(newPass)
                    Toast.makeText(this, "Пароль успешно изменён", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                }
                else -> showError("Неверный Email или секретное слово")
            }
        }

        val window = dialog.window
        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.show()
        if (window != null) {
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            val width = (resources.displayMetrics.widthPixels * 0.94f).toInt()
            window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
        }
    }

    private fun openMainScreen() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}