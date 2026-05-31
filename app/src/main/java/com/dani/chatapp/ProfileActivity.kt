package com.dani.chatapp

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import coil.load
import com.google.android.material.textfield.TextInputEditText
import java.io.File

class ProfileActivity : AppCompatActivity() {

    private lateinit var ivProfileImage: ImageView
    private lateinit var tvProfileInitials: TextView
    private lateinit var etUsername: TextInputEditText
    private lateinit var progressBar: ProgressBar
    private var loggedInEmail: String? = null
    private var selectedImageUri: Uri? = null
    
    private lateinit var dbHelper: ChatDbHelper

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
        setContentView(R.layout.activity_profile)

        dbHelper = ChatDbHelper(this)

        val sharedPref = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        loggedInEmail = sharedPref.getString("logged_in_email", "")
        val currentUsername = sharedPref.getString("logged_in_user", "")
        val currentImage = sharedPref.getString("img_$loggedInEmail", null)

        ivProfileImage = findViewById(R.id.ivProfileImage)
        tvProfileInitials = findViewById(R.id.tvProfileInitials)
        etUsername = findViewById(R.id.etProfileUsername)
        progressBar = findViewById(R.id.profileProgressBar)
        val tvEmail = findViewById<TextView>(R.id.tvProfileEmail)
        val btnSave = findViewById<Button>(R.id.btnSaveProfile)
        val btnChangePhoto = findViewById<ImageButton>(R.id.btnChangePhoto)
        val btnBack = findViewById<ImageButton>(R.id.btnBackProfile)

        tvEmail.text = loggedInEmail
        etUsername.setText(currentUsername)
        
        loadProfileImage(currentImage, currentUsername)

        ivProfileImage.setOnClickListener {
            val intent = Intent(this, FullScreenImageActivity::class.java)
            if (selectedImageUri != null) {
                intent.putExtra("image_base64", selectedImageUri.toString())
            } else {
                intent.putExtra("image_base64", currentImage)
            }
            startActivity(intent)
        }

        btnBack.setOnClickListener { finish() }

        val pickImageLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                selectedImageUri = result.data?.data
                if (selectedImageUri != null) {
                    ivProfileImage.setImageURI(selectedImageUri)
                    tvProfileInitials.visibility = View.GONE
                }
            }
        }

        btnChangePhoto.setOnClickListener {
            val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            pickImageLauncher.launch(intent)
        }

        btnSave.setOnClickListener {
            val newUsername = etUsername.text.toString().trim()
            val serverIp = "172.19.199.186"

            if (newUsername.isNotEmpty() && loggedInEmail != null) {
                if (selectedImageUri != null) {
                    progressBar.visibility = View.VISIBLE
                    progressBar.progress = 0
                    FileUploadUtils.uploadFile(this, serverIp, selectedImageUri!!, { progress ->
                        runOnUiThread {
                            progressBar.progress = progress
                        }
                    }) { url ->
                        runOnUiThread {
                            progressBar.visibility = View.GONE
                        }
                        if (url != null) {
                            saveProfileLocally(loggedInEmail!!, newUsername, url)
                        } else {
                            runOnUiThread {
                                Toast.makeText(this, "Gagal mengupload foto profil", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                } else {
                    saveProfileLocally(loggedInEmail!!, newUsername, currentImage)
                }
            }
        }
    }

    private fun loadProfileImage(path: String?, username: String?) {
        if (!path.isNullOrEmpty()) {
            if (path.startsWith("http")) {
                ivProfileImage.load(path)
                tvProfileInitials.visibility = View.GONE
            } else if (path.startsWith("/")) {
                ivProfileImage.load(File(path))
                tvProfileInitials.visibility = View.GONE
            } else {
                try {
                    val decodedString = Base64.decode(path, Base64.DEFAULT)
                    val bitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                    ivProfileImage.setImageBitmap(bitmap)
                    tvProfileInitials.visibility = View.GONE
                } catch (e: Exception) {
                    tvProfileInitials.text = username?.take(1)?.uppercase()
                    tvProfileInitials.visibility = View.VISIBLE
                }
            }
        } else {
            tvProfileInitials.text = username?.take(1)?.uppercase()
            tvProfileInitials.visibility = View.VISIBLE
        }
    }

    private fun saveProfileLocally(email: String, username: String, profileUrl: String?) {
        val success = dbHelper.updateProfile(email, username, profileUrl)
        if (success) {
            val sp = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
            sp.edit().apply {
                putString("logged_in_user", username)
                if (profileUrl != null) {
                    putString("img_$email", profileUrl)
                }
                apply()
            }

            // Send update to server so others can see it
            val json = org.json.JSONObject()
            json.put("type", "update_profile")
            json.put("email", email)
            json.put("username", username)
            json.put("profile_image", profileUrl ?: "")
            chatService?.sendMessage(json.toString())

            runOnUiThread {
                Toast.makeText(this, "Profil diperbarui!", Toast.LENGTH_SHORT).show()
                finish()
            }
        } else {
            runOnUiThread {
                Toast.makeText(this, "Gagal memperbarui profil!", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
