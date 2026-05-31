package com.dani.chatapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.*

class CreateGroupActivity : AppCompatActivity() {

    private lateinit var etGroupName: EditText
    private lateinit var rvMembers: RecyclerView
    private lateinit var fabCreate: FloatingActionButton
    private lateinit var ivGroupIcon: ImageView
    private lateinit var progressBar: android.widget.ProgressBar
    private lateinit var dbHelper: ChatDbHelper
    private lateinit var adapter: SelectMemberAdapter
    private var selectedUsers: List<User> = emptyList()
    private var selectedIconUri: android.net.Uri? = null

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
        bindService(Intent(this, ChatService::class.java), serviceConnection, BIND_AUTO_CREATE)
    }

    override fun onStop() {
        super.onStop()
        unbindService(serviceConnection)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_create_group)

        dbHelper = ChatDbHelper(this)
        etGroupName = findViewById(R.id.etGroupName)
        rvMembers = findViewById(R.id.rvMembers)
        fabCreate = findViewById(R.id.fabCreate)
        ivGroupIcon = findViewById(R.id.ivGroupIcon)
        progressBar = findViewById(R.id.progressBar)
        val btnChangeIcon = findViewById<ImageButton>(R.id.btnChangeGroupIcon)

        val sp = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val myEmail = sp.getString("logged_in_email", "") ?: ""
        
        val allUsers = dbHelper.getAllUsers().filter { it.email != myEmail }
        
        adapter = SelectMemberAdapter(allUsers) { selected ->
            selectedUsers = selected
        }

        rvMembers.layoutManager = LinearLayoutManager(this)
        rvMembers.adapter = adapter

        val pickImage = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                selectedIconUri = result.data?.data
                ivGroupIcon.setImageURI(selectedIconUri)
            }
        }

        btnChangeIcon.setOnClickListener {
            val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            pickImage.launch(intent)
        }

        fabCreate.setOnClickListener {
            val groupName = etGroupName.text.toString().trim()
            val serverIp = "172.19.199.186"

            if (groupName.isEmpty()) {
                Toast.makeText(this, "Nama grup tidak boleh kosong", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (selectedUsers.isEmpty()) {
                Toast.makeText(this, "Pilih minimal satu anggota", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (selectedIconUri != null) {
                progressBar.visibility = android.view.View.VISIBLE
                progressBar.progress = 0
                FileUploadUtils.uploadFile(this, serverIp, selectedIconUri!!, { progress ->
                    runOnUiThread {
                        progressBar.progress = progress
                    }
                }) { url ->
                    runOnUiThread {
                        progressBar.visibility = android.view.View.GONE
                    }
                    createGroupFinal(groupName, myEmail, url)
                }
            } else {
                createGroupFinal(groupName, myEmail, null)
            }
        }
    }

    private fun createGroupFinal(groupName: String, adminEmail: String, iconUrl: String?) {
        val groupId = "group_${UUID.randomUUID()}"
        val group = Group(
            groupId = groupId,
            groupName = groupName,
            groupIcon = iconUrl,
            adminEmail = adminEmail
        )

        if (dbHelper.createGroup(group)) {
            for (user in selectedUsers) {
                dbHelper.addMemberToGroup(groupId, user.email)
            }
            
            sendGroupToServer(group, selectedUsers)

            runOnUiThread {
                Toast.makeText(this, "Grup berhasil dibuat", Toast.LENGTH_SHORT).show()
                finish()
            }
        } else {
            runOnUiThread {
                Toast.makeText(this, "Gagal membuat grup", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun sendGroupToServer(group: Group, members: List<User>) {
        val json = JSONObject()
        json.put("type", "create_group")
        json.put("groupId", group.groupId)
        json.put("groupName", group.groupName)
        json.put("groupIcon", group.groupIcon)
        json.put("adminEmail", group.adminEmail)
        
        val membersArray = JSONArray()
        for (m in members) { membersArray.put(m.email) }
        json.put("members", membersArray)

        chatService?.sendMessage(json.toString())
    }
}
