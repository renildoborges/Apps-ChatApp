package com.dani.chatapp

data class ChatMessage(
    var message: String,
    val isMine: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    var isDeleted: Boolean = false,
    var replyToMsg: String? = null,
    var replyToUser: String? = null,
    var imageUrl: String? = null,
    var senderName: String? = null,
    var status: Int = 0 // 0: sent, 1: delivered, 2: read
)