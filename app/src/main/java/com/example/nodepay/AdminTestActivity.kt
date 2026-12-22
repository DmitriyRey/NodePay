package com.example.nodepay

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.nodepay.databinding.ActivityAdminTestBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AdminTestActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminTestBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminTestBinding.inflate(layoutInflater)
        setContentView(binding.root)

        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = true

        val basePad = (20 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(binding.adminRoot) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(
                basePad + bars.left,
                basePad + bars.top,
                basePad + bars.right,
                basePad + bars.bottom
            )
            insets
        }

        NotificationHelper.createChannel(this)

        binding.btnAdminBack.setOnClickListener { finish() }

        binding.btnSendTestNow.setOnClickListener {
            if (!hasNotificationPermission()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ActivityCompat.requestPermissions(
                        this,
                        arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                        2001
                    )
                }
                Toast.makeText(this, "Разрешите уведомления и нажмите снова", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val title = binding.etTestTitle.text.toString().trim()
            val message = binding.etTestMessage.text.toString().trim()
            val delaySec = binding.etTestDelay.text.toString().trim().toIntOrNull()

            if (title.isEmpty()) {
                binding.etTestTitle.error = "Введите заголовок"
                return@setOnClickListener
            }
            if (message.isEmpty()) {
                binding.etTestMessage.error = "Введите текст"
                return@setOnClickListener
            }
            if (delaySec == null || delaySec < 1 || delaySec > 3600) {
                binding.etTestDelay.error = "От 1 до 3600 сек."
                return@setOnClickListener
            }

            NotificationHelper.sendCustomTestNotification(this, title, message, delaySec)
            val fireTime = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                .format(Date(System.currentTimeMillis() + delaySec * 1000L))
            binding.tvTestLog.text = "Запланировано на $fireTime (через $delaySec сек.)\n$title — $message"
            Toast.makeText(this, "Придёт через $delaySec сек.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}