package com.example.nodepay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.example.nodepay.databinding.ItemServerBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ServerAdapter(
    private val onEditClick: (ServerItem) -> Unit,
    private val onDeleteClick: (ServerItem) -> Unit
) : RecyclerView.Adapter<ServerAdapter.ServerViewHolder>() {

    private var servers: List<ServerItem> = ArrayList()
    // сюда складываем id серверов у которых раскрыт пароль
    private val shownPasswords = ArrayList<String>()
    private var usdRate: Double = 0.0
    private var eurRate: Double = 0.0
    private val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())

    class ServerViewHolder(val binding: ItemServerBinding) :
        RecyclerView.ViewHolder(binding.root)

    fun updateServers(newServers: List<ServerItem>) {
        servers = newServers
        notifyDataSetChanged()
    }

    fun updateRates(usd: Double, eur: Double) {
        usdRate = usd
        eurRate = eur
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ServerViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val binding = ItemServerBinding.inflate(inflater, parent, false)
        return ServerViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ServerViewHolder, position: Int) {
        val s = servers[position]
        val b = holder.binding
        val ctx = holder.itemView.context

        b.tvLocation.text = s.location
        b.tvFolderBadge.text = s.folder
        b.tvIp.text = "IP: " + s.ipAddress

        b.tvCopyIp.setOnClickListener {
            copyText(ctx, "IP-адрес", s.ipAddress)
        }

        if (s.password.isEmpty()) {
            b.llPasswordRow.visibility = View.GONE
        } else {
            b.llPasswordRow.visibility = View.VISIBLE
            val opened = shownPasswords.contains(s.id)
            if (opened) {
                b.tvPassword.text = "Пароль: " + s.password
                b.tvTogglePassword.text = "Скрыть"
            } else {
                b.tvPassword.text = "Пароль: ••••••••"
                b.tvTogglePassword.text = "Показать"
            }

            b.tvTogglePassword.setOnClickListener {
                if (shownPasswords.contains(s.id)) {
                    shownPasswords.remove(s.id)
                } else {
                    shownPasswords.add(s.id)
                }
                notifyDataSetChanged()
            }

            b.tvCopyPassword.setOnClickListener {
                copyText(ctx, "Пароль", s.password)
            }
        }

        var symbol = "₽"
        if (s.currency == "USD") {
            symbol = "$"
        } else if (s.currency == "EUR") {
            symbol = "€"
        }

        b.tvPrice.text = formatPrice(s.price) + " " + symbol

        if (s.currency == "RUB") {
            b.tvPriceRubHint.visibility = View.GONE
        } else {
            b.tvPriceRubHint.visibility = View.VISIBLE
            var rubValue = 0.0
            if (s.currency == "USD" && usdRate > 0) {
                rubValue = s.price * usdRate
            } else if (s.currency == "EUR" && eurRate > 0) {
                rubValue = s.price * eurRate
            }

            if (rubValue > 0) {
                b.tvPriceRubHint.text = "≈ " + formatPrice(rubValue) + " ₽ по курсу ЦБ"
            } else {
                b.tvPriceRubHint.text = "Нет курса ЦБ для пересчета"
            }
        }

        b.tvNextDate.text = "Оплата: " + dateFormat.format(Date(s.nextPaymentDate))

        // если стоит 0 значит включено авто-напоминание (за 5, 3 и 1 день)
        var warnDays = s.remindDaysBefore
        if (warnDays == 0) {
            warnDays = 5
        }

        val daysLeft = getDaysLeft(s.nextPaymentDate)
        if (daysLeft < 0) {
            b.tvDaysLeft.text = "Просрочено на " + (-daysLeft) + " дн."
            b.tvDaysLeft.setTextColor(Color.parseColor("#C62828"))
        } else if (daysLeft == 0) {
            b.tvDaysLeft.text = "Оплата сегодня!"
            b.tvDaysLeft.setTextColor(Color.parseColor("#C62828"))
        } else if (daysLeft <= warnDays) {
            b.tvDaysLeft.text = "Осталось " + daysLeft + " дн. (скоро)"
            b.tvDaysLeft.setTextColor(Color.parseColor("#E65100"))
        } else {
            b.tvDaysLeft.text = "Осталось " + daysLeft + " дн."
            b.tvDaysLeft.setTextColor(Color.parseColor("#2E7D32"))
        }

        b.tvEditServer.setOnClickListener {
            onEditClick(s)
        }

        b.tvDeleteServer.setOnClickListener {
            onDeleteClick(s)
        }
    }

    override fun getItemCount(): Int {
        return servers.size
    }

    private fun getDaysLeft(targetMillis: Long): Int {
        val today = Calendar.getInstance()
        today.set(Calendar.HOUR_OF_DAY, 0)
        today.set(Calendar.MINUTE, 0)
        today.set(Calendar.SECOND, 0)
        today.set(Calendar.MILLISECOND, 0)

        val target = Calendar.getInstance()
        target.timeInMillis = targetMillis
        target.set(Calendar.HOUR_OF_DAY, 0)
        target.set(Calendar.MINUTE, 0)
        target.set(Calendar.SECOND, 0)
        target.set(Calendar.MILLISECOND, 0)

        val diff = target.timeInMillis - today.timeInMillis
        return Math.round(diff / 86400000.0).toInt()
    }

    private fun formatPrice(value: Double): String {
        val rounded = Math.round(value * 100.0) / 100.0
        if (rounded % 1.0 == 0.0) {
            return rounded.toInt().toString()
        }
        return rounded.toString()
    }

    private fun copyText(ctx: Context, label: String, text: String) {
        val cb = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(ctx, "$label скопирован", Toast.LENGTH_SHORT).show()
    }
}