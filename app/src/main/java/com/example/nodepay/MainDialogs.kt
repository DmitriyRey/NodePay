package com.example.nodepay

import android.app.DatePickerDialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.nodepay.databinding.DialogAddFolderBinding
import com.example.nodepay.databinding.DialogAddServerBinding
import com.example.nodepay.databinding.DialogBackupBinding
import com.example.nodepay.databinding.DialogDeleteFolderBinding
import com.example.nodepay.databinding.DialogLicenseBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.UUID

internal fun View.setPill(bgHex: String, radiusDp: Float, density: Float, strokeHex: String? = null) {
    background = GradientDrawable().apply {
        cornerRadius = radiusDp * density
        setColor(Color.parseColor(bgHex))
        if (strokeHex != null) setStroke((1f * density).toInt(), Color.parseColor(strokeHex))
    }
}

internal fun View.setGoldPill(radiusDp: Float, density: Float) {
    background = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(
            Color.parseColor("#FDE68A"),
            Color.parseColor("#F5B82E"),
            Color.parseColor("#D4950D")
        )
    ).apply {
        cornerRadius = radiusDp * density
        setStroke((1f * density).toInt(), Color.parseColor("#B7791F"))
    }
}

class MainDialogs(
    private val activity: AppCompatActivity,
    private val prefs: PrefsHelper,
    private val license: LicenseHelper,
    private val dateFmt: SimpleDateFormat,
    private val getSelectedFolder: () -> String,
    private val setSelectedFolder: (String) -> Unit,
    private val onChanged: () -> Unit,
    private val onExport: () -> Unit,
    private val onImport: () -> Unit,
    private val onNeedNotifPermission: () -> Unit
) {
    private val d: Float get() = activity.resources.displayMetrics.density
    private val currencies = listOf("RUB" to "RUB ₽", "USD" to "USD $", "EUR" to "EUR €")
    private val locations = listOf(
        "Россия", "Нидерланды", "Германия", "Финляндия", "Швеция", "Польша",
        "Эстония", "Латвия", "Литва", "Великобритания", "Франция", "США",
        "Казахстан", "Турция", "Другое"
    )

    private fun AlertDialog.showCard(resize: Boolean = false) {
        val w = window
        w?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        show()
        if (w != null) {
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            if (resize) w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            w.setLayout(
                (activity.resources.displayMetrics.widthPixels * 0.94f).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT
            )
        }
    }

    private fun Spinner.bind(items: List<String>) {
        adapter = ArrayAdapter(activity, R.layout.item_spinner, items).apply {
            setDropDownViewResource(R.layout.item_spinner_dropdown)
        }
    }

    private fun Spinner.onSelect(block: (Int) -> Unit) {
        onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) = block(pos)
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
    }

    private fun EditText.onChange(block: () -> Unit) {
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = block()
        })
    }

    private fun TextView.toggleStyle(active: Boolean) {
        if (active) setPill("#09090B", 10f, d) else setPill("#FAFAFA", 10f, d, "#D4D4D8")
        setTextColor(if (active) Color.WHITE else Color.parseColor("#27272A"))
    }

    private fun wipeServers(list: List<ServerItem>) {
        list.forEach {
            NotificationHelper.cancelServerReminders(activity, it.id)
            prefs.deleteServer(it.id)
        }
    }

    private fun resetFolderIfMatches(name: String) {
        if (getSelectedFolder().equals(name, ignoreCase = true)) setSelectedFolder("Все серверы")
    }

    private fun toast(msg: String) = Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()

    fun addFolder() {
        val db = DialogAddFolderBinding.inflate(LayoutInflater.from(activity))
        val dialog = AlertDialog.Builder(activity).setView(db.root).create()
        db.btnAddFolderCancel.setOnClickListener { dialog.dismiss() }
        db.btnAddFolderSave.setOnClickListener {
            val name = db.etNewFolderName.text.toString().trim()
            when {
                name.isEmpty() -> db.etNewFolderName.error = "Введите название папки"
                name.equals("Все серверы", true) -> db.etNewFolderName.error = "Это системное название"
                prefs.addFolder(name) -> { dialog.dismiss(); onChanged() }
                else -> db.etNewFolderName.error = "Такая папка уже существует"
            }
        }
        dialog.showCard(resize = true)
    }

    fun deleteFolder(folderName: String) {
        val others = prefs.getFolders().filter { !it.equals(folderName, true) }
        val inFolder = prefs.getServers().filter { it.folder.equals(folderName, true) }
        if (others.isEmpty() && inFolder.isEmpty()) {
            toast("Нельзя удалить последнюю папку"); return
        }

        val db = DialogDeleteFolderBinding.inflate(LayoutInflater.from(activity))
        var deleteAll = others.isEmpty()
        if (others.isNotEmpty()) db.spTargetFolder.bind(others)

        fun renderMode() {
            db.chipModeMove.toggleStyle(!deleteAll)
            db.chipModeDeleteAll.toggleStyle(deleteAll)
            db.llMoveSection.visibility = if (deleteAll) View.GONE else View.VISIBLE
            db.tvDeleteAllWarning.visibility = if (deleteAll) View.VISIBLE else View.GONE
            db.tvDeleteAllWarning.text = "Все серверы из «$folderName» (${inFolder.size} шт.) и их напоминания будут удалены безвозвратно."
            db.btnDeleteFolderConfirm.text = if (deleteAll) "Удалить всё" else "Перенести и удалить"
        }

        when {
            others.isEmpty() || inFolder.isEmpty() -> {
                db.llModeSwitch.visibility = View.GONE
                db.llMoveSection.visibility = View.GONE
                db.tvDeleteAllWarning.visibility = View.VISIBLE
                if (others.isEmpty()) {
                    db.tvDeleteFolderTitle.text = "Очистить «$folderName»?"
                    db.tvDeleteFolderSubtitle.text = "Это последняя папка — сама она останется, но все серверы внутри будут удалены."
                    db.tvDeleteAllWarning.text = "Будет удалено серверов: ${inFolder.size}. Напоминания для них также будут отключены."
                    db.btnDeleteFolderConfirm.text = "Очистить папку"
                } else {
                    db.tvDeleteFolderTitle.text = "Удалить «$folderName»?"
                    db.tvDeleteFolderSubtitle.text = "В этой папке пока нет серверов."
                    db.tvDeleteAllWarning.text = "Папка «$folderName» будет удалена."
                    db.btnDeleteFolderConfirm.text = "Удалить папку"
                }
            }
            else -> {
                db.tvDeleteFolderTitle.text = "Удалить «$folderName»?"
                db.tvDeleteFolderSubtitle.text = "В папке ${inFolder.size} серв. Перенесите их или удалите вместе с папкой."
                db.chipModeMove.setOnClickListener { deleteAll = false; renderMode() }
                db.chipModeDeleteAll.setOnClickListener { deleteAll = true; renderMode() }
                renderMode()
            }
        }

        val dialog = AlertDialog.Builder(activity).setView(db.root).create()
        db.btnDeleteFolderCancel.setOnClickListener { dialog.dismiss() }
        db.btnDeleteFolderConfirm.setOnClickListener {
            when {
                others.isEmpty() -> {
                    wipeServers(inFolder)
                    toast("Удалено серверов: ${inFolder.size}")
                }
                inFolder.isEmpty() -> {
                    prefs.deleteFolder(folderName, others[0]); resetFolderIfMatches(folderName)
                    toast("Папка «$folderName» удалена")
                }
                deleteAll -> {
                    wipeServers(inFolder)
                    prefs.deleteFolder(folderName, others[0]); resetFolderIfMatches(folderName)
                    toast("Папка «$folderName» и ${inFolder.size} серв. удалены")
                }
                else -> {
                    val target = others[db.spTargetFolder.selectedItemPosition.takeIf { it in others.indices } ?: 0]
                    prefs.deleteFolder(folderName, target)
                    NotificationHelper.rescheduleAll(activity); resetFolderIfMatches(folderName)
                    toast("Серверы перенесены в «$target»")
                }
            }
            dialog.dismiss(); onChanged()
        }
        dialog.showCard()
    }

    fun confirmRenew(server: ServerItem, onConfirm: () -> Unit) {
        val nextDate = Calendar.getInstance().apply {
            timeInMillis = server.nextPaymentDate
            add(Calendar.MONTH, 1)
        }.timeInMillis

        val db = DialogDeleteFolderBinding.inflate(LayoutInflater.from(activity))
        db.tvDeleteFolderTitle.text = "Продлить на 1 месяц?"
        db.tvDeleteFolderSubtitle.text = "${server.folder} · ${server.location.ifBlank { "Без локации" }}"
        db.llModeSwitch.visibility = View.GONE
        db.llMoveSection.visibility = View.GONE
        db.tvDeleteAllWarning.visibility = View.VISIBLE
        db.tvDeleteAllWarning.text =
            "Вы уверены? Дата следующей оплаты сдвинется:\n${dateFmt.format(Date(server.nextPaymentDate))} → ${dateFmt.format(Date(nextDate))}"
        db.btnDeleteFolderConfirm.text = "Продлить"

        val dialog = AlertDialog.Builder(activity).setView(db.root).create()
        db.btnDeleteFolderCancel.setOnClickListener { dialog.dismiss() }
        db.btnDeleteFolderConfirm.setOnClickListener {
            dialog.dismiss()
            onConfirm()
        }
        dialog.showCard()
    }

    fun server(editing: ServerItem?) {
        val db = DialogAddServerBinding.inflate(LayoutInflater.from(activity))
        val folders = prefs.getFolders()
        val newFolderIdx = folders.size
        val customLocIdx = locations.lastIndex

        db.spFolder.bind(folders + "+ Создать новую папку")
        db.spLocation.bind(locations)
        db.spCurrency.bind(currencies.map { it.second })

        db.spFolder.onSelect { db.llNewFolderWrap.visibility = if (it == newFolderIdx) View.VISIBLE else View.GONE }
        db.spLocation.onSelect { db.llCustomLocationWrap.visibility = if (it == customLocIdx) View.VISIBLE else View.GONE }

        val remindMap = listOf(
            5 to (db.chipRemindAuto5 to "Авторасписание (10:00): за 5 дн., за 3 дн., за 1 дн. и в день оплаты"),
            3 to (db.chipRemind3 to "Авторасписание (10:00): за 3 дн., за 1 дн. и в день оплаты"),
            1 to (db.chipRemind1 to "Расписание (10:00): за 1 дн. и в день оплаты"),
            7 to (db.chipRemind7 to "Авторасписание (10:00): за 7 дн., 5 дн., 3 дн., 1 дн. и в день оплаты"),
            14 to (db.chipRemind14 to "Авторасписание (10:00): за 14 дн., 5 дн., 3 дн., 1 дн. и в день оплаты"),
            0 to (db.chipRemind0 to "Только в день оплаты в 10:00")
        )
        var remindDays = editing?.remindDaysBefore?.takeIf { r -> remindMap.any { it.first == r } } ?: 5
        fun renderRemind() {
            remindMap.forEach { (days, pair) -> pair.first.toggleStyle(days == remindDays) }
            db.tvRemindPreview.text = remindMap.first { it.first == remindDays }.second.second
        }
        remindMap.forEach { (days, pair) -> pair.first.setOnClickListener { remindDays = days; renderRemind() } }
        renderRemind()

        var pickedMillis = editing?.nextPaymentDate ?: System.currentTimeMillis()
        db.etPaymentDate.setText(dateFmt.format(Date(pickedMillis)))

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
            val cIdx = currencies.indexOfFirst { it.first.equals(editing.currency, true) }
            if (cIdx >= 0) db.spCurrency.setSelection(cIdx)
        } else {
            val cur = getSelectedFolder()
            val fIdx = if (cur != "Все серверы") folders.indexOfFirst { it.equals(cur, true) } else -1
            db.spFolder.setSelection(if (folders.isEmpty()) newFolderIdx else fIdx.coerceAtLeast(0))
            db.llNewFolderWrap.visibility = if (folders.isEmpty()) View.VISIBLE else View.GONE
        }

        fun updateHint() {
            val p = db.etPrice.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
            val code = currencies.getOrNull(db.spCurrency.selectedItemPosition)?.first ?: "RUB"
            val usd = prefs.getUsdRate()
            val eur = prefs.getEurRate()
            val hint = if (code == "RUB" && p > 0 && usd > 0) {
                val base = "≈ ${CurrencyHelper.formatNumber(p / usd)} $"
                if (eur > 0) "$base · ${CurrencyHelper.formatNumber(p / eur)} €" else base
            } else {
                CurrencyHelper.formatReverseHint(p, code, usd, eur)
            }
            db.tvPriceHint.text = hint
            db.tvPriceHint.visibility = if (hint.isNotEmpty()) View.VISIBLE else View.GONE
        }
        db.etPrice.onChange(::updateHint)
        db.spCurrency.onSelect { updateHint() }
        updateHint()

        db.etPaymentDate.setOnClickListener {
            val cal = Calendar.getInstance().apply { timeInMillis = pickedMillis }
            DatePickerDialog(activity, { _, y, m, day ->
                pickedMillis = Calendar.getInstance().apply { set(y, m, day, 10, 0, 0) }.timeInMillis
                db.etPaymentDate.setText(dateFmt.format(Date(pickedMillis)))
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }

        db.tvDialogTitle.text = if (editing == null) "Новый сервер" else "Редактирование сервера"
        db.btnDialogSave.text = if (editing == null) "Добавить" else "Сохранить"

        val dialog = AlertDialog.Builder(activity).setView(db.root).create()
        db.btnDialogCancel.setOnClickListener { dialog.dismiss() }
        db.btnDialogSave.setOnClickListener {
            val chosenFolder = if (db.spFolder.selectedItemPosition == newFolderIdx) {
                val n = db.etNewFolder.text.toString().trim()
                if (n.isEmpty() || n.equals("Все серверы", true)) {
                    db.etNewFolder.error = if (n.isEmpty()) "Введите название папки" else "Это системное название"
                    db.etNewFolder.requestFocus(); return@setOnClickListener
                }
                folders.firstOrNull { it.equals(n, true) } ?: run {
                    if (!prefs.addFolder(n)) {
                        db.etNewFolder.error = "Некорректное название папки"
                        db.etNewFolder.requestFocus(); return@setOnClickListener
                    }
                    n
                }
            } else folders[db.spFolder.selectedItemPosition.coerceIn(folders.indices)]

            val location = if (db.spLocation.selectedItemPosition == customLocIdx) {
                db.etCustomLocation.text.toString().trim().ifEmpty {
                    db.etCustomLocation.error = "Укажите локацию"
                    db.etCustomLocation.requestFocus(); return@setOnClickListener
                }
            } else locations[db.spLocation.selectedItemPosition.coerceIn(0, customLocIdx - 1)]

            val price = db.etPrice.text.toString().replace(",", ".").toDoubleOrNull()?.takeIf { it > 0 } ?: run {
                db.etPrice.error = "Введите цену"; db.etPrice.requestFocus(); return@setOnClickListener
            }

            val item = ServerItem(
                id = editing?.id ?: UUID.randomUUID().toString(),
                folder = chosenFolder,
                location = location,
                ipAddress = db.etIp.text.toString().trim(),
                password = db.etPassword.text.toString().trim(),
                price = price,
                currency = currencies.getOrNull(db.spCurrency.selectedItemPosition)?.first ?: "RUB",
                nextPaymentDate = pickedMillis,
                remindDaysBefore = remindDays
            )
            if (editing == null) prefs.addServer(item) else prefs.updateServer(item)
            if (getSelectedFolder() != "Все серверы" && !getSelectedFolder().equals(chosenFolder, true)) {
                setSelectedFolder(chosenFolder)
            }
            onNeedNotifPermission()
            NotificationHelper.scheduleServerReminders(activity, item)
            dialog.dismiss(); onChanged()
        }
        dialog.showCard(resize = true)
    }

    fun deleteServer(server: ServerItem) {
        val db = DialogDeleteFolderBinding.inflate(LayoutInflater.from(activity))
        db.tvDeleteFolderTitle.text = "Удалить сервер?"
        db.tvDeleteFolderSubtitle.text = "${server.folder} · ${server.location.ifBlank { "Без локации" }}"
        db.llModeSwitch.visibility = View.GONE
        db.llMoveSection.visibility = View.GONE
        db.tvDeleteAllWarning.visibility = View.VISIBLE
        db.tvDeleteAllWarning.text = "Сервер и все запланированные для него напоминания будут удалены."
        db.btnDeleteFolderConfirm.text = "Удалить"

        val dialog = AlertDialog.Builder(activity).setView(db.root).create()
        db.btnDeleteFolderCancel.setOnClickListener { dialog.dismiss() }
        db.btnDeleteFolderConfirm.setOnClickListener {
            wipeServers(listOf(server)); dialog.dismiss(); onChanged()
        }
        dialog.showCard()
    }

    fun backup() {
        val db = DialogBackupBinding.inflate(LayoutInflater.from(activity))
        val dialog = AlertDialog.Builder(activity).setView(db.root).create()
        db.btnBackupExport.setOnClickListener {
            dialog.dismiss()
            onExport()
        }
        db.btnBackupImport.setOnClickListener {
            dialog.dismiss()
            onImport()
        }
        db.btnBackupClose.setOnClickListener { dialog.dismiss() }
        dialog.showCard()
    }

    fun license(limitHit: Boolean = false) {
        val db = DialogLicenseBinding.inflate(LayoutInflater.from(activity))
        val dialog = AlertDialog.Builder(activity).setView(db.root).create()

        if (license.isPro()) {
            db.tvLicenseStatusBadge.visibility = View.VISIBLE
            db.tvLicenseStatusBadge.text = "★ PRO АКТИВЕН"
            db.tvLicenseStatusBadge.setGoldPill(8f, d)
            db.tvLicenseStatusBadge.setTextColor(Color.parseColor("#18181B"))
            db.tvLicenseTitle.text = "Лицензия Pro активна"
            db.tvLicenseSubtitle.text = "Ограничение на количество серверов снято."
            db.llLicenseInputWrap.visibility = View.GONE
            db.tvLicenseKeyInfo.visibility = View.VISIBLE
            db.tvLicenseKeyInfo.text = "Ключ: ${license.getActiveKey().ifBlank { "—" }}"
            db.btnLicenseCancel.visibility = View.GONE
            db.btnLicenseConfirm.text = "Готово"
            db.btnLicenseConfirm.setOnClickListener { dialog.dismiss() }
            dialog.showCard()
        } else {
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

            db.btnLicenseCancel.setOnClickListener { dialog.dismiss() }
            db.btnLicenseConfirm.setOnClickListener {
                if (license.activate(db.etLicenseKey.text.toString())) {
                    toast("Лицензия Pro активирована")
                    dialog.dismiss()
                    onChanged()
                } else {
                    db.etLicenseKey.error = "Неверный ключ лицензии"
                    db.etLicenseKey.requestFocus()
                }
            }
            dialog.showCard(resize = true)
        }
    }
}