package com.example.nodepay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// общие вспомогательные функции для всего приложения
object UiHelper {

    fun setupScreen(activity: AppCompatActivity, root: View, padDp: Int = 0) {
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        controller.isAppearanceLightStatusBars = true
        controller.isAppearanceLightNavigationBars = true

        val base = (padDp * activity.resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(base + bars.left, base + bars.top, base + bars.right, base + bars.bottom)
            insets
        }
    }

    fun makeBg(bgHex: String, radiusDp: Float, density: Float, strokeHex: String? = null): GradientDrawable {
        val bg = GradientDrawable()
        bg.cornerRadius = radiusDp * density
        bg.setColor(Color.parseColor(bgHex))
        if (strokeHex != null) {
            bg.setStroke(density.toInt(), Color.parseColor(strokeHex))
        }
        return bg
    }

    fun makeGoldBg(radiusDp: Float, density: Float): GradientDrawable {
        val colors = intArrayOf(
            Color.parseColor("#FDE68A"),
            Color.parseColor("#F5B82E"),
            Color.parseColor("#D4950D")
        )
        val bg = GradientDrawable(GradientDrawable.Orientation.TL_BR, colors)
        bg.cornerRadius = radiusDp * density
        bg.setStroke(density.toInt(), Color.parseColor("#B7791F"))
        return bg
    }

    fun showDialog(activity: AppCompatActivity, view: View, withKeyboard: Boolean = false): AlertDialog {
        val dialog = AlertDialog.Builder(activity).setView(view).create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.show()
        dialog.window?.let { w ->
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            if (withKeyboard) {
                w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            }
            val width = (activity.resources.displayMetrics.widthPixels * 0.94f).toInt()
            w.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
        }
        return dialog
    }

    fun formatDate(millis: Long): String {
        return SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(millis))
    }

    fun daysLeft(targetMillis: Long): Int {
        fun startOfDay(time: Long): Long {
            val cal = Calendar.getInstance()
            cal.timeInMillis = time
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
        val diff = startOfDay(targetMillis) - startOfDay(System.currentTimeMillis())
        return (diff / 86_400_000.0).roundToInt()
    }

    fun copyText(context: Context, label: String, text: String, msg: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        toast(context, msg)
    }

    fun toast(context: Context, text: String, long: Boolean = false) {
        val dur = if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        Toast.makeText(context, text, dur).show()
    }
}