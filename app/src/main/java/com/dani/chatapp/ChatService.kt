package com.dani.chatapp

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import okhttp3.*
import org.json.JSONObject

class ChatService : Service() {

    companion object {
        var serverClockOffset: Long = 0
    }

    private val CHANNEL_ID = "ChatServiceChannel"
    private val NOTIFICATION_ID = 1
    
    private var webSocket: WebSocket? = null
    private val client = OkHttpClient()
    private lateinit var dbHelper: ChatDbHelper
    private var loggedInEmail: String? = null

    private val binder = ChatBinder()

    inner class ChatBinder : Binder() {
        fun getService(): ChatService = this@ChatService
    }

    override fun onBind(intent: Intent?): IBinder {
        return binder
    }

    override fun onCreate() {
        super.onCreate()
        dbHelper = ChatDbHelper(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val sharedPref = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        loggedInEmail = sharedPref.getString("logged_in_email", null)?.lowercase()

        if (loggedInEmail != null) {
            startForeground(NOTIFICATION_ID, createNotification("WhatsApp Clone Aktif"))
            connectToWebSocket()
        } else {
            stopSelf()
        }

        return START_STICKY
    }

    private fun connectToWebSocket() {
        if (webSocket != null) return

        val request = Request.Builder().url("ws://172.19.199.186:8080").build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val json = JSONObject().put("type", "login").put("email", loggedInEmail)
                webSocket.send(json.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val data = JSONObject(text)
                handleIncomingData(data)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                this@ChatService.webSocket = null
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                this@ChatService.webSocket = null
                android.os.Handler(mainLooper).postDelayed({ connectToWebSocket() }, 5000)
            }
        })
    }

    private fun handleIncomingData(data: JSONObject) {
        // KALIBRASI CLOCK DRIFT: Update offset setiap kali ada data dari server
        val serverTs = data.optLong("timestamp", 0)
        val lastSeenTs = data.optLong("last_seen", 0)
        val finalServerTs = if (lastSeenTs > 0) lastSeenTs else serverTs
        
        if (finalServerTs > 0) {
            serverClockOffset = finalServerTs - System.currentTimeMillis()
        }

        val type = data.optString("type")
        when (type) {
            "chat" -> {
                val fromEmail = data.getString("from").lowercase()
                val toEmail = data.optString("to").lowercase()
                val msgText = data.optString("message", "")
                
                // Ambil timestamp asli untuk referensi status (centang)
                val originalTs = data.optLong("timestamp", System.currentTimeMillis())
                // Gunakan waktu lokal HP saat ini agar sinkron dengan jam di status bar
                val localTs = System.currentTimeMillis() 
                
                val isGroup = data.optBoolean("isGroup", false)
                val senderName = data.optString("senderName", fromEmail.split("@")[0])
                val imgUrl = data.optString("imageUrl", "")

                val myEmail = loggedInEmail ?: return
                val isMine = fromEmail == myEmail

                if (isMine) return 

                val room = if (isGroup) toEmail else {
                    "room_" + listOf(fromEmail, toEmail).sorted().joinToString("_")
                }

                // Simpan dengan localTs agar tampilan waktu sesuai dengan HP penerima
                dbHelper.saveMessage(room, fromEmail, msgText, localTs, data.optString("replyToMsg"), data.optString("replyToUser"), if(imgUrl == "null" || imgUrl.isEmpty()) null else imgUrl)

                val partner = if (isGroup) toEmail else fromEmail
                updateUnreadCount(partner)
                
                // Kirim balik status 'delivered' (1) menggunakan originalTs agar centang di pengirim terupdate tepat sasaran
                if (!isGroup) {
                    val statusJson = JSONObject()
                    statusJson.put("type", "message_status_update")
                    statusJson.put("from", myEmail)
                    statusJson.put("to", fromEmail)
                    statusJson.put("timestamp", originalTs)
                    statusJson.put("status", 1)
                    webSocket?.send(statusJson.toString())
                }

                showChatNotification(senderName, msgText.ifEmpty { "📷 Foto" }, partner, isGroup)
                sendLocalBroadcast("com.dani.chatapp.NEW_MESSAGE")
            }
            "user_online_status" -> {
                val email = data.getString("email")
                val isOnline = data.getBoolean("is_online")
                val serverLastSeen = data.getLong("last_seen")
                
                // Simpan timestamp asli dari server ke DB
                dbHelper.updateUserOnlineStatus(email, isOnline, serverLastSeen)
                
                sendBroadcast(Intent("com.dani.chatapp.USER_STATUS_CHANGED"))
            }
            "typing" -> {
                val intent = Intent("com.dani.chatapp.USER_TYPING")
                intent.putExtra("from", data.getString("from"))
                intent.putExtra("isGroup", data.optBoolean("isGroup", false))
                intent.putExtra("to", data.optString("to")) // Jika group, 'to' adalah groupId
                sendBroadcast(intent)
            }
            "user_profile_updated" -> {
                val email = data.getString("email")
                val username = data.getString("username")
                val profileImage = data.optString("profile_image")
                dbHelper.saveUser(User(
                    id = "", 
                    username = username, 
                    email = email, 
                    profileImage = profileImage
                ))
                sendLocalBroadcast("com.dani.chatapp.USER_STATUS_CHANGED")
            }
            "user_list" -> {
                val users = data.getJSONArray("users")
                val now = System.currentTimeMillis()
                for (i in 0 until users.length()) {
                    val u = users.getJSONObject(i)
                    val serverTs = u.optLong("last_seen", 0)
                    
                    // Kalibrasi jika ada data timestamp
                    if (serverTs > 0 && serverClockOffset == 0L) {
                        serverClockOffset = serverTs - now
                    }

                    dbHelper.saveUser(User(
                        id = "", 
                        username = u.getString("username"), 
                        email = u.getString("email"), 
                        profileImage = u.optString("profile_image"),
                        isOnline = u.optBoolean("is_online", false),
                        lastSeen = serverTs
                    ))
                }
                sendLocalBroadcast("com.dani.chatapp.USER_STATUS_CHANGED")
            }
            "group_created" -> {
                val groupId = data.getString("groupId")
                dbHelper.createGroup(Group(groupId, data.getString("groupName"), data.optString("groupIcon"), data.getString("adminEmail")))
                val members = data.optJSONArray("members")
                if (members != null) {
                    for (i in 0 until members.length()) dbHelper.addMemberToGroup(groupId, members.getString(i))
                }
                sendLocalBroadcast("com.dani.chatapp.NEW_MESSAGE")
            }
            "member_left" -> {
                dbHelper.leaveGroup(data.getString("groupId"), data.getString("email"))
                sendLocalBroadcast("com.dani.chatapp.NEW_MESSAGE")
            }
            "status_list" -> {
                val statuses = data.getJSONArray("statuses")
                val now = System.currentTimeMillis()
                for (i in 0 until statuses.length()) {
                    val s = statuses.getJSONObject(i)
                    val originalTs = s.optLong("timestamp", now)
                    
                    // SINKRONISASI: Jika jam pengirim lebih cepat (drift), paksa ke waktu HP kita sekarang
                    // agar status muncul sebagai "Baru saja" di daftar Pembaruan Terkini.
                    val synchronizedTs = if (originalTs > now) now else originalTs

                    dbHelper.saveStatus(
                        s.getString("user_email"), 
                        s.optString("username", ""), 
                        s.optString("user_profile"), 
                        s.getString("media_url"), 
                        s.optString("caption"), 
                        s.optString("media_type", "image"), 
                        synchronizedTs
                    )
                }
                sendLocalBroadcast("com.dani.chatapp.STATUS_UPDATED")
            }
            "status_deleted" -> {
                dbHelper.deleteStatusByMediaUrl(data.getString("user_email"), data.getString("media_url"))
                sendLocalBroadcast("com.dani.chatapp.STATUS_UPDATED")
            }
            "friend_request_received" -> {
                val from = data.getString("from")
                dbHelper.saveUser(User(
                    id = "", 
                    username = data.getString("username"), 
                    email = from, 
                    profileImage = data.optString("profile_image")
                ))
                dbHelper.sendFriendRequest(from, loggedInEmail!!)
                showChatNotification("Permintaan Pertemanan", "${data.getString("username")} ingin berteman", from, false)
                sendLocalBroadcast("com.dani.chatapp.FRIEND_REQUEST")
            }
            "friend_request_accepted" -> {
                dbHelper.acceptFriendRequest(data.getString("from"), data.getString("to"))
                sendLocalBroadcast("com.dani.chatapp.FRIEND_REQUEST")
            }
            "delete_message" -> {
                val from = data.getString("from").lowercase()
                val to = data.getString("to").lowercase()
                val isGroup = data.optBoolean("isGroup", false)
                val room = if (isGroup) to else "room_" + listOf(loggedInEmail!!, from).sorted().joinToString("_")
                dbHelper.markAsDeleted(room, data.getLong("timestamp"))
                sendLocalBroadcast("com.dani.chatapp.NEW_MESSAGE")
            }
            "message_status_update" -> {
                val from = data.getString("from").lowercase()
                val to = data.getString("to").lowercase()
                val ts = data.getLong("timestamp")
                val status = data.getInt("status")
                val isGroup = data.optBoolean("isGroup", false)
                
                val room = if (isGroup) from else "room_" + listOf(from, to).sorted().joinToString("_")
                dbHelper.updateMessageStatus(room, ts, status)
                sendLocalBroadcast("com.dani.chatapp.NEW_MESSAGE")
            }
        }
    }

    private fun updateUnreadCount(partner: String) {
        val sp = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        sp.edit().putInt("unread_$partner", sp.getInt("unread_$partner", 0) + 1).apply()
    }

    private fun showChatNotification(title: String, message: String, partner: String, isGroup: Boolean) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (isGroup) putExtra("CHAT_WITH_GROUP_ID", partner) else putExtra("CHAT_WITH_EMAIL", partner)
        }
        val pendingIntent = PendingIntent.getActivity(this, partner.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title).setContentText(message).setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentIntent(pendingIntent).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH).build()

        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(partner.hashCode(), notification)
    }

    private fun sendLocalBroadcast(action: String) {
        sendBroadcast(Intent(action))
    }

    private fun createNotification(content: String): Notification {
        val pendingIntent = PendingIntent.getActivity(this, 0, Intent(this, HomeActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID).setContentTitle("WhatsApp Clone").setContentText(content)
            .setSmallIcon(android.R.drawable.stat_notify_chat).setContentIntent(pendingIntent).build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Chat Service Channel", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NotificationManager::class.java)).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        webSocket?.close(1000, "Service destroyed")
        super.onDestroy()
    }

    fun sendMessage(json: String) {
        webSocket?.send(json)
    }
}
