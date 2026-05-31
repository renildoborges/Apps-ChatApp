package com.dani.chatapp

import java.io.Serializable

data class Group(
    val groupId: String,
    val groupName: String,
    val groupIcon: String? = null,
    val adminEmail: String,
    var lastMessage: String = "",
    var lastMsgTimestamp: Long = 0,
    var unreadCount: Int = 0,
    var members: List<String> = emptyList()
) : Serializable
