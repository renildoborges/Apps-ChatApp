package com.dani.chatapp

import android.app.AlertDialog
import android.content.*
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import android.util.Base64
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import okhttp3.*
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var adapter: ChatAdapter
    private var targetUserEmail: String? = null
    private var targetUserName: String? = null
    private var loggedInEmail: String? = null

    private lateinit var dbHelper: ChatDbHelper

    private val displayedTimestamps = HashSet<Long>()
    private var replyingMessage: ChatMessage? = null
    private var targetGroupId: String? = null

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

    private val messageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                "com.dani.chatapp.NEW_MESSAGE" -> loadMessagesFromDb()
                "com.dani.chatapp.USER_STATUS_CHANGED" -> {
                    targetUserEmail?.let { email ->
                        val user = dbHelper.getUserByEmail(email)
                        if (user != null) {
                            updateOnlineStatusUI(user.isOnline, user.lastSeen)
                        }
                    }
                    if (targetUserEmail == null && targetGroupId == null) {
                        // Logic fallback for fragment updates if needed
                    }
                }
                "com.dani.chatapp.USER_TYPING" -> {
                    val from = intent.getStringExtra("from")
                    val isGroup = intent.getBooleanExtra("isGroup", false)
                    val to = intent.getStringExtra("to")

                    if (isGroup && to == targetGroupId) {
                        showTypingIndicator(from)
                    } else if (!isGroup && from == targetUserEmail) {
                        showTypingIndicator(null)
                    }
                }
            }
        }
    }

    private var typingHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var typingRunnable: Runnable? = null

    private fun showTypingIndicator(senderName: String?) {
        val tvOnlineStatus = findViewById<TextView>(R.id.tvOnlineStatus)
        if (targetGroupId == null) {
            tvOnlineStatus.visibility = View.VISIBLE
            tvOnlineStatus.text = if (senderName != null) "$senderName sedang mengetik..." else "Sedang mengetik..."
            tvOnlineStatus.setTextColor(Color.parseColor("#25D366"))
        }

        typingRunnable?.let { typingHandler.removeCallbacks(it) }
        typingRunnable = Runnable {
            targetUserEmail?.let { email ->
                val user = dbHelper.getUserByEmail(email)
                if (user != null) updateOnlineStatusUI(user.isOnline, user.lastSeen)
            }
        }
        typingHandler.postDelayed(typingRunnable!!, 3000)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dbHelper = ChatDbHelper(this)

        val sharedPref = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        loggedInEmail = sharedPref.getString("logged_in_email", null)?.lowercase()
        targetUserEmail = intent.getStringExtra("CHAT_WITH_EMAIL")?.lowercase()
        targetUserName = intent.getStringExtra("CHAT_WITH_USER")
        targetGroupId = intent.getStringExtra("CHAT_WITH_GROUP_ID")

        if (targetGroupId == null && targetUserEmail == null) {
            Toast.makeText(this, "Error: Data percakapan tidak valid", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        if (targetUserEmail != null) {
            sharedPref.edit().putInt("unread_$targetUserEmail", 0).apply()
        } else if (targetGroupId != null) {
            sharedPref.edit().putInt("unread_$targetGroupId", 0).apply()
        }

        val tvChatWith = findViewById<TextView>(R.id.tvChatWith)
        val ivHeaderProfile = findViewById<ImageView>(R.id.ivHeaderProfile)
        val layoutHeaderChat = findViewById<View>(R.id.layoutHeaderChat)
        val btnChatMenu = findViewById<ImageButton>(R.id.btnChatMenu)
        
        val layoutReplyPreview = findViewById<View>(R.id.layoutReplyPreview)
        val tvReplyNamePreview = findViewById<TextView>(R.id.tvReplyNamePreview)
        val tvReplyMsgPreview = findViewById<TextView>(R.id.tvReplyMsgPreview)
        val btnCancelReply = findViewById<ImageButton>(R.id.btnCancelReply)

        btnCancelReply.setOnClickListener {
            replyingMessage = null
            layoutReplyPreview.visibility = View.GONE
        }

        val savedAlias = if (targetUserEmail != null) sharedPref.getString("alias_$targetUserEmail", null) else null
        tvChatWith.text = savedAlias ?: targetUserName

        if (targetGroupId != null) {
            val groups = dbHelper.getMyGroups(loggedInEmail ?: "")
            val currentGroup = groups.find { it.groupId == targetGroupId }
            tvChatWith.text = currentGroup?.groupName ?: "Group"
            val groupIcon = currentGroup?.groupIcon
            
            if (!groupIcon.isNullOrEmpty()) {
                ivHeaderProfile.load(groupIcon) {
                    placeholder(R.drawable.bg_avatar_placeholder)
                    error(R.drawable.bg_avatar_placeholder)
                }
            } else {
                ivHeaderProfile.setImageResource(android.R.drawable.ic_menu_gallery)
            }
        } else {
            val targetUser = dbHelper.getUserByEmail(targetUserEmail ?: "")
            
            // Inisialisasi Status Langsung di Sini agar tidak kosong saat baru buka
            targetUser?.let { updateOnlineStatusUI(it.isOnline, it.lastSeen) }

            val profileImg = targetUser?.profileImage
            if (!profileImg.isNullOrEmpty()) {
                ivHeaderProfile.load(profileImg) {
                    placeholder(R.drawable.bg_avatar_placeholder)
                    error(R.drawable.bg_avatar_placeholder)
                }
            }
        }

        findViewById<ImageButton>(R.id.btnAddImage).setOnClickListener {
            val intent = Intent(Intent.ACTION_PICK)
            intent.type = "image/*"
            startActivityForResult(intent, 2002)
        }

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        layoutHeaderChat.setOnClickListener {
            if (targetGroupId != null) {
                val intent = Intent(this, GroupInfoActivity::class.java)
                intent.putExtra("GROUP_ID", targetGroupId)
                startActivity(intent)
            } else {
                val intent = Intent(this, ViewProfileActivity::class.java)
                val targetUser = dbHelper.getUserByEmail(targetUserEmail ?: "")
                val user = targetUser ?: User("", targetUserName ?: "", targetUserEmail ?: "")
                intent.putExtra("user_data", user)
                startActivity(intent)
            }
        }

        btnChatMenu.setOnClickListener { view ->
            val popup = PopupMenu(this, view)
            if (targetGroupId != null) popup.menu.add("Keluar Grup")
            else popup.menu.add("Lihat Profil")
            
            popup.menu.add("Ubah Wallpaper")
            popup.menu.add("Wallpaper Default")
            
            popup.setOnMenuItemClickListener { item ->
                when (item.title) {
                    "Keluar Grup" -> showLeaveGroupDialog()
                    "Ubah Wallpaper" -> {
                        val intent = Intent(Intent.ACTION_PICK)
                        intent.type = "image/*"
                        startActivityForResult(intent, 2001)
                    }
                    "Wallpaper Default" -> {
                        val key = targetUserEmail ?: targetGroupId
                        sharedPref.edit().remove("wallpaper_$key").apply()
                        updateWallpaper()
                    }
                    "Lihat Profil" -> layoutHeaderChat.performClick()
                }
                true
            }
            popup.show()
        }

        updateWallpaper()

        val et = findViewById<EditText>(R.id.editTextMessage)
        val btn = findViewById<ImageButton>(R.id.buttonSend)

        var lastTypingSent: Long = 0
        et.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val now = System.currentTimeMillis()
                if (now - lastTypingSent > 2000) {
                    lastTypingSent = now
                    sendTypingStatus()
                }
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })

        val initialMessages = loadMessagesFromDbSync()
        adapter = ChatAdapter(initialMessages.toMutableList(), { message, position ->
            if (!message.isDeleted) showDeleteDialog(message, position)
        }, { message ->
            replyingMessage = message
            tvReplyNamePreview.text = if (message.isMine) "Anda" else (message.senderName ?: targetUserName)
            tvReplyMsgPreview.text = message.message
            layoutReplyPreview.visibility = View.VISIBLE
            et.requestFocus()
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(et, InputMethodManager.SHOW_IMPLICIT)
        })

        val rv = findViewById<RecyclerView>(R.id.recyclerViewChat)
        val layoutManager = LinearLayoutManager(this)
        layoutManager.stackFromEnd = true
        rv.layoutManager = layoutManager
        rv.adapter = adapter
        rv.scrollToPosition(adapter.itemCount - 1)
        markMessagesAsRead(initialMessages)

        btn.setOnClickListener {
            val text = et.text.toString().trim()
            if (text.isNotEmpty() && loggedInEmail != null) {
                val timestamp = System.currentTimeMillis()
                val myMsg = ChatMessage(text, true, timestamp)
                if (replyingMessage != null) {
                    myMsg.replyToMsg = replyingMessage?.message
                    myMsg.replyToUser = if (replyingMessage?.isMine == true) "Anda" else (replyingMessage?.senderName ?: targetUserName)
                }
                
                adapter.addMessage(myMsg)
                rv.scrollToPosition(adapter.itemCount - 1)

                val partner = targetGroupId ?: targetUserEmail ?: ""
                dbHelper.saveMessage(getChatRoomId(), loggedInEmail!!, text, timestamp, myMsg.replyToMsg, myMsg.replyToUser, null)
                
                sendMessageToServer(myMsg)

                et.text.clear()
                replyingMessage = null
                layoutReplyPreview.visibility = View.GONE
            }
        }
    }

    private fun getChatRoomId(): String {
        return if (targetGroupId != null) targetGroupId!!
        else "room_" + listOf(loggedInEmail!!, targetUserEmail!!).sorted().joinToString("_")
    }

    private fun loadMessagesFromDbSync(): List<ChatMessage> {
        return dbHelper.loadMessages(getChatRoomId(), loggedInEmail!!)
    }

    private fun loadMessagesFromDb() {
        val messages = loadMessagesFromDbSync()
        runOnUiThread {
            adapter.updateMessages(messages)
            findViewById<RecyclerView>(R.id.recyclerViewChat).scrollToPosition(adapter.itemCount - 1)
            markMessagesAsRead(messages)
        }
    }

    private fun markMessagesAsRead(messages: List<ChatMessage>) {
        if (targetGroupId != null) return // Sementara abaikan read receipts untuk grup demi kesederhanaan

        var updated = false
        messages.forEach { msg ->
            if (!msg.isMine && msg.status < 2) {
                msg.status = 2
                dbHelper.updateMessageStatus(getChatRoomId(), msg.timestamp, 2)
                
                val json = JSONObject()
                json.put("type", "message_status_update")
                json.put("from", loggedInEmail)
                json.put("to", targetUserEmail)
                json.put("timestamp", msg.timestamp)
                json.put("status", 2)
                chatService?.sendMessage(json.toString())
                updated = true
            }
        }
        // Jika ada yang berubah, refresh adapter tanpa scroll
        if (updated) {
            // Kita tidak memanggil notifyDataSetChanged di sini untuk menghindari loop jika dipanggil dari loadMessages
        }
    }

    private fun sendMessageToServer(message: ChatMessage) {
        val json = JSONObject()
        json.put("type", "chat")
        json.put("from", loggedInEmail)
        if (targetGroupId != null) {
            json.put("to", targetGroupId)
            json.put("isGroup", true)
        } else {
            json.put("to", targetUserEmail)
            json.put("isGroup", false)
        }
        json.put("message", message.message)
        json.put("timestamp", message.timestamp)
        json.put("replyToMsg", message.replyToMsg ?: "")
        json.put("replyToUser", message.replyToUser ?: "")
        json.put("imageUrl", message.imageUrl ?: "")
        
        chatService?.sendMessage(json.toString())
    }

    private fun sendTypingStatus() {
        val json = JSONObject()
        json.put("type", "typing")
        json.put("from", loggedInEmail)
        json.put("to", targetGroupId ?: targetUserEmail)
        json.put("isGroup", targetGroupId != null)
        chatService?.sendMessage(json.toString())
    }

    private fun showLeaveGroupDialog() {
        AlertDialog.Builder(this)
            .setTitle("Keluar Grup")
            .setMessage("Apakah Anda yakin ingin keluar dari grup ini?")
            .setPositiveButton("Keluar") { _, _ -> leaveGroup() }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun leaveGroup() {
        val groupId = targetGroupId ?: return
        val email = loggedInEmail ?: return

        if (dbHelper.leaveGroup(groupId, email)) {
            val json = JSONObject()
            json.put("type", "leave_group")
            json.put("groupId", groupId)
            json.put("email", email)
            chatService?.sendMessage(json.toString())
            finish()
        }
    }

    private fun updateWallpaper() {
        val sharedPref = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val key = targetGroupId ?: targetUserEmail ?: ""
        val wallpaperPath = sharedPref.getString("wallpaper_$key", null)
        val mainLayout = findViewById<View>(R.id.mainLayout)
        if (wallpaperPath != null) {
            val file = File(wallpaperPath)
            if (file.exists()) {
                val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                mainLayout.background = android.graphics.drawable.BitmapDrawable(resources, bitmap)
                return
            }
        }
        mainLayout.setBackgroundColor(ContextCompat.getColor(this, R.color.background))
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == RESULT_OK) {
            when (requestCode) {
                2001 -> {
                    val imageUri = data?.data
                    val key = targetGroupId ?: targetUserEmail
                    if (imageUri != null && key != null) {
                        val path = saveWallpaperToInternal(imageUri, key)
                        if (path != null) {
                            getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE).edit()
                                .putString("wallpaper_$key", path).apply()
                            updateWallpaper()
                        }
                    }
                }
                2002 -> data?.data?.let { sendImageMessage(it) }
            }
        }
    }

    private fun sendImageMessage(uri: Uri) {
        val serverIp = "172.19.199.186"
        FileUploadUtils.uploadFile(this, serverIp, uri) { url ->
            if (url != null) {
                runOnUiThread {
                    val timestamp = System.currentTimeMillis()
                    val myMsg = ChatMessage("", true, timestamp)
                    myMsg.imageUrl = url
                    adapter.addMessage(myMsg)
                    findViewById<RecyclerView>(R.id.recyclerViewChat).scrollToPosition(adapter.itemCount - 1)
                    dbHelper.saveMessage(getChatRoomId(), loggedInEmail!!, "", timestamp, null, null, url)
                    sendMessageToServer(myMsg)
                }
            }
        }
    }

    private fun saveWallpaperToInternal(uri: Uri, key: String): String? {
        return try {
            val inputStream = contentResolver.openInputStream(uri)
            val bitmap = BitmapFactory.decodeStream(inputStream)
            val file = File(filesDir, "wallpaper_$key.jpg")
            val outputStream = FileOutputStream(file)
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
            outputStream.close()
            file.absolutePath
        } catch (e: Exception) { null }
    }

    private fun showDeleteDialog(message: ChatMessage, position: Int) {
        val options = if (message.isMine) arrayOf("Hapus untuk saya", "Hapus untuk semua orang") else arrayOf("Hapus untuk saya")
        AlertDialog.Builder(this).setTitle("Hapus pesan?").setItems(options) { _, which ->
            if (options[which] == "Hapus untuk saya") deleteMessageLocally(message.timestamp, position)
            else deleteMessageForEveryone(message, position)
        }.show()
    }

    private fun deleteMessageLocally(timestamp: Long, position: Int) {
        dbHelper.deleteMessageLocally(getChatRoomId(), timestamp)
        adapter.removeMessage(position)
    }

    private fun deleteMessageForEveryone(message: ChatMessage, position: Int) {
        val json = JSONObject()
        json.put("type", "delete_message")
        json.put("from", loggedInEmail)
        json.put("to", targetGroupId ?: targetUserEmail)
        json.put("isGroup", targetGroupId != null)
        json.put("timestamp", message.timestamp)
        chatService?.sendMessage(json.toString())
        
        dbHelper.markAsDeleted(getChatRoomId(), message.timestamp)
        message.message = "Anda menghapus pesan ini"
        message.isDeleted = true
        adapter.notifyItemChanged(position)
    }

    private val statusUpdateHandler = Handler(Looper.getMainLooper())
    private var lastKnownStatus: Pair<Boolean, Long>? = null

    private val statusUpdateRunnable = object : Runnable {
        override fun run() {
            lastKnownStatus?.let { (isOnline, lastSeen) ->
                updateOnlineStatusUI(isOnline, lastSeen)
            }
            // Update lebih sering (setiap 10 detik) agar transisi menit terasa real-time
            statusUpdateHandler.postDelayed(this, 10000)
        }
    }

    private fun updateOnlineStatusUI(isOnline: Boolean, lastSeen: Long) {
        lastKnownStatus = Pair(isOnline, lastSeen)
        val tvOnlineStatus = findViewById<TextView>(R.id.tvOnlineStatus) ?: return
        
        if (targetGroupId != null) {
            tvOnlineStatus.visibility = View.GONE
            return
        }
        
        tvOnlineStatus.visibility = View.VISIBLE
        if (isOnline) {
            tvOnlineStatus.text = "Online"
            tvOnlineStatus.setTextColor(Color.parseColor("#25D366"))
        } else {
            val statusText = if (lastSeen > 0) {
                "Terakhir dilihat ${TimeAgo.getTimeAgo(lastSeen)}"
            } else {
                "Offline"
            }
            
            // Hindari refresh teks jika isinya sama agar tidak berkedip
            if (tvOnlineStatus.text != statusText) {
                tvOnlineStatus.text = statusText
            }
            tvOnlineStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        }
    }

    override fun onStart() {
        super.onStart()
        bindService(Intent(this, ChatService::class.java), serviceConnection, BIND_AUTO_CREATE)
        val filter = IntentFilter().apply {
            addAction("com.dani.chatapp.NEW_MESSAGE")
            addAction("com.dani.chatapp.USER_STATUS_CHANGED")
            addAction("com.dani.chatapp.USER_TYPING")
        }
        ContextCompat.registerReceiver(this, messageReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        super.onStop()
        unbindService(serviceConnection)
        unregisterReceiver(messageReceiver)
    }

    override fun onResume() {
        super.onResume()
        statusUpdateHandler.post(statusUpdateRunnable)
        targetUserEmail?.let { email ->
            val user = dbHelper.getUserByEmail(email)
            if (user != null) {
                updateOnlineStatusUI(user.isOnline, user.lastSeen)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        statusUpdateHandler.removeCallbacks(statusUpdateRunnable)
    }
}
