package com.example.nodepay

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.nodepay.databinding.ActivityMainBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefsHelper: PrefsHelper
    private lateinit var licenseHelper: LicenseHelper
    private lateinit var adapter: ServerAdapter
    private lateinit var dialogs: MainDialogs

    private var selectedFolder = "Все серверы"
    private val dateFmt = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri == null) return@registerForActivityResult
            try {
                val json = BackupHelper.exportJson(prefsHelper)
                contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                Toast.makeText(this, "Резервная копия сохранена", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(this, "Ошибка сохранения файла", Toast.LENGTH_SHORT).show()
            }
        }

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            try {
                val raw = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val (ok, msg) = BackupHelper.importJson(prefsHelper, raw)
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                if (ok) { NotificationHelper.rescheduleAll(this); refreshAll() }
            } catch (_: Exception) {
                Toast.makeText(this, "Ошибка чтения файла", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.mainRoot) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        prefsHelper = PrefsHelper(this)
        licenseHelper = LicenseHelper(this)
        NotificationHelper.createChannel(this)

        dialogs = MainDialogs(
            activity = this, prefs = prefsHelper, license = licenseHelper, dateFmt = dateFmt,
            getSelectedFolder = { selectedFolder }, setSelectedFolder = { selectedFolder = it },
            onChanged = ::refreshAll,
            onExport = { exportLauncher.launch("nodepay_backup_${SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())}.json") },
            onImport = { importLauncher.launch(arrayOf("application/json", "*/*")) },
            onNeedNotifPermission = ::ensureNotificationPermission
        )

        adapter = ServerAdapter(
            emptyList(), prefsHelper.getUsdRate(), prefsHelper.getEurRate(),
            onPayMonth = { server -> dialogs.confirmRenew(server) { renewOneMonth(server) } },
            onEdit = { dialogs.server(it) },
            onDelete = { dialogs.deleteServer(it) }
        )
        binding.tvUserName.text = prefsHelper.getCurrentUserName()
        binding.rvServers.layoutManager = LinearLayoutManager(this)
        binding.rvServers.adapter = adapter

        binding.btnRefreshRates.setOnClickListener { loadRates(true) }
        binding.btnLicenseBadge.setOnClickListener { dialogs.license() }
        binding.btnActivateLicense.setOnClickListener { dialogs.license() }
        binding.btnBackup.setOnClickListener { dialogs.backup() }
        binding.btnLogout.setOnClickListener {
            prefsHelper.logout(); startActivity(Intent(this, LoginActivity::class.java)); finish()
        }
        val addClick = View.OnClickListener {
            if (licenseHelper.canAddServer(prefsHelper.getServers().size)) dialogs.server(null)
            else dialogs.license(true)
        }
        binding.fabAddServer.setOnClickListener(addClick)
        binding.btnEmptyAdd.setOnClickListener(addClick)

        refreshAll()
        loadRates(false)
    }

    override fun onResume() { super.onResume(); refreshAll() }

    private fun loadRates(showToast: Boolean) {
        CurrencyHelper.fetchRates { usd, eur, ok ->
            if (ok) {
                prefsHelper.saveRates(usd, eur)
                if (showToast) Toast.makeText(this, "Курсы ЦБ обновлены", Toast.LENGTH_SHORT).show()
            } else if (showToast) Toast.makeText(this, "Нет связи с ЦБ РФ", Toast.LENGTH_SHORT).show()
            refreshAll()
        }
    }

    private fun refreshAll() {
        val d = resources.displayMetrics.density
        val usd = prefsHelper.getUsdRate()
        val eur = prefsHelper.getEurRate()
        val all = prefsHelper.getServers()
        val folders = prefsHelper.getFolders()
        if (selectedFolder != "Все серверы" && folders.none { it.equals(selectedFolder, true) }) {
            selectedFolder = "Все серверы"
        }

        val shown = prefsHelper.getServersByFolder(selectedFolder)
        adapter.updateData(shown, usd, eur)
        binding.llEmptyState.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
        binding.rvServers.visibility = if (shown.isEmpty()) View.GONE else View.VISIBLE

        binding.tvServerCount.text = "${shown.size} серв."

        val totalRub = shown.sumOf { CurrencyHelper.toRub(it.price, it.currency, usd, eur) }
        binding.tvTotalRub.text = "${CurrencyHelper.formatNumber(totalRub)} ₽"
        if (usd > 0 && eur > 0) {
            binding.tvRateUsd.text = "USD $ ${CurrencyHelper.formatNumber(usd)} ₽"
            binding.tvRateEur.text = "EUR € ${CurrencyHelper.formatNumber(eur)} ₽"
            binding.tvTotalAlt.text = "≈ ${CurrencyHelper.formatNumber(totalRub / usd)} $ · ${CurrencyHelper.formatNumber(totalRub / eur)} €"
        } else {
            binding.tvRateUsd.text = "USD $ —"
            binding.tvRateEur.text = "EUR € —"
            binding.tvTotalAlt.text = "Нажмите «Обновить курс» для пересчёта"
        }

        if (licenseHelper.isPro()) {
            binding.btnLicenseBadge.text = "★ PRO"
            binding.btnLicenseBadge.setGoldPill(999f, d)
            binding.btnLicenseBadge.setTextColor(Color.parseColor("#18181B"))
            binding.btnLicenseBadge.backgroundTintList = null
            binding.cardLicenseBanner.visibility = View.GONE
        } else {
            binding.btnLicenseBadge.text = "FREE ${all.size}/${LicenseHelper.FREE_SERVER_LIMIT}"
            binding.btnLicenseBadge.setPill("#FFFFFF", 999f, d, "#09090B")
            binding.btnLicenseBadge.setTextColor(Color.parseColor("#09090B"))
            binding.btnLicenseBadge.backgroundTintList = null
            binding.cardLicenseBanner.visibility = View.VISIBLE
            binding.tvLicenseBannerText.text = "Тариф Free · ${all.size} из ${LicenseHelper.FREE_SERVER_LIMIT} серверов"
        }
        renderFolderChips(folders)
    }

    private fun renderFolderChips(folders: List<String>) {
        binding.llFolders.removeAllViews()
        val d = resources.displayMetrics.density
        fun makeChip(label: String, bg: String, fg: String, stroke: String? = null, marginEnd: Int = 8): TextView =
            TextView(this).apply {
                text = label; textSize = 12f; setTypeface(null, Typeface.BOLD)
                setPadding((14 * d).toInt(), (8 * d).toInt(), (14 * d).toInt(), (8 * d).toInt())
                setPill(bg, 10f, d, stroke); setTextColor(Color.parseColor(fg))
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply { rightMargin = (marginEnd * d).toInt() }
            }

        (listOf("Все серверы") + folders).forEach { name ->
            val sel = name.equals(selectedFolder, true)
            binding.llFolders.addView(makeChip(name, if (sel) "#09090B" else "#FFFFFF", if (sel) "#FFFFFF" else "#27272A", if (sel) null else "#E4E4E7").apply {
                setOnClickListener { selectedFolder = name; refreshAll() }
                if (name != "Все серверы") setOnLongClickListener { dialogs.deleteFolder(name); true }
            })
        }
        binding.llFolders.addView(makeChip("+ Папка", "#F4F4F5", "#09090B", "#D4D4D8", 0).apply {
            setOnClickListener { dialogs.addFolder() }
        })
    }

    private fun renewOneMonth(server: ServerItem) {
        val updated = server.copy(nextPaymentDate = Calendar.getInstance().apply {
            timeInMillis = server.nextPaymentDate; add(Calendar.MONTH, 1)
        }.timeInMillis)
        prefsHelper.updateServer(updated)
        NotificationHelper.scheduleServerReminders(this, updated)
        Toast.makeText(this, "Продлено до ${dateFmt.format(Date(updated.nextPaymentDate))}", Toast.LENGTH_SHORT).show()
        refreshAll()
    }

    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1002)
    }
}