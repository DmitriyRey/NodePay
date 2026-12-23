package com.example.nodepay

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.nodepay.databinding.ItemServerBinding
import java.util.Locale

class ServerAdapter(
    private var items: List<ServerItem>,
    private var usdRate: Double,
    private var eurRate: Double,
    private val onPayMonth: (ServerItem) -> Unit,
    private val onEdit: (ServerItem) -> Unit,
    private val onDelete: (ServerItem) -> Unit
) : RecyclerView.Adapter<ServerAdapter.ServerViewHolder>() {

    private val revealedIds = mutableSetOf<String>()

    class ServerViewHolder(val b: ItemServerBinding) : RecyclerView.ViewHolder(b.root)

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
            if (item.ipAddress.isNotBlank()) UiHelper.copyText(ctx, "IP", item.ipAddress, "IP скопирован")
        }

        val curr = item.currency.uppercase(Locale.getDefault())
        b.tvPrice.text = CurrencyHelper.formatPrice(item.price, curr)
        when {
            curr == "RUB" && usdRate > 0 -> {
                b.tvPriceRub.text = "≈ ${CurrencyHelper.formatNumber(item.price / usdRate)} $"
                b.tvPriceRub.visibility = View.VISIBLE
            }
            curr != "RUB" && (usdRate > 0 || eurRate > 0) -> {
                val rub = CurrencyHelper.toRub(item.price, curr, usdRate, eurRate)
                b.tvPriceRub.text = "≈ ${CurrencyHelper.formatNumber(rub)} ₽"
                b.tvPriceRub.visibility = View.VISIBLE
            }
            else -> b.tvPriceRub.visibility = View.GONE
        }

        b.tvNextDate.text = "Оплата до ${UiHelper.formatDate(item.nextPaymentDate)}"

        val days = UiHelper.daysLeft(item.nextPaymentDate)
        when {
            days < 0 -> {
                b.tvDaysLeft.text = "Просрочен ${-days} дн."
                b.tvDaysLeft.background = UiHelper.makeBg("#09090B", 10f, d)
                b.tvDaysLeft.setTextColor(Color.WHITE)
            }
            days == 0 -> {
                b.tvDaysLeft.text = "Сегодня"
                b.tvDaysLeft.background = UiHelper.makeBg("#09090B", 10f, d)
                b.tvDaysLeft.setTextColor(Color.WHITE)
            }
            days <= 5 -> {
                b.tvDaysLeft.text = "Через $days дн."
                b.tvDaysLeft.background = UiHelper.makeBg("#27272A", 10f, d)
                b.tvDaysLeft.setTextColor(Color.WHITE)
            }
            else -> {
                b.tvDaysLeft.text = "Через $days дн."
                b.tvDaysLeft.background = UiHelper.makeBg("#F4F4F5", 10f, d, "#E4E4E7")
                b.tvDaysLeft.setTextColor(Color.parseColor("#27272A"))
            }
        }

        if (item.password.isBlank()) {
            b.llPasswordRow.visibility = View.GONE
        } else {
            b.llPasswordRow.visibility = View.VISIBLE
            val shown = item.id in revealedIds
            b.tvPassword.text = if (shown) item.password else "••••••••"
            b.btnTogglePassword.text = if (shown) "Скрыть" else "Показать"
            b.btnTogglePassword.setOnClickListener {
                if (item.id in revealedIds) revealedIds.remove(item.id) else revealedIds.add(item.id)
                val pos = holder.bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION) notifyItemChanged(pos)
            }
            b.btnCopyPassword.setOnClickListener {
                UiHelper.copyText(ctx, "Password", item.password, "Пароль скопирован")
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
}