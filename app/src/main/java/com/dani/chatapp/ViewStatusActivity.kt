package com.dani.chatapp

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.viewpager2.widget.ViewPager2
import okhttp3.*
import org.json.JSONObject

class ViewStatusActivity : AppCompatActivity() {

    private var chatService: ChatService? = null
    private val serviceConnection = object : android.content.ServiceConnection {
        override fun onServiceConnected(name: android.content.ComponentName?, service: android.os.IBinder?) {
            val binder = service as ChatService.ChatBinder
            chatService = binder.getService()
        }
        override fun onServiceDisconnected(name: android.content.ComponentName?) {
            chatService = null
        }
    }

    override fun onStart() {
        super.onStart()
        val intent = android.content.Intent(this, ChatService::class.java)
        bindService(intent, serviceConnection, BIND_AUTO_CREATE)
    }

    override fun onStop() {
        super.onStop()
        unbindService(serviceConnection)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_status_v2)

        val userEmail = intent.getStringExtra("user_email") ?: return
        val dbHelper = ChatDbHelper(this)
        
        val sp = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val myEmail = sp.getString("logged_in_email", "") ?: ""

        // Ambil semua status dari user ini yang masih aktif
        val allActive = dbHelper.getAllActiveStatus(myEmail)
        val userStatuses = allActive.filter { it.userEmail.lowercase() == userEmail.lowercase() }
            .sortedBy { it.timestamp }

        if (userStatuses.isEmpty()) {
            finish()
            return
        }

        val viewPager = findViewById<ViewPager2>(R.id.viewPagerStatus)
        val adapter = StatusViewerAdapter(userStatuses, myEmail, { statusToDelete ->
            showDeleteConfirmation(statusToDelete)
        }) {
            finish()
        }
        viewPager.adapter = adapter
    }

    private fun showDeleteConfirmation(status: Status) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Status")
            .setMessage("Apakah Anda yakin ingin menghapus status ini?")
            .setPositiveButton("Hapus") { _, _ ->
                val dbHelper = ChatDbHelper(this)
                if (dbHelper.deleteStatus(status.id)) {
                    // Sinkronisasi ke server
                    sendStatusDeleteToServer(status)
                    Toast.makeText(this, "Status dihapus", Toast.LENGTH_SHORT).show()
                    finish() // Tutup viewer setelah hapus
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun sendStatusDeleteToServer(status: Status) {
        val json = JSONObject()
        json.put("type", "delete_status")
        json.put("user_email", status.userEmail)
        json.put("media_url", status.mediaUrl)
        chatService?.sendMessage(json.toString())
    }
}
