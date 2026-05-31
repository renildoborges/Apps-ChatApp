package com.dani.chatapp

import android.content.*
import android.os.Bundle
import android.os.IBinder
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONObject

class FriendRequestsActivity : AppCompatActivity() {

    private lateinit var rvFriendRequests: RecyclerView
    private lateinit var dbHelper: ChatDbHelper
    private var chatService: ChatService? = null
    private var isBound = false

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as ChatService.ChatBinder
            chatService = binder.getService()
            isBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBound = false
            chatService = null
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "com.dani.chatapp.FRIEND_REQUEST") {
                loadRequests()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_friend_requests)

        dbHelper = ChatDbHelper(this)
        rvFriendRequests = findViewById(R.id.rvFriendRequests)
        rvFriendRequests.layoutManager = LinearLayoutManager(this)

        loadRequests()
    }

    override fun onStart() {
        super.onStart()
        val intent = Intent(this, ChatService::class.java)
        bindService(intent, connection, Context.BIND_AUTO_CREATE)

        val filter = IntentFilter("com.dani.chatapp.FRIEND_REQUEST")
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
    }

    override fun onStop() {
        super.onStop()
        if (isBound) {
            unbindService(connection)
            isBound = false
        }
        unregisterReceiver(receiver)
    }

    private fun loadRequests() {
        val sp = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val myEmail = sp.getString("logged_in_email", "") ?: ""
        val requests = dbHelper.getPendingRequests(myEmail)
        
        rvFriendRequests.adapter = FriendRequestAdapter(requests) { fromUser: User ->
            acceptRequest(myEmail, fromUser.email)
        }
    }

    private fun acceptRequest(myEmail: String, fromEmail: String) {
        val json = JSONObject()
        json.put("type", "accept_friend_request")
        json.put("from", myEmail)
        json.put("to", fromEmail)
        chatService?.sendMessage(json.toString())
        
        dbHelper.acceptFriendRequest(myEmail, fromEmail)
        loadRequests() // Refresh UI
    }
}
