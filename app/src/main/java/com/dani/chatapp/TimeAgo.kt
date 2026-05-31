package com.dani.chatapp

import java.text.SimpleDateFormat
import java.util.*

object TimeAgo {
    fun getTimeAgo(time: Long): String {
        if (time <= 0) return "Offline"

        // Waktu sekarang di sisi server (estimasi)
        val nowOnServer = System.currentTimeMillis() + ChatService.serverClockOffset
        
        // Selisih durasi (selalu akurat karena keduanya adalah estimasi Server Time)
        val diff = if (time > nowOnServer) 0 else nowOnServer - time

        // Waktu untuk tampilan absolut disesuaikan ke jam lokal HP agar tidak terlihat di 'masa depan'
        // Jika server jam 00:59 dan HP jam 00:51, maka offset = +8 menit.
        // Event jam 00:59 server -> 00:59 - 8 = 00:51 (waktu lokal HP saat kejadian itu)
        val localDisplayTime = time - ChatService.serverClockOffset

        val cal = Calendar.getInstance().apply { timeInMillis = localDisplayTime }
        val nowCal = Calendar.getInstance().apply { timeInMillis = System.currentTimeMillis() }

        val isSameDay = cal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
                        cal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)

        val isYesterday = (nowCal.get(Calendar.DAY_OF_YEAR) - cal.get(Calendar.DAY_OF_YEAR) == 1 &&
                           cal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)) ||
                          (nowCal.get(Calendar.DAY_OF_YEAR) == 1 && cal.get(Calendar.DAY_OF_YEAR) > 360)

        return when {
            diff < 60 * 1000 -> "Baru saja"
            diff < 60 * 60 * 1000 -> "${diff / (60 * 1000)} menit yang lalu"
            diff < 12 * 60 * 60 * 1000 -> "${diff / (60 * 60 * 1000)} jam yang lalu"
            isSameDay -> {
                val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
                "Hari ini pukul ${sdf.format(Date(localDisplayTime))}"
            }
            isYesterday -> {
                val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
                "Kemarin pukul ${sdf.format(Date(localDisplayTime))}"
            }
            else -> {
                val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                sdf.format(Date(localDisplayTime))
            }
        }
    }

    // Versi pendek untuk daftar chat (Home)
    fun getChatListTime(time: Long): String {
        if (time <= 0) return ""
        val now = System.currentTimeMillis() + ChatService.serverClockOffset
        val cal = Calendar.getInstance().apply { timeInMillis = time }
        val nowCal = Calendar.getInstance().apply { timeInMillis = now }

        return when {
            cal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR) -> {
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(time))
            }
            (nowCal.get(Calendar.DAY_OF_YEAR) - cal.get(Calendar.DAY_OF_YEAR) == 1) -> "Kemarin"
            else -> SimpleDateFormat("dd/MM/yy", Locale.getDefault()).format(Date(time))
        }
    }
}
