package com.dani.chatapp

import android.content.*
import android.os.Bundle
import android.os.IBinder
import android.view.View
import android.widget.ImageButton
import android.widget.PopupMenu
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import com.google.android.material.floatingactionbutton.FloatingActionButton
import org.json.JSONObject

class HomeActivity : AppCompatActivity() {

    private lateinit var viewPager: ViewPager2
    private lateinit var tabLayout: TabLayout
    private lateinit var fabAction: FloatingActionButton
    private lateinit var adapter: HomePagerAdapter
    lateinit var dbHelper: ChatDbHelper

    private var chatService: ChatService? = null
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as ChatService.ChatBinder
            chatService = binder.getService()
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            chatService = null
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                "com.dani.chatapp.NEW_MESSAGE" -> {
                    refreshChatFragment()
                    refreshGroupFragment()
                }
                "com.dani.chatapp.STATUS_UPDATED" -> refreshStatusFragment()
                "com.dani.chatapp.USER_STATUS_CHANGED" -> refreshChatFragment()
                "com.dani.chatapp.FRIEND_REQUEST" -> {
                    Toast.makeText(this@HomeActivity, "Pemberitahuan pertemanan baru", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val PICK_IMAGE_STATUS = 1001
    private val POST_STATUS_REQUEST = 1002

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val sp = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        if (sp.getString("logged_in_email", null) == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        // Start and Bind ChatService
        val serviceIntent = Intent(this, ChatService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        bindService(serviceIntent, serviceConnection, Context.BIND_AUTO_CREATE)

        setContentView(R.layout.activity_home)

        dbHelper = ChatDbHelper(this)
        viewPager = findViewById(R.id.viewPager)
        tabLayout = findViewById(R.id.tabLayout)
        fabAction = findViewById(R.id.fabAction)
        val btnMenuMore = findViewById<ImageButton>(R.id.btnMenuMore)
        val btnSearch = findViewById<ImageButton>(R.id.btnSearch)

        adapter = HomePagerAdapter(this)
        viewPager.adapter = adapter

        TabLayoutMediator(tabLayout, viewPager) { tab, position ->
            tab.text = when (position) {
                0 -> "CHATS"
                1 -> "GROUPS"
                2 -> "STATUS"
                else -> null
            }
        }.attach()

        btnMenuMore.setOnClickListener { view -> showPopupMenu(view) }
        btnSearch.setOnClickListener {
            val intent = Intent(this, FindFriendsActivity::class.java)
            startActivity(intent)
        }

        fabAction.setOnClickListener {
            when (viewPager.currentItem) {
                0 -> startActivity(Intent(this, SelectFriendActivity::class.java))
                1 -> startActivity(Intent(this, CreateGroupActivity::class.java))
                2 -> pickImageForStatus()
            }
        }

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                when (position) {
                    0 -> fabAction.setImageResource(android.R.drawable.ic_input_add)
                    1 -> fabAction.setImageResource(android.R.drawable.ic_menu_add)
                    2 -> fabAction.setImageResource(android.R.drawable.ic_menu_camera)
                }
            }
        })
    }

    fun pickImageForStatus() {
        val intent = Intent(Intent.ACTION_PICK)
        intent.type = "image/*"
        startActivityForResult(intent, PICK_IMAGE_STATUS)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == RESULT_OK && requestCode == PICK_IMAGE_STATUS) {
            val imageUri = data?.data ?: return
            val intent = Intent(this, PostStatusActivity::class.java)
            intent.putExtra("image_uri", imageUri.toString())
            startActivityForResult(intent, POST_STATUS_REQUEST)
        } else if (resultCode == RESULT_OK && requestCode == POST_STATUS_REQUEST) {
            val url = data?.getStringExtra("status_url") ?: return
            val caption = data.getStringExtra("status_caption") ?: ""
            val timestamp = data.getLongExtra("status_time", System.currentTimeMillis())

            val sp = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
            val email = sp.getString("logged_in_email", "") ?: ""
            val name = sp.getString("logged_in_name", "User") ?: "User"
            val profile = sp.getString("img_$email", null)

            sendStatusToServer(email, name, profile, url, caption, timestamp)
        }
    }

    fun sendStatusToServer(email: String, name: String, profile: String?, mediaUrl: String, caption: String = "", timestamp: Long = System.currentTimeMillis()) {
        val json = JSONObject()
        json.put("type", "post_status")
        json.put("user_email", email)
        json.put("username", name)
        json.put("user_profile", profile)
        json.put("media_url", mediaUrl)
        json.put("media_type", "image")
        json.put("caption", caption)
        json.put("timestamp", timestamp)
        chatService?.sendMessage(json.toString())
    }

    fun deleteStatusOnServer(status: Status) {
        val json = JSONObject()
        json.put("type", "delete_status")
        json.put("user_email", status.userEmail)
        json.put("media_url", status.mediaUrl)
        chatService?.sendMessage(json.toString())
    }

    private fun refreshStatusFragment() {
        val fragment = supportFragmentManager.findFragmentByTag("f2")
        if (fragment is StatusFragment) fragment.loadAllStatuses()
    }

    private fun refreshChatFragment() {
        val fragment = supportFragmentManager.findFragmentByTag("f0")
        if (fragment is ChatsFragment) fragment.loadRecentChats()
    }

    private fun refreshGroupFragment() {
        val fragment = supportFragmentManager.findFragmentByTag("f1")
        if (fragment is GroupsFragment) fragment.loadGroups()
    }

    private fun showPopupMenu(view: View) {
        val popup = PopupMenu(this, view)
        popup.menuInflater.inflate(R.menu.menu_home, popup.menu)
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.menu_profile -> { startActivity(Intent(this, ProfileActivity::class.java)); true }
                R.id.menu_find_friends -> { startActivity(Intent(this, FindFriendsActivity::class.java)); true }
                R.id.menu_friend_requests -> { startActivity(Intent(this, FriendRequestsActivity::class.java)); true }
                R.id.menu_logout -> {
                    getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE).edit().clear().apply()
                    stopService(Intent(this, ChatService::class.java))
                    startActivity(Intent(this, LoginActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                    finish(); true
                }
                else -> false
            }
        }
        popup.show()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction("com.dani.chatapp.NEW_MESSAGE")
            addAction("com.dani.chatapp.STATUS_UPDATED")
            addAction("com.dani.chatapp.USER_STATUS_CHANGED")
            addAction("com.dani.chatapp.FRIEND_REQUEST")
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(receiver)
    }

    override fun onDestroy() {
        super.onDestroy()
        unbindService(serviceConnection)
    }
}
