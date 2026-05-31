package com.dani.chatapp

import android.content.*
import android.os.Bundle
import android.os.IBinder
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONObject

class FindFriendsActivity : AppCompatActivity() {

    private lateinit var rvFindFriends: RecyclerView
    private lateinit var etSearch: EditText
    private lateinit var dbHelper: ChatDbHelper
    private var chatService: ChatService? = null
    private var isBound = false
    private var allUsersList = listOf<User>()
    private lateinit var adapter: UserFriendAdapter

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as ChatService.ChatBinder
            chatService = binder.getService()
            isBound = true
            
            // Minta daftar seluruh pengguna ke server melalui service
            val getReq = JSONObject().put("type", "get_all_users")
            chatService?.sendMessage(getReq.toString())
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBound = false
            chatService = null
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                "com.dani.chatapp.USER_STATUS_CHANGED", 
                "com.dani.chatapp.FRIEND_REQUEST" -> {
                    loadUsers()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_find_friends)

        dbHelper = ChatDbHelper(this)
        rvFindFriends = findViewById(R.id.rvFindFriends)
        etSearch = findViewById(R.id.etSearchFriends)
        rvFindFriends.layoutManager = LinearLayoutManager(this)

        setupSearch()
        loadUsers()
    }

    override fun onStart() {
        super.onStart()
        val intent = Intent(this, ChatService::class.java)
        bindService(intent, connection, Context.BIND_AUTO_CREATE)
        
        val filter = IntentFilter().apply {
            addAction("com.dani.chatapp.USER_STATUS_CHANGED")
            addAction("com.dani.chatapp.FRIEND_REQUEST")
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        super.onStop()
        if (isBound) {
            unbindService(connection)
            isBound = false
        }
        unregisterReceiver(receiver)
    }

    private fun setupSearch() {
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterUsers(s.toString())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun filterUsers(query: String) {
        val filtered = if (query.isEmpty()) {
            allUsersList
        } else {
            allUsersList.filter {
                it.username.contains(query, ignoreCase = true) || 
                it.email.contains(query, ignoreCase = true)
            }
        }
        adapter.updateData(filtered)
    }

    private fun loadUsers() {
        val sp = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val myEmail = sp.getString("logged_in_email", "") ?: ""
        allUsersList = dbHelper.getAllUsers().filter { it.email != myEmail }
        
        adapter = UserFriendAdapter(allUsersList, myEmail, dbHelper, 
            onAddClick = { targetUser: User ->
                sendFriendRequest(myEmail, targetUser.email)
            },
            onDeleteClick = { targetUser: User ->
                deleteFriend(myEmail, targetUser.email)
            },
            onCancelClick = { targetUser: User ->
                cancelFriendRequest(myEmail, targetUser.email)
            }
        )
        rvFindFriends.adapter = adapter
    }

    private fun cancelFriendRequest(myEmail: String, targetEmail: String) {
        val json = JSONObject()
        json.put("type", "cancel_friend_request")
        json.put("from", myEmail)
        json.put("to", targetEmail)
        chatService?.sendMessage(json.toString())

        dbHelper.deleteFriend(myEmail, targetEmail)
        loadUsers() // Refresh UI
    }

    private fun deleteFriend(myEmail: String, targetEmail: String) {
        val json = JSONObject()
        json.put("type", "remove_friend")
        json.put("myEmail", myEmail)
        json.put("targetEmail", targetEmail)
        chatService?.sendMessage(json.toString())
        
        dbHelper.deleteFriend(myEmail, targetEmail)
        loadUsers() // Refresh UI
    }

    private fun sendFriendRequest(myEmail: String, targetEmail: String) {
        val json = JSONObject()
        json.put("type", "send_friend_request")
        json.put("from", myEmail)
        json.put("to", targetEmail)
        chatService?.sendMessage(json.toString())
        
        dbHelper.sendFriendRequest(myEmail, targetEmail)
        loadUsers() // Refresh UI
    }
}
