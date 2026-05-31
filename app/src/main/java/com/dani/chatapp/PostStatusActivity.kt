package com.dani.chatapp

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import coil.load
import com.google.android.material.floatingactionbutton.FloatingActionButton
import org.json.JSONObject

class PostStatusActivity : AppCompatActivity() {

    private lateinit var ivPreview: ImageView
    private lateinit var etCaption: EditText
    private lateinit var btnSend: FloatingActionButton
    private lateinit var btnBack: ImageButton
    private lateinit var progressBar: ProgressBar

    private var imageUri: Uri? = null
    private lateinit var dbHelper: ChatDbHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_post_status)

        dbHelper = ChatDbHelper(this)
        val uriString = intent.getStringExtra("image_uri")
        if (uriString == null) {
            finish()
            return
        }
        imageUri = Uri.parse(uriString)

        ivPreview = findViewById(R.id.ivPreview)
        etCaption = findViewById(R.id.etCaption)
        btnSend = findViewById(R.id.btnSendStatus)
        btnBack = findViewById(R.id.btnBack)
        progressBar = findViewById(R.id.progressBar)

        ivPreview.load(imageUri)

        btnBack.setOnClickListener { finish() }

        btnSend.setOnClickListener {
            uploadAndPostStatus()
        }
    }

    private fun uploadAndPostStatus() {
        val uri = imageUri ?: return
        val caption = etCaption.text.toString()
        
        progressBar.visibility = View.VISIBLE
        btnSend.isEnabled = false

        val serverIp = "172.19.199.186"
        FileUploadUtils.uploadFile(this, serverIp, uri) { url ->
            if (url != null) {
                val sp = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
                val email = sp.getString("logged_in_email", "") ?: ""
                val name = sp.getString("logged_in_name", "User") ?: "User"
                val profile = sp.getString("img_$email", null)

                val timestamp = System.currentTimeMillis()
                val success = dbHelper.saveStatus(email, name, profile, url, caption, "image", timestamp)
                
                if (success) {
                    // Beritahu HomeActivity untuk kirim ke server via WebSocket jika memungkinkan
                    // Namun karena WebSocket ada di HomeActivity, kita bisa kirim BroadCast atau 
                    // biarkan HomeActivity yang menangani result
                    
                    val resultIntent = android.content.Intent()
                    resultIntent.putExtra("status_url", url)
                    resultIntent.putExtra("status_caption", caption)
                    resultIntent.putExtra("status_time", timestamp)
                    setResult(RESULT_OK, resultIntent)
                    finish()
                } else {
                    runOnUiThread {
                        progressBar.visibility = View.GONE
                        btnSend.isEnabled = true
                        Toast.makeText(this, "Gagal menyimpan status ke database lokal", Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                runOnUiThread {
                    progressBar.visibility = View.GONE
                    btnSend.isEnabled = true
                    Toast.makeText(this, "Gagal mengunggah gambar", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
