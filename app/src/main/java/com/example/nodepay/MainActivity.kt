package com.example.nodepay

import android.app.DatePickerDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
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
    private var usdRate: Double = 0.0
    private var eurRate: Double = 0.0
    private var rateText: String = "Курс ЦБ РФ: загрузка..."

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
        serverAdapter = ServerAdapter(
            onEditClick = { server ->
                showServerDialog(server)
            },
            onDeleteClick = { server ->
                showDeleteDialog(server)
            }
        )

        binding.rvServers.layoutManager = LinearLayoutManager(this)
        binding.rvServers.adapter = serverAdapter

        // сначала подставляем сохраненный курс если он уже был
        usdRate = prefsHelper.getUsdRate()
        eurRate = prefsHelper.getEurRate()
        if (usdRate > 0 && eurRate > 0) {
            serverAdapter.updateRates(usdRate, eurRate)
            rateText = "ЦБ РФ: USD " + formatMoney(usdRate) + " ₽ | EUR " + formatMoney(eurRate) + " ₽"
        }

        binding.tvWelcome.text = "Привет, " + prefsHelper.getCurrentUserName() + "!"

        showFolders()
        updateScreen()
        loadRates()

        binding.tvCurrencyRate.setOnClickListener {
            Toast.makeText(this, "Обновляю курс валют...", Toast.LENGTH_SHORT).show()
            loadRates()
        }

        binding.btnLogout.setOnClickListener {
            prefsHelper.logout()
            val intent = Intent(this, LoginActivity::class.java)
            startActivity(intent)
            finish()
        }

        binding.btnAddServer.setOnClickListener {
            showServerDialog(null)
        }
    }

    private fun loadRates() {
        // в андроиде нельзя ходить в сеть в главном потоке
        Thread {
            val rates = CurrencyHelper.loadRates()
            runOnUiThread {
                if (isDestroyed) {
                    return@runOnUiThread
                }

                if (rates != null) {
                    usdRate = rates.usd
                    eurRate = rates.eur
                    prefsHelper.saveRates(usdRate, eurRate)
                    serverAdapter.updateRates(usdRate, eurRate)
                    rateText = "ЦБ РФ: USD " + formatMoney(usdRate) + " ₽ | EUR " + formatMoney(eurRate) + " ₽"
                } else {
                    if (usdRate > 0 && eurRate > 0) {
                        rateText = "Нет сети (старый): USD " + formatMoney(usdRate) + " ₽ | EUR " + formatMoney(eurRate) + " ₽"
                    } else {
                        rateText = "Курс ЦБ РФ: нет интернета"
                    }
                }
                updateScreen()
            }
        }.start()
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

    private fun showDeleteDialog(server: ServerItem) {
        AlertDialog.Builder(this)
            .setTitle("Удалить сервер?")
            .setMessage("Локация: " + server.location + "\nIP: " + server.ipAddress)
            .setPositiveButton("Удалить") { _, _ ->
                prefsHelper.deleteServer(server.id)
                Toast.makeText(this, "Сервер удален", Toast.LENGTH_SHORT).show()
                updateScreen()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    // если editServer == null то добавляем новый, иначе редактируем
    private fun showServerDialog(editServer: ServerItem?) {
        val db = DialogAddServerBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(this).setView(db.root).create()

        if (editServer != null) {
            db.tvDialogTitle.text = "Изменить сервер"
        }

        val folders = prefsHelper.getFolders()
        db.spFolder.adapter = ArrayAdapter(this, R.layout.item_spinner, folders)
        val targetFolder = if (editServer != null) editServer.folder else selectedFolder
        for (i in 0 until folders.size) {
            if (folders[i].equals(targetFolder, ignoreCase = true)) {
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

        // если выбрали Другая показываем поле ввода страны
        db.spLocation.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (locations[position] == "Другая") {
                    db.tilCustomLocation.visibility = View.VISIBLE
                } else {
                    db.tilCustomLocation.visibility = View.GONE
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
            }
        }

        if (editServer != null) {
            var foundLoc = -1
            for (i in 0 until locations.size - 1) {
                if (locations[i] == editServer.location) {
                    foundLoc = i
                    break
                }
            }
            if (foundLoc >= 0) {
                db.spLocation.setSelection(foundLoc)
            } else {
                db.spLocation.setSelection(locations.size - 1)
                db.tilCustomLocation.visibility = View.VISIBLE
                db.etCustomLocation.setText(editServer.location)
            }
        }

        val currencies = listOf("RUB", "USD", "EUR")
        db.spCurrency.adapter = ArrayAdapter(this, R.layout.item_spinner, currencies)
        if (editServer != null) {
            for (i in 0 until currencies.size) {
                if (currencies[i] == editServer.currency) {
                    db.spCurrency.setSelection(i)
                    break
                }
            }
        }

        // 0 означает авто-режим: уведомления за 5, 3 и 1 день
        val remindLabels = listOf(
            "Авто (за 5, 3 и 1 день)",
            "За 1 день",
            "За 3 дня",
            "За 5 дней",
            "За 7 дней"
        )
        val remindValues = listOf(0, 1, 3, 5, 7)
        db.spRemindDays.adapter = ArrayAdapter(this, R.layout.item_spinner, remindLabels)
        db.spRemindDays.setSelection(0)
        if (editServer != null) {
            for (i in 0 until remindValues.size) {
                if (remindValues[i] == editServer.remindDaysBefore) {
                    db.spRemindDays.setSelection(i)
                    break
                }
            }
        }

        val cal = Calendar.getInstance()
        if (editServer != null) {
            cal.timeInMillis = editServer.nextPaymentDate
            db.etIp.setText(editServer.ipAddress)
            db.etServerPassword.setText(editServer.password)
            db.etPrice.setText(formatMoney(editServer.price))
        } else {
            cal.set(Calendar.HOUR_OF_DAY, 10)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
        }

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
            var location = locations[db.spLocation.selectedItemPosition]
            if (location == "Другая") {
                val customLoc = db.etCustomLocation.text.toString().trim()
                if (customLoc.isEmpty()) {
                    db.etCustomLocation.error = "Введите страну или локацию"
                    return@setOnClickListener
                }
                location = customLoc
            }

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

            val serverId = if (editServer != null) editServer.id else System.currentTimeMillis().toString()
            val server = ServerItem(
                id = serverId,
                folder = folders[db.spFolder.selectedItemPosition],
                location = location,
                ipAddress = ip,
                password = password,
                price = price,
                currency = currencies[db.spCurrency.selectedItemPosition],
                nextPaymentDate = cal.timeInMillis,
                remindDaysBefore = remindValues[db.spRemindDays.selectedItemPosition]
            )

            if (editServer != null) {
                prefsHelper.updateServer(server)
                Toast.makeText(this, "Сервер обновлен", Toast.LENGTH_SHORT).show()
            } else {
                prefsHelper.addServer(server)
                Toast.makeText(this, "Сервер добавлен в «${server.folder}»", Toast.LENGTH_SHORT).show()
            }
            updateScreen()
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun updateScreen() {
        val servers = prefsHelper.getServersByFolder(selectedFolder)
        serverAdapter.updateServers(servers)
        binding.tvCurrencyRate.text = rateText

        if (servers.isEmpty()) {
            binding.rvServers.visibility = View.GONE
            binding.tvEmptyState.visibility = View.VISIBLE
            if (selectedFolder == "Все серверы") {
                binding.tvEmptyState.text = "Серверов пока нет.\nНажмите кнопку ниже, чтобы добавить первый."
            } else {
                binding.tvEmptyState.text = "В папке «$selectedFolder» пока нет серверов.\nНажмите кнопку ниже, чтобы добавить первый."
            }
            binding.tvTotalRub.text = "0 ₽"
            return
        }

        binding.rvServers.visibility = View.VISIBLE
        binding.tvEmptyState.visibility = View.GONE

        var rubSum = 0.0
        var hasUnconverted = false

        for (s in servers) {
            if (s.currency == "RUB") {
                rubSum += s.price
            } else if (s.currency == "USD") {
                if (usdRate > 0) {
                    rubSum += s.price * usdRate
                } else {
                    hasUnconverted = true
                }
            } else if (s.currency == "EUR") {
                if (eurRate > 0) {
                    rubSum += s.price * eurRate
                } else {
                    hasUnconverted = true
                }
            }
        }

        val rubText = formatMoney(rubSum)
        if (hasUnconverted) {
            binding.tvTotalRub.text = "$rubText ₽ + валюта"
        } else {
            binding.tvTotalRub.text = "$rubText ₽"
        }
    }

    private fun formatMoney(value: Double): String {
        val rounded = Math.round(value * 100.0) / 100.0
        if (rounded % 1.0 == 0.0) {
            return rounded.toInt().toString()
        }
        return rounded.toString()
    }
}