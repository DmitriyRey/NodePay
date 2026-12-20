package com.example.nodepay

import android.app.DatePickerDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.nodepay.databinding.ActivityMainBinding
import com.example.nodepay.databinding.DialogAddServerBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefsHelper: PrefsHelper
    private lateinit var serverAdapter: ServerAdapter
    private var selectedFolder: String = "Все серверы"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // отступы чтоб кнопки не залезали под статус-бар и навигацию
        val basePad = (16 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(binding.mainRoot) { view, insets ->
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
        serverAdapter = ServerAdapter()

        binding.rvServers.layoutManager = LinearLayoutManager(this)
        binding.rvServers.adapter = serverAdapter

        binding.tvWelcome.text = "Привет, " + prefsHelper.getCurrentUserName() + "!"

        showFolders()
        updateScreen()

        binding.btnLogout.setOnClickListener {
            prefsHelper.logout()
            val intent = Intent(this, LoginActivity::class.java)
            startActivity(intent)
            finish()
        }

        binding.btnAddServer.setOnClickListener {
            showAddServerDialog()
        }
    }

    private fun showFolders() {
        binding.llFoldersContainer.removeAllViews()

        val allBtn = makeFolderBtn("Все серверы", selectedFolder == "Все серверы") {
            selectedFolder = "Все серверы"
            showFolders()
            updateScreen()
        }
        binding.llFoldersContainer.addView(allBtn)

        val folders = prefsHelper.getFolders()
        for (folder in folders) {
            val btn = makeFolderBtn(folder, selectedFolder == folder) {
                selectedFolder = folder
                showFolders()
                updateScreen()
            }
            binding.llFoldersContainer.addView(btn)
        }

        val h = (40 * resources.displayMetrics.density).toInt()
        val addBtn = Button(this)
        addBtn.text = "+ Папка"
        addBtn.textSize = 13f
        addBtn.isAllCaps = false
        addBtn.setTextColor(Color.parseColor("#0D47A1"))
        addBtn.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#E3F2FD"))
        addBtn.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, h)
        addBtn.setOnClickListener {
            showAddFolderDialog()
        }
        binding.llFoldersContainer.addView(addBtn)
    }

    private fun makeFolderBtn(title: String, active: Boolean, onClick: () -> Unit): Button {
        val h = (40 * resources.displayMetrics.density).toInt()
        val margin = (8 * resources.displayMetrics.density).toInt()

        val btn = Button(this)
        btn.text = title
        btn.textSize = 13f
        btn.isAllCaps = false

        if (active) {
            btn.setTextColor(Color.WHITE)
            btn.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1E88E5"))
        } else {
            btn.setTextColor(Color.BLACK)
            btn.backgroundTintList = ColorStateList.valueOf(Color.WHITE)
        }

        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, h)
        params.marginEnd = margin
        btn.layoutParams = params

        btn.setOnClickListener {
            onClick()
        }
        return btn
    }

    private fun showAddFolderDialog() {
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.setBackgroundColor(Color.WHITE)
        layout.setPadding(50, 30, 50, 10)

        val etName = EditText(this)
        etName.hint = "Название хостинга (например, Timeweb)"
        etName.setTextColor(Color.BLACK)
        etName.setHintTextColor(Color.DKGRAY)
        layout.addView(etName)

        AlertDialog.Builder(this)
            .setTitle("Новая папка провайдера")
            .setView(layout)
            .setPositiveButton("Создать") { _, _ ->
                val name = etName.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(this, "Введите название папки", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (prefsHelper.addFolder(name)) {
                    selectedFolder = name
                    showFolders()
                    updateScreen()
                    Toast.makeText(this, "Папка «$name» создана", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Такая папка уже существует", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showAddServerDialog() {
        val db = DialogAddServerBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(this).setView(db.root).create()

        val folders = prefsHelper.getFolders()
        db.spFolder.adapter = ArrayAdapter(this, R.layout.item_spinner, folders)
        for (i in 0 until folders.size) {
            if (folders[i].equals(selectedFolder, ignoreCase = true)) {
                db.spFolder.setSelection(i)
                break
            }
        }

        val locations = listOf(
            "Россия (Москва)",
            "Россия (СПб)",
            "Нидерланды",
            "Германия",
            "Финляндия",
            "Швеция",
            "Польша",
            "Казахстан",
            "США",
            "Другая"
        )
        db.spLocation.adapter = ArrayAdapter(this, R.layout.item_spinner, locations)

        val currencies = listOf("RUB", "USD", "EUR")
        db.spCurrency.adapter = ArrayAdapter(this, R.layout.item_spinner, currencies)

        val remindLabels = listOf("За 1 день", "За 3 дня", "За 5 дней", "За 7 дней")
        val remindValues = listOf(1, 3, 5, 7)
        db.spRemindDays.adapter = ArrayAdapter(this, R.layout.item_spinner, remindLabels)
        db.spRemindDays.setSelection(1)

        // по умолчанию ставим дату на месяц вперед
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 10)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        val df = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
        db.btnPickDate.text = "Дата оплаты: " + df.format(cal.time)

        db.btnPickDate.setOnClickListener {
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    cal.set(year, month, day, 10, 0, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    db.btnPickDate.text = "Дата оплаты: " + df.format(cal.time)
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        db.btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        db.btnSaveServer.setOnClickListener {
            val ip = db.etIp.text.toString().trim()
            val password = db.etServerPassword.text.toString().trim()
            val priceStr = db.etPrice.text.toString().trim().replace(",", ".")
            val price = priceStr.toDoubleOrNull()

            if (ip.isEmpty()) {
                db.etIp.error = "Введите IP-адрес"
                return@setOnClickListener
            }
            if (price == null || price <= 0.0) {
                db.etPrice.error = "Введите корректную цену"
                return@setOnClickListener
            }

            val server = ServerItem(
                id = System.currentTimeMillis().toString(),
                folder = folders[db.spFolder.selectedItemPosition],
                location = locations[db.spLocation.selectedItemPosition],
                ipAddress = ip,
                password = password,
                price = price,
                currency = currencies[db.spCurrency.selectedItemPosition],
                nextPaymentDate = cal.timeInMillis,
                remindDaysBefore = remindValues[db.spRemindDays.selectedItemPosition]
            )

            prefsHelper.addServer(server)
            Toast.makeText(this, "Сервер добавлен в «${server.folder}»", Toast.LENGTH_SHORT).show()
            updateScreen()
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun updateScreen() {
        val servers = prefsHelper.getServersByFolder(selectedFolder)
        serverAdapter.updateServers(servers)

        if (servers.isEmpty()) {
            binding.rvServers.visibility = View.GONE
            binding.tvEmptyState.visibility = View.VISIBLE
            if (selectedFolder == "Все серверы") {
                binding.tvEmptyState.text = "Серверов пока нет.\nНажмите кнопку ниже, чтобы добавить первый."
            } else {
                binding.tvEmptyState.text = "В папке «$selectedFolder» пока нет серверов.\nНажмите кнопку ниже, чтобы добавить первый."
            }
            binding.tvTotalRub.text = "0 ₽"
            binding.tvCurrencyRate.text = "Курс ЦБ РФ: подключим на следующем этапе"
            return
        }

        binding.rvServers.visibility = View.VISIBLE
        binding.tvEmptyState.visibility = View.GONE

        var rubSum = 0.0
        var hasForeign = false
        for (s in servers) {
            if (s.currency == "RUB") {
                rubSum += s.price
            } else {
                hasForeign = true
            }
        }

        val rounded = Math.round(rubSum * 100.0) / 100.0
        val rubText = if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()

        if (hasForeign) {
            binding.tvTotalRub.text = "$rubText ₽ + валюта"
            binding.tvCurrencyRate.text = "Курс ЦБ РФ: пересчет валют подключим далее"
        } else {
            binding.tvTotalRub.text = "$rubText ₽"
            binding.tvCurrencyRate.text = "Показана сумма в рублях"
        }
    }
}