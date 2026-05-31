package com.dani.chatapp

import android.content.*
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import android.util.Base64
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class ViewProfileActivity : AppCompatActivity() {

    private lateinit var dbHelper: ChatDbHelper
    private var chatService: ChatService? = null
    private var isBound = false
    private var myEmail: String = ""
    private lateinit var btnFriendAction: Button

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
                val user = intent.getSerializableExtra("user_data") as? User
                user?.let { updateFriendshipUI(it) }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_profile)

        dbHelper = ChatDbHelper(this)
        val sharedPref = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        myEmail = sharedPref.getString("logged_in_email", "")?.lowercase() ?: ""

        val user = intent.getSerializableExtra("user_data") as? User

        val ivProfile = findViewById<ImageView>(R.id.ivViewProfileImage)
        val tvInitials = findViewById<TextView>(R.id.tvViewProfileInitials)
        val tvUsername = findViewById<TextView>(R.id.tvViewProfileUsername)
        val tvEmail = findViewById<TextView>(R.id.tvViewProfileEmail)
        val tvHeader = findViewById<TextView>(R.id.tvHeaderName)
        val btnBack = findViewById<ImageButton>(R.id.btnBackViewProfile)
        val btnChat = findViewById<Button>(R.id.btnStartChat)
        btnFriendAction = findViewById(R.id.btnFriendAction)

        user?.let { currentUser ->
            updateFriendshipUI(currentUser)
            
            val savedDisplayName = sharedPref.getString("alias_${currentUser.email}", null)
            tvUsername.text = savedDisplayName ?: currentUser.username
            tvHeader.text = savedDisplayName ?: currentUser.username

            tvUsername.setOnClickListener {
                if (currentUser.email != myEmail) {
                    showEditAliasDialog(currentUser)
                }
            }

            if (currentUser.email == myEmail) {
                tvEmail.text = currentUser.email
                tvEmail.visibility = View.VISIBLE
                btnFriendAction.visibility = View.GONE
                btnChat.visibility = View.GONE
            } else {
                tvEmail.visibility = View.GONE
            }

            if (!currentUser.profileImage.isNullOrEmpty()) {
                try {
                    val bitmap = if (currentUser.profileImage!!.startsWith("/")) {
                        BitmapFactory.decodeFile(currentUser.profileImage)
                    } else {
                        val decodedString = Base64.decode(currentUser.profileImage, Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                    }
                    if (bitmap != null) {
                        ivProfile.setImageBitmap(bitmap)
                        tvInitials.visibility = View.GONE
                    } else {
                        tvInitials.text = currentUser.username.take(1).uppercase()
                        ivProfile.setImageResource(R.drawable.bg_avatar_placeholder)
                    }
                } catch (e: Exception) {
                    tvInitials.text = currentUser.username.take(1).uppercase()
                }
            } else {
                tvInitials.text = currentUser.username.take(1).uppercase()
                ivProfile.setImageResource(R.drawable.bg_avatar_placeholder)
            }

            btnFriendAction.setOnClickListener {
                handleFriendshipAction(currentUser)
            }

            btnChat.setOnClickListener {
                val intentChat = Intent(this, MainActivity::class.java)
                intentChat.putExtra("CHAT_WITH_EMAIL", currentUser.email)
                intentChat.putExtra("CHAT_WITH_USER", currentUser.username)
                startActivity(intentChat)
            }
        }

        ivProfile.setOnClickListener {
            val profileToShow = user?.profileImage
            if (!profileToShow.isNullOrEmpty()) {
                val intent = Intent(this, FullScreenImageActivity::class.java)
                intent.putExtra("image_base64", profileToShow)
                startActivity(intent)
            } else {
                Toast.makeText(this, "Teman tidak memiliki foto profil", Toast.LENGTH_SHORT).show()
            }
        }

        btnBack.setOnClickListener { finish() }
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

    private fun updateFriendshipUI(user: User) {
        val status = dbHelper.getFriendStatus(myEmail, user.email)
        when (status) {
            "accepted" -> {
                btnFriendAction.text = "HAPUS PERTEMANAN"
                btnFriendAction.backgroundTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#FF5252"))
            }
            "pending" -> {
                btnFriendAction.text = "BATALKAN PERMINTAAN"
                btnFriendAction.backgroundTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.GRAY)
            }
            else -> {
                btnFriendAction.text = "TAMBAH TEMAN"
                btnFriendAction.backgroundTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#25D366"))
            }
        }
    }

    private fun handleFriendshipAction(user: User) {
        val status = dbHelper.getFriendStatus(myEmail, user.email)
        when (status) {
            "accepted" -> {
                AlertDialog.Builder(this)
                    .setTitle("Hapus Pertemanan")
                    .setMessage("Apakah Anda yakin ingin menghapus ${user.username} dari daftar teman?")
                    .setPositiveButton("Hapus") { _, _ ->
                        removeFriend(user)
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
            "pending" -> cancelFriendRequest(user)
            else -> sendFriendRequest(user)
        }
    }

    private fun sendFriendRequest(user: User) {
        val json = JSONObject()
        json.put("type", "send_friend_request")
        json.put("from", myEmail)
        json.put("to", user.email)
        chatService?.sendMessage(json.toString())
        
        dbHelper.sendFriendRequest(myEmail, user.email)
        updateFriendshipUI(user)
        Toast.makeText(this, "Permintaan pertemanan dikirim", Toast.LENGTH_SHORT).show()
    }

    private fun cancelFriendRequest(user: User) {
        val json = JSONObject()
        json.put("type", "cancel_friend_request")
        json.put("from", myEmail)
        json.put("to", user.email)
        chatService?.sendMessage(json.toString())

        dbHelper.deleteFriend(myEmail, user.email)
        updateFriendshipUI(user)
    }

    private fun removeFriend(user: User) {
        val json = JSONObject()
        json.put("type", "remove_friend")
        json.put("myEmail", myEmail)
        json.put("targetEmail", user.email)
        chatService?.sendMessage(json.toString())
        
        dbHelper.deleteFriend(myEmail, user.email)
        updateFriendshipUI(user)
        Toast.makeText(this, "Pertemanan dihapus", Toast.LENGTH_SHORT).show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1001 && resultCode == RESULT_OK) {
            val imageUri = data?.data
            if (imageUri != null) {
                val user = intent.getSerializableExtra("user_data") as? User
                user?.let {
                    val internalPath = saveWallpaperToInternal(imageUri, it.email)
                    if (internalPath != null) {
                        val sharedPref = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
                        sharedPref.edit().putString("wallpaper_${it.email}", internalPath).apply()
                        Toast.makeText(this, "Wallpaper chat berhasil diubah!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "Gagal menyimpan wallpaper", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun saveWallpaperToInternal(uri: Uri, userEmail: String): String? {
        return try {
            val inputStream = contentResolver.openInputStream(uri)
            val bitmap = BitmapFactory.decodeStream(inputStream)
            val file = File(filesDir, "wallpaper_$userEmail.jpg")
            val outputStream = FileOutputStream(file)
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
            outputStream.close()
            inputStream?.close()
            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun showEditAliasDialog(user: User) {
        val editText = EditText(this)
        val sharedPref = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val currentAlias = sharedPref.getString("alias_${user.email}", user.username)
        editText.setText(currentAlias)
        editText.setPadding(50, 40, 50, 40)

        AlertDialog.Builder(this)
            .setTitle("Beri Nama Panggilan")
            .setMessage("Nama ini hanya akan terlihat oleh Anda.")
            .setView(editText)
            .setPositiveButton("Simpan") { _, _ ->
                val newAlias = editText.text.toString()
                if (newAlias.isNotEmpty()) {
                    sharedPref.edit().putString("alias_${user.email}", newAlias).apply()
                    findViewById<TextView>(R.id.tvViewProfileUsername).text = newAlias
                    findViewById<TextView>(R.id.tvHeaderName).text = newAlias
                    Toast.makeText(this, "Nama panggilan disimpan!", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }
}