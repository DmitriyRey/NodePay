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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.nodepay.databinding.ActivityMainBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: PrefsHelper
    private lateinit var license: LicenseHelper
    private lateinit var adapter: ServerAdapter
    private lateinit var dialogs: MainDialogs

    var selectedFolder = "Все серверы"

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri == null) return@registerForActivityResult
            try {
                val json = BackupHelper.exportJson(prefs)
                contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                UiHelper.toast(this, "Резервная копия сохранена")
            } catch (_: Exception) {
                UiHelper.toast(this, "Ошибка сохранения файла")
            }
        }

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            try {
                val raw = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val (ok, msg) = BackupHelper.importJson(prefs, raw)
                UiHelper.toast(this, msg, long = true)
                if (ok) {
                    NotificationHelper.rescheduleAll(this)
                    refreshAll()
                }
            } catch (_: Exception) {
                UiHelper.toast(this, "Ошибка чтения файла")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        UiHelper.setupScreen(this, binding.mainRoot)
        prefs = PrefsHelper(this)
        license = LicenseHelper(this)
        dialogs = MainDialogs(this, prefs, license)
        NotificationHelper.createChannel(this)

        adapter = ServerAdapter(
            emptyList(), prefs.getUsdRate(), prefs.getEurRate(),
            onPayMonth = { server -> dialogs.confirmRenew(server) { renewOneMonth(server) } },
            onEdit = { server -> dialogs.server(server) },
            onDelete = { server -> dialogs.deleteServer(server) }
        )
        binding.tvUserName.text = prefs.getCurrentUserName()
        binding.rvServers.layoutManager = LinearLayoutManager(this)
        binding.rvServers.adapter = adapter

        binding.btnRefreshRates.setOnClickListener { loadRates(true) }
        binding.btnLicenseBadge.setOnClickListener { dialogs.license() }
        binding.btnActivateLicense.setOnClickListener { dialogs.license() }
        binding.btnBackup.setOnClickListener { dialogs.backup() }
        binding.btnLogout.setOnClickListener {
            prefs.logout()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }

        val addClick = View.OnClickListener {
            if (license.canAddServer(prefs.getServers().size)) dialogs.server(null)
            else dialogs.license(limitHit = true)
        }
        binding.fabAddServer.setOnClickListener(addClick)
        binding.btnEmptyAdd.setOnClickListener(addClick)

        refreshAll()
        loadRates(false)
    }

    override fun onResume() {
        super.onResume()
        refreshAll()
        // если пришли по ссылке с сайта — сразу открываем окно активации с подставленным ключом
        val pendingKey = prefs.takePendingKey()
        if (pendingKey.isNotEmpty()) {
            dialogs.license(prefillKey = pendingKey)
        }
    }

    fun openExport() {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        exportLauncher.launch("nodepay_backup_$date.json")
    }

    fun openImport() {
        importLauncher.launch(arrayOf("application/json", "*/*"))
    }

    fun askNotifPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1002)
        }
    }

    private fun loadRates(showToast: Boolean) {
        CurrencyHelper.fetchRates { usd, eur, ok ->
            if (ok) {
                prefs.saveRates(usd, eur)
                if (showToast) UiHelper.toast(this, "Курсы ЦБ обновлены")
            } else if (showToast) {
                UiHelper.toast(this, "Нет связи с ЦБ РФ")
            }
            refreshAll()
        }
    }

    fun refreshAll() {
        val d = resources.displayMetrics.density
        val usd = prefs.getUsdRate()
        val eur = prefs.getEurRate()
        val all = prefs.getServers()
        val folders = prefs.getFolders()
        if (selectedFolder != "Все серверы" && folders.none { it.equals(selectedFolder, true) }) {
            selectedFolder = "Все серверы"
        }

        val shown = prefs.getServersByFolder(selectedFolder)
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

        binding.btnLicenseBadge.backgroundTintList = null
        if (license.isPro()) {
            binding.btnLicenseBadge.text = "★ PRO"
            binding.btnLicenseBadge.background = UiHelper.makeGoldBg(999f, d)
            binding.btnLicenseBadge.setTextColor(Color.parseColor("#18181B"))
            binding.cardLicenseBanner.visibility = View.GONE
        } else {
            binding.btnLicenseBadge.text = "FREE ${all.size}/${LicenseHelper.FREE_SERVER_LIMIT}"
            binding.btnLicenseBadge.background = UiHelper.makeBg("#FFFFFF", 999f, d, "#09090B")
            binding.btnLicenseBadge.setTextColor(Color.parseColor("#09090B"))
            binding.cardLicenseBanner.visibility = View.VISIBLE
            binding.tvLicenseBannerText.text = "Тариф Free · ${all.size} из ${LicenseHelper.FREE_SERVER_LIMIT} серверов"
        }
        renderFolderChips(folders)
    }

    private fun renderFolderChips(folders: List<String>) {
        binding.llFolders.removeAllViews()
        val d = resources.displayMetrics.density

        for (name in listOf("Все серверы") + folders) {
            val active = name.equals(selectedFolder, true)
            val chip = makeChip(name, if (active) "#09090B" else "#FFFFFF", if (active) "#FFFFFF" else "#27272A", if (active) null else "#E4E4E7", 8, d)
            chip.setOnClickListener {
                selectedFolder = name
                refreshAll()
            }
            if (name != "Все серверы") {
                chip.setOnLongClickListener {
                    dialogs.deleteFolder(name)
                    true
                }
            }
            binding.llFolders.addView(chip)
        }

        val addChip = makeChip("+ Папка", "#F4F4F5", "#09090B", "#D4D4D8", 0, d)
        addChip.setOnClickListener { dialogs.addFolder() }
        binding.llFolders.addView(addChip)
    }

    private fun makeChip(label: String, bg: String, fg: String, stroke: String?, marginEnd: Int, d: Float): TextView {
        val tv = TextView(this)
        tv.text = label
        tv.textSize = 12f
        tv.setTypeface(null, Typeface.BOLD)
        tv.setPadding((14 * d).toInt(), (8 * d).toInt(), (14 * d).toInt(), (8 * d).toInt())
        tv.background = UiHelper.makeBg(bg, 10f, d, stroke)
        tv.setTextColor(Color.parseColor(fg))
        tv.layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
            rightMargin = (marginEnd * d).toInt()
        }
        return tv
    }

    private fun renewOneMonth(server: ServerItem) {
        val cal = Calendar.getInstance()
        cal.timeInMillis = server.nextPaymentDate
        cal.add(Calendar.MONTH, 1)
        val updated = server.copy(nextPaymentDate = cal.timeInMillis)
        prefs.updateServer(updated)
        NotificationHelper.scheduleServerReminders(this, updated)
        UiHelper.toast(this, "Продлено до ${UiHelper.formatDate(updated.nextPaymentDate)}")
        refreshAll()
    }
}