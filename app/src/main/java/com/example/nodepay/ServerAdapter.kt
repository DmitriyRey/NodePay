package com.example.nodepay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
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
import kotlin.math.roundToInt

class ServerAdapter(
    private var items: List<ServerItem>,
    private var usdRate: Double,
    private var eurRate: Double,
    private val onPayMonth: (ServerItem) -> Unit,
    private val onEdit: (ServerItem) -> Unit,
    private val onDelete: (ServerItem) -> Unit
) : RecyclerView.Adapter<ServerAdapter.ServerViewHolder>() {

    private val dateFmt = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
    private val revealedPasswords = mutableSetOf<String>()

    inner class ServerViewHolder(val b: ItemServerBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ServerViewHolder {
        val binding = ItemServerBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ServerViewHolder(binding)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: ServerViewHolder, position: Int) {
        val item = items[position]
        val b = holder.b
        val ctx = b.root.context
        val d = ctx.resources.displayMetrics.density

        b.tvFolder.text = item.folder
        b.tvLocation.text = item.location.ifBlank { "Без локации" }
        b.tvIp.text = item.ipAddress.ifBlank { "IP не указан" }

        b.tvIp.setOnClickListener {
            if (item.ipAddress.isNotBlank()) copyText(ctx, "IP", item.ipAddress, "IP скопирован")
        }

        val currCode = item.currency.uppercase(Locale.getDefault())
        val sym = when (currCode) {
            "USD" -> "$"
            "EUR" -> "€"
            else -> "₽"
        }
        b.tvPrice.text = "${CurrencyHelper.formatNumber(item.price)} $sym"

        when {
            currCode == "RUB" && usdRate > 0 -> {
                val usd = item.price / usdRate
                b.tvPriceRub.text = "≈ ${CurrencyHelper.formatNumber(usd)} $"
                b.tvPriceRub.visibility = View.VISIBLE
            }
            currCode != "RUB" && (usdRate > 0 || eurRate > 0) -> {
                val rub = CurrencyHelper.toRub(item.price, currCode, usdRate, eurRate)
                b.tvPriceRub.text = "≈ ${CurrencyHelper.formatNumber(rub)} ₽"
                b.tvPriceRub.visibility = View.VISIBLE
            }
            else -> {
                b.tvPriceRub.visibility = View.GONE
            }
        }

        b.tvNextDate.text = "Оплата до ${dateFmt.format(Date(item.nextPaymentDate))}"

        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val payDay = Calendar.getInstance().apply {
            timeInMillis = item.nextPaymentDate
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val daysLeft = ((payDay.timeInMillis - today.timeInMillis) / 86_400_000.0).roundToInt()

        val badgeBg = GradientDrawable().apply { cornerRadius = 10f * d }
        when {
            daysLeft < 0 -> {
                b.tvDaysLeft.text = "Просрочен ${-daysLeft} дн."
                badgeBg.setColor(Color.parseColor("#09090B"))
                b.tvDaysLeft.setTextColor(Color.WHITE)
            }
            daysLeft == 0 -> {
                b.tvDaysLeft.text = "Сегодня"
                badgeBg.setColor(Color.parseColor("#09090B"))
                b.tvDaysLeft.setTextColor(Color.WHITE)
            }
            daysLeft <= 5 -> {
                b.tvDaysLeft.text = "Через $daysLeft дн."
                badgeBg.setColor(Color.parseColor("#27272A"))
                b.tvDaysLeft.setTextColor(Color.WHITE)
            }
            else -> {
                b.tvDaysLeft.text = "Через $daysLeft дн."
                badgeBg.setColor(Color.parseColor("#F4F4F5"))
                badgeBg.setStroke((1f * d).toInt(), Color.parseColor("#E4E4E7"))
                b.tvDaysLeft.setTextColor(Color.parseColor("#27272A"))
            }
        }
        b.tvDaysLeft.background = badgeBg

        if (item.password.isBlank()) {
            b.llPasswordRow.visibility = View.GONE
        } else {
            b.llPasswordRow.visibility = View.VISIBLE
            val isShown = item.id in revealedPasswords
            b.tvPassword.text = if (isShown) item.password else "••••••••"
            b.btnTogglePassword.text = if (isShown) "Скрыть" else "Показать"

            b.btnTogglePassword.setOnClickListener {
                if (item.id in revealedPasswords) {
                    revealedPasswords.remove(item.id)
                } else {
                    revealedPasswords.add(item.id)
                }
                val pos = holder.bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION) notifyItemChanged(pos)
            }
            b.btnCopyPassword.setOnClickListener {
                copyText(ctx, "Password", item.password, "Пароль скопирован")
            }
        }

        b.btnPayMonth.cornerRadius = (22f * d).toInt()

        b.btnPayMonth.setOnClickListener { onPayMonth(item) }
        b.btnEdit.setOnClickListener { onEdit(item) }
        b.btnDelete.setOnClickListener { onDelete(item) }
    }

    fun updateData(newItems: List<ServerItem>, newUsd: Double, newEur: Double) {
        items = newItems
        usdRate = newUsd
        eurRate = newEur
        notifyDataSetChanged()
    }

    private fun copyText(ctx: Context, label: String, text: String, toastMsg: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(ctx, toastMsg, Toast.LENGTH_SHORT).show()
    }
}