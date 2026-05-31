package com.dani.chatapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class ChatsFragment : Fragment() {

    private lateinit var userAdapter: UserAdapter
    private lateinit var rvChats: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var dbHelper: ChatDbHelper
    private var recentUsers = mutableListOf<User>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_chats, container, false)
        rvChats = view.findViewById(R.id.rvChats)
        tvEmpty = view.findViewById(R.id.tvEmptyChats)
        dbHelper = ChatDbHelper(requireContext())

        userAdapter = UserAdapter(emptyList()) { user ->
            val sp = requireContext().getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
            sp.edit().putInt("unread_${user.email.lowercase()}", 0).commit()
            
            val intent = Intent(requireContext(), MainActivity::class.java)
            intent.putExtra("CHAT_WITH_USER", user.username)
            intent.putExtra("CHAT_WITH_EMAIL", user.email.lowercase())
            startActivity(intent)
        }

        rvChats.layoutManager = LinearLayoutManager(context)
        rvChats.adapter = userAdapter

        return view
    }

    private val messageReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            loadRecentChats()
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = android.content.IntentFilter().apply {
            addAction("com.dani.chatapp.NEW_MESSAGE")
            addAction("com.dani.chatapp.USER_STATUS_CHANGED")
        }
        androidx.core.content.ContextCompat.registerReceiver(
            requireContext(), 
            messageReceiver, 
            filter, 
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStop() {
        super.onStop()
        requireContext().unregisterReceiver(messageReceiver)
    }

    override fun onResume() {
        super.onResume()
        loadRecentChats()
    }

    fun loadRecentChats() {
        val sp = requireContext().getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val myEmail = sp.getString("logged_in_email", "")?.lowercase() ?: ""
        if (myEmail.isEmpty()) return

        val allUsers = dbHelper.getAllUsers().filter { it.email != myEmail }
        val usersWithData = mutableMapOf<String, User>()

        for (user in allUsers) {
            val email = user.email.lowercase()
            user.unreadCount = sp.getInt("unread_$email", 0)
            usersWithData[email] = user
        }

        val roomKeys = dbHelper.getAllRoomKeys()
        for (key in roomKeys) {
            if (!key.startsWith("room_")) continue // Lewati jika bukan chat pribadi

            val parts = key.removePrefix("room_").split("_")
            if (parts.size == 2) {
                val partnerEmail = if (parts[0] == myEmail) parts[1] else parts[0]
                val user = usersWithData.getOrPut(partnerEmail) {
                    val savedName = sp.getString("alias_$partnerEmail", partnerEmail) ?: partnerEmail
                    User("", savedName, partnerEmail)
                }

                val lastMsg = dbHelper.getLastMessage(key, myEmail)
                if (lastMsg != null) {
                    user.lastMessage = if (lastMsg.isDeleted) {
                        if (lastMsg.isMine) "Anda menghapus pesan ini" else "Pesan ini telah dihapus"
                    } else if (lastMsg.message.isEmpty() && !lastMsg.imageUrl.isNullOrEmpty()) {
                        "[Gambar]"
                    } else {
                        lastMsg.message
                    }
                    user.lastMsgIsMine = lastMsg.isMine
                    user.lastMsgTimestamp = lastMsg.timestamp
                }
                user.unreadCount = sp.getInt("unread_${partnerEmail.lowercase()}", 0)
            }
        }

        recentUsers.clear()
        recentUsers.addAll(usersWithData.values.filter { it.lastMessage.isNotEmpty() || it.unreadCount > 0 }
            .sortedByDescending { it.lastMsgTimestamp })

        userAdapter.updateData(recentUsers)
        tvEmpty.visibility = if (recentUsers.isEmpty()) View.VISIBLE else View.GONE
    }
}
