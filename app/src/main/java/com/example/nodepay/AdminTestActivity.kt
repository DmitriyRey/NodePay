package com.example.nodepay

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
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

        UiHelper.setupScreen(this, binding.adminRoot, 20)
        NotificationHelper.createChannel(this)

        binding.btnAdminBack.setOnClickListener { finish() }
        binding.btnSendTestNow.setOnClickListener { sendTest() }
    }

    private fun sendTest() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2001)
            UiHelper.toast(this, "Разрешите уведомления и нажмите снова")
            return
        }

        val title = binding.etTestTitle.text.toString().trim()
        val message = binding.etTestMessage.text.toString().trim()
        val delaySec = binding.etTestDelay.text.toString().trim().toIntOrNull()

        when {
            title.isEmpty() -> binding.etTestTitle.error = "Введите заголовок"
            message.isEmpty() -> binding.etTestMessage.error = "Введите текст"
            delaySec == null || delaySec !in 1..3600 -> binding.etTestDelay.error = "От 1 до 3600 сек."
            else -> {
                NotificationHelper.sendCustomTestNotification(this, title, message, delaySec)
                val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                    .format(Date(System.currentTimeMillis() + delaySec * 1000L))
                binding.tvTestLog.text = "Запланировано на $time (через $delaySec сек.)\n$title — $message"
                UiHelper.toast(this, "Придёт через $delaySec сек.")
            }
        }
    }
}