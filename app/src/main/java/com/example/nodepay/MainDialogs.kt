package com.example.nodepay

import android.app.DatePickerDialog
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import com.example.nodepay.databinding.DialogAddFolderBinding
import com.example.nodepay.databinding.DialogAddServerBinding
import com.example.nodepay.databinding.DialogBackupBinding
import com.example.nodepay.databinding.DialogDeleteFolderBinding
import com.example.nodepay.databinding.DialogLicenseBinding
import java.util.Calendar
import java.util.UUID

// все диалоги главного экрана
class MainDialogs(
    private val activity: MainActivity,
    private val prefs: PrefsHelper,
    private val license: LicenseHelper
) {
    private val d: Float get() = activity.resources.displayMetrics.density
    private val currencyCodes = listOf("RUB", "USD", "EUR")
    private val currencyLabels = listOf("RUB ₽", "USD $", "EUR €")
    private val locations = listOf(
        "Россия", "Нидерланды", "Германия", "Финляндия", "Швеция", "Польша",
        "Эстония", "Латвия", "Литва", "Великобритания", "Франция", "США",
        "Казахстан", "Турция", "Другое"
    )

    private fun setupSpinner(spinner: Spinner, items: List<String>, onSelect: ((Int) -> Unit)? = null) {
        val adapter = ArrayAdapter(activity, R.layout.item_spinner, items)
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown)
        spinner.adapter = adapter
        if (onSelect != null) {
            spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) = onSelect(pos)
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
    }

    private fun setChipStyle(tv: TextView, active: Boolean) {
        tv.background = if (active) UiHelper.makeBg("#09090B", 10f, d)
        else UiHelper.makeBg("#FAFAFA", 10f, d, "#D4D4D8")
        tv.setTextColor(if (active) Color.WHITE else Color.parseColor("#27272A"))
    }

    private fun remindHint(days: Int): String = when (days) {
        3 -> "Авторасписание (10:00): за 3 дн., за 1 дн. и в день оплаты"
        1 -> "Расписание (10:00): за 1 дн. и в день оплаты"
        7 -> "Авторасписание (10:00): за 7 дн., 5 дн., 3 дн., 1 дн. и в день оплаты"
        14 -> "Авторасписание (10:00): за 14 дн., 5 дн., 3 дн., 1 дн. и в день оплаты"
        0 -> "Только в день оплаты в 10:00"
        else -> "Авторасписание (10:00): за 5 дн., за 3 дн., за 1 дн. и в день оплаты"
    }

    private fun removeServers(list: List<ServerItem>) {
        for (s in list) {
            NotificationHelper.cancelServerReminders(activity, s.id)
            prefs.deleteServer(s.id)
        }
    }

    private fun showConfirm(title: String, subtitle: String, text: String, btnText: String, onYes: () -> Unit) {
        val db = DialogDeleteFolderBinding.inflate(LayoutInflater.from(activity))
        db.tvDeleteFolderTitle.text = title
        db.tvDeleteFolderSubtitle.text = subtitle
        db.llModeSwitch.visibility = View.GONE
        db.llMoveSection.visibility = View.GONE
        db.tvDeleteAllWarning.visibility = View.VISIBLE
        db.tvDeleteAllWarning.text = text
        db.btnDeleteFolderConfirm.text = btnText

        val dialog = UiHelper.showDialog(activity, db.root)
        db.btnDeleteFolderCancel.setOnClickListener { dialog.dismiss() }
        db.btnDeleteFolderConfirm.setOnClickListener {
            dialog.dismiss()
            onYes()
        }
    }

    fun addFolder() {
        val db = DialogAddFolderBinding.inflate(LayoutInflater.from(activity))
        val dialog = UiHelper.showDialog(activity, db.root, withKeyboard = true)
        db.btnAddFolderCancel.setOnClickListener { dialog.dismiss() }
        db.btnAddFolderSave.setOnClickListener {
            val name = db.etNewFolderName.text.toString().trim()
            when {
                name.isEmpty() -> db.etNewFolderName.error = "Введите название папки"
                name.equals("Все серверы", true) -> db.etNewFolderName.error = "Это системное название"
                prefs.addFolder(name) -> {
                    dialog.dismiss()
                    activity.refreshAll()
                }
                else -> db.etNewFolderName.error = "Такая папка уже существует"
            }
        }
    }

    fun deleteFolder(folderName: String) {
        val others = prefs.getFolders().filter { !it.equals(folderName, true) }
        val inFolder = prefs.getServers().filter { it.folder.equals(folderName, true) }
        if (others.isEmpty() && inFolder.isEmpty()) {
            UiHelper.toast(activity, "Нельзя удалить последнюю папку")
            return
        }

        // если папка последняя или пустая — простое окно подтверждения
        if (others.isEmpty()) {
            showConfirm(
                title = "Очистить «$folderName»?",
                subtitle = "Это последняя папка — сама она останется, но все серверы внутри будут удалены.",
                text = "Будет удалено серверов: ${inFolder.size}. Напоминания для них также будут отключены.",
                btnText = "Очистить папку"
            ) {
                removeServers(inFolder)
                UiHelper.toast(activity, "Удалено серверов: ${inFolder.size}")
                activity.refreshAll()
            }
            return
        }
        if (inFolder.isEmpty()) {
            showConfirm(
                title = "Удалить «$folderName»?",
                subtitle = "В этой папке пока нет серверов.",
                text = "Папка «$folderName» будет удалена.",
                btnText = "Удалить папку"
            ) {
                prefs.deleteFolder(folderName, others[0])
                if (activity.selectedFolder.equals(folderName, true)) activity.selectedFolder = "Все серверы"
                UiHelper.toast(activity, "Папка «$folderName» удалена")
                activity.refreshAll()
            }
            return
        }

        // есть серверы и другие папки — даём выбрать перенос или удаление
        val db = DialogDeleteFolderBinding.inflate(LayoutInflater.from(activity))
        var deleteAll = false
        setupSpinner(db.spTargetFolder, others)
        db.tvDeleteFolderTitle.text = "Удалить «$folderName»?"
        db.tvDeleteFolderSubtitle.text = "В папке ${inFolder.size} серв. Перенесите их или удалите вместе с папкой."
        db.tvDeleteAllWarning.text = "Все серверы из «$folderName» (${inFolder.size} шт.) и их напоминания будут удалены безвозвратно."

        fun updateMode() {
            setChipStyle(db.chipModeMove, !deleteAll)
            setChipStyle(db.chipModeDeleteAll, deleteAll)
            db.llMoveSection.visibility = if (deleteAll) View.GONE else View.VISIBLE
            db.tvDeleteAllWarning.visibility = if (deleteAll) View.VISIBLE else View.GONE
            db.btnDeleteFolderConfirm.text = if (deleteAll) "Удалить всё" else "Перенести и удалить"
        }

        db.chipModeMove.setOnClickListener { deleteAll = false; updateMode() }
        db.chipModeDeleteAll.setOnClickListener { deleteAll = true; updateMode() }
        updateMode()

        val dialog = UiHelper.showDialog(activity, db.root)
        db.btnDeleteFolderCancel.setOnClickListener { dialog.dismiss() }
        db.btnDeleteFolderConfirm.setOnClickListener {
            if (deleteAll) {
                removeServers(inFolder)
                prefs.deleteFolder(folderName, others[0])
                UiHelper.toast(activity, "Папка «$folderName» и ${inFolder.size} серв. удалены")
            } else {
                val target = others.getOrElse(db.spTargetFolder.selectedItemPosition) { others[0] }
                prefs.deleteFolder(folderName, target)
                NotificationHelper.rescheduleAll(activity)
                UiHelper.toast(activity, "Серверы перенесены в «$target»")
            }
            if (activity.selectedFolder.equals(folderName, true)) activity.selectedFolder = "Все серверы"
            dialog.dismiss()
            activity.refreshAll()
        }
    }

    fun confirmRenew(server: ServerItem, onConfirm: () -> Unit) {
        val cal = Calendar.getInstance()
        cal.timeInMillis = server.nextPaymentDate
        cal.add(Calendar.MONTH, 1)
        val msg = "Вы уверены? Дата следующей оплаты сдвинется:\n${UiHelper.formatDate(server.nextPaymentDate)} → ${UiHelper.formatDate(cal.timeInMillis)}"
        showConfirm(
            title = "Продлить на 1 месяц?",
            subtitle = "${server.folder} · ${server.location.ifBlank { "Без локации" }}",
            text = msg,
            btnText = "Продлить",
            onYes = onConfirm
        )
    }

    fun deleteServer(server: ServerItem) {
        showConfirm(
            title = "Удалить сервер?",
            subtitle = "${server.folder} · ${server.location.ifBlank { "Без локации" }}",
            text = "Сервер и все запланированные для него напоминания будут удалены.",
            btnText = "Удалить"
        ) {
            removeServers(listOf(server))
            activity.refreshAll()
        }
    }

    fun server(editing: ServerItem?) {
        val db = DialogAddServerBinding.inflate(LayoutInflater.from(activity))
        val folders = prefs.getFolders()
        val newFolderIdx = folders.size
        val customLocIdx = locations.lastIndex

        setupSpinner(db.spFolder, folders + "+ Создать новую папку") { pos ->
            db.llNewFolderWrap.visibility = if (pos == newFolderIdx) View.VISIBLE else View.GONE
        }
        setupSpinner(db.spLocation, locations) { pos ->
            db.llCustomLocationWrap.visibility = if (pos == customLocIdx) View.VISIBLE else View.GONE
        }

        // выбор дней напоминания
        val remindChips = listOf(
            db.chipRemindAuto5 to 5,
            db.chipRemind3 to 3,
            db.chipRemind1 to 1,
            db.chipRemind7 to 7,
            db.chipRemind14 to 14,
            db.chipRemind0 to 0
        )
        var remindDays = editing?.remindDaysBefore ?: 5
        if (remindChips.none { it.second == remindDays }) remindDays = 5

        fun updateRemind() {
            for ((chip, days) in remindChips) setChipStyle(chip, days == remindDays)
            db.tvRemindPreview.text = remindHint(remindDays)
        }
        for ((chip, days) in remindChips) {
            chip.setOnClickListener {
                remindDays = days
                updateRemind()
            }
        }
        updateRemind()

        var pickedMillis = editing?.nextPaymentDate ?: System.currentTimeMillis()
        db.etPaymentDate.setText(UiHelper.formatDate(pickedMillis))

        fun updatePriceHint() {
            val price = db.etPrice.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
            val code = currencyCodes.getOrElse(db.spCurrency.selectedItemPosition) { "RUB" }
            val hint = CurrencyHelper.formatReverseHint(price, code, prefs.getUsdRate(), prefs.getEurRate())
            db.tvPriceHint.text = hint
            db.tvPriceHint.visibility = if (hint.isNotEmpty()) View.VISIBLE else View.GONE
        }

        setupSpinner(db.spCurrency, currencyLabels) { updatePriceHint() }
        db.etPrice.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = updatePriceHint()
        })

        // если редактируем — заполняем поля
        if (editing != null) {
            val fIdx = folders.indexOfFirst { it.equals(editing.folder, true) }
            db.spFolder.setSelection(if (fIdx >= 0) fIdx else newFolderIdx)
            db.llNewFolderWrap.visibility = if (fIdx >= 0) View.GONE else View.VISIBLE
            if (fIdx < 0) db.etNewFolder.setText(editing.folder)

            val lIdx = locations.dropLast(1).indexOfFirst { it.equals(editing.location.trim(), true) }
            db.spLocation.setSelection(if (lIdx >= 0) lIdx else customLocIdx)
            db.llCustomLocationWrap.visibility = if (lIdx >= 0) View.GONE else View.VISIBLE
            if (lIdx < 0) db.etCustomLocation.setText(editing.location)

            db.etIp.setText(editing.ipAddress)
            db.etPassword.setText(editing.password)
            db.etPrice.setText(CurrencyHelper.formatNumber(editing.price).replace(" ", ""))
            val cIdx = currencyCodes.indexOfFirst { it.equals(editing.currency, true) }
            if (cIdx >= 0) db.spCurrency.setSelection(cIdx)
        } else {
            val cur = activity.selectedFolder
            val fIdx = if (cur != "Все серверы") folders.indexOfFirst { it.equals(cur, true) } else -1
            db.spFolder.setSelection(if (folders.isEmpty()) newFolderIdx else fIdx.coerceAtLeast(0))
            db.llNewFolderWrap.visibility = if (folders.isEmpty()) View.VISIBLE else View.GONE
        }
        updatePriceHint()

        db.etPaymentDate.setOnClickListener {
            val cal = Calendar.getInstance()
            cal.timeInMillis = pickedMillis
            DatePickerDialog(
                activity,
                { _, y, m, day ->
                    val next = Calendar.getInstance()
                    next.set(y, m, day, 10, 0, 0)
                    pickedMillis = next.timeInMillis
                    db.etPaymentDate.setText(UiHelper.formatDate(pickedMillis))
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        db.tvDialogTitle.text = if (editing == null) "Новый сервер" else "Редактирование сервера"
        db.btnDialogSave.text = if (editing == null) "Добавить" else "Сохранить"

        val dialog = UiHelper.showDialog(activity, db.root, withKeyboard = true)
        db.btnDialogCancel.setOnClickListener { dialog.dismiss() }
        db.btnDialogSave.setOnClickListener {
            val folder = if (db.spFolder.selectedItemPosition == newFolderIdx) {
                val n = db.etNewFolder.text.toString().trim()
                if (n.isEmpty() || n.equals("Все серверы", true)) {
                    db.etNewFolder.error = if (n.isEmpty()) "Введите название папки" else "Это системное название"
                    db.etNewFolder.requestFocus()
                    return@setOnClickListener
                }
                val existing = folders.firstOrNull { it.equals(n, true) }
                if (existing == null && !prefs.addFolder(n)) {
                    db.etNewFolder.error = "Некорректное название папки"
                    db.etNewFolder.requestFocus()
                    return@setOnClickListener
                }
                existing ?: n
            } else {
                folders[db.spFolder.selectedItemPosition.coerceIn(folders.indices)]
            }

            val location = if (db.spLocation.selectedItemPosition == customLocIdx) {
                val custom = db.etCustomLocation.text.toString().trim()
                if (custom.isEmpty()) {
                    db.etCustomLocation.error = "Укажите локацию"
                    db.etCustomLocation.requestFocus()
                    return@setOnClickListener
                }
                custom
            } else {
                locations[db.spLocation.selectedItemPosition.coerceIn(0, customLocIdx - 1)]
            }

            val price = db.etPrice.text.toString().replace(",", ".").toDoubleOrNull()
            if (price == null || price <= 0) {
                db.etPrice.error = "Введите цену"
                db.etPrice.requestFocus()
                return@setOnClickListener
            }

            val item = ServerItem(
                id = editing?.id ?: UUID.randomUUID().toString(),
                folder = folder,
                location = location,
                ipAddress = db.etIp.text.toString().trim(),
                password = db.etPassword.text.toString().trim(),
                price = price,
                currency = currencyCodes.getOrElse(db.spCurrency.selectedItemPosition) { "RUB" },
                nextPaymentDate = pickedMillis,
                remindDaysBefore = remindDays
            )
            if (editing == null) prefs.addServer(item) else prefs.updateServer(item)
            if (activity.selectedFolder != "Все серверы" && !activity.selectedFolder.equals(folder, true)) {
                activity.selectedFolder = folder
            }
            activity.askNotifPermission()
            NotificationHelper.scheduleServerReminders(activity, item)
            dialog.dismiss()
            activity.refreshAll()
        }
    }

    fun backup() {
        val db = DialogBackupBinding.inflate(LayoutInflater.from(activity))
        val dialog = UiHelper.showDialog(activity, db.root)
        db.btnBackupExport.setOnClickListener {
            dialog.dismiss()
            activity.openExport()
        }
        db.btnBackupImport.setOnClickListener {
            dialog.dismiss()
            activity.openImport()
        }
        db.btnBackupClose.setOnClickListener { dialog.dismiss() }
    }

    fun license(limitHit: Boolean = false, prefillKey: String = "") {
        val db = DialogLicenseBinding.inflate(LayoutInflater.from(activity))

        if (license.isPro()) {
            db.tvLicenseStatusBadge.visibility = View.VISIBLE
            db.tvLicenseStatusBadge.text = "★ PRO АКТИВЕН"
            db.tvLicenseStatusBadge.background = UiHelper.makeGoldBg(8f, d)
            db.tvLicenseStatusBadge.setTextColor(Color.parseColor("#18181B"))
            db.tvLicenseTitle.text = "Лицензия Pro активна"
            db.tvLicenseSubtitle.text = "Ограничение на количество серверов снято."
            db.llLicenseInputWrap.visibility = View.GONE
            db.tvLicenseKeyInfo.visibility = View.VISIBLE
            db.tvLicenseKeyInfo.text = "Ключ: ${license.getActiveKey().ifBlank { "—" }}"
            db.btnLicenseCancel.visibility = View.GONE
            db.btnLicenseConfirm.text = "Готово"

            val dialog = UiHelper.showDialog(activity, db.root)
            db.btnLicenseConfirm.setOnClickListener { dialog.dismiss() }
            return
        }

        db.tvLicenseStatusBadge.visibility = View.GONE
        db.tvLicenseTitle.text = "Активация Pro"
        db.tvLicenseSubtitle.text = if (limitHit) {
            "В бесплатном тарифе доступно до ${LicenseHelper.FREE_SERVER_LIMIT} серверов. Введите ключ Pro."
        } else {
            "Введите ключ лицензии Pro, чтобы добавлять неограниченное число серверов."
        }
        db.llLicenseInputWrap.visibility = View.VISIBLE
        db.tvLicenseKeyInfo.visibility = View.GONE
        db.btnLicenseCancel.visibility = View.VISIBLE
        db.btnLicenseConfirm.text = "Активировать"
        if (prefillKey.isNotEmpty()) db.etLicenseKey.setText(prefillKey)

        val dialog = UiHelper.showDialog(activity, db.root, withKeyboard = true)
        db.btnLicenseCancel.setOnClickListener { dialog.dismiss() }
        db.btnLicenseConfirm.setOnClickListener {
            if (license.activate(db.etLicenseKey.text.toString())) {
                UiHelper.toast(activity, "Лицензия Pro активирована")
                dialog.dismiss()
                activity.refreshAll()
            } else {
                db.etLicenseKey.error = "Неверный ключ лицензии"
                db.etLicenseKey.requestFocus()
            }
        }
    }
}