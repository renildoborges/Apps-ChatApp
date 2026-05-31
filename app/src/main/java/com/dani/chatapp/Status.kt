package com.dani.chatapp

import java.io.Serializable

data class Status(
    val id: Int = 0,
    val userEmail: String,
    val username: String,
    val userProfile: String?,
    val mediaUrl: String, // Base64 atau Path gambar
    val caption: String,
    val timestamp: Long,
    val type: String = "image" // "image" atau "video"
) : Serializable {
    
    // Fungsi pembantu untuk mengecek apakah status sudah expired (24 jam)
    fun isExpired(): Boolean {
        val twentyFourHoursInMillis = 24 * 60 * 60 * 1000
        return (System.currentTimeMillis() - timestamp) > twentyFourHoursInMillis
    }
}
