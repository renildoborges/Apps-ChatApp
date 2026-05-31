package com.dani.chatapp

import java.io.Serializable

data class User(
    val id: String,
    val username: String,
    val email: String,
    var lastMessage: String = "",
    var lastMsgIsMine: Boolean = false,
    var lastMsgTimestamp: Long = 0,
    var unreadCount: Int = 0,
    var profileImage: String? = null,
    var displayName: String? = null,
    var isOnline: Boolean = false,
    var lastSeen: Long = 0
) : Serializable