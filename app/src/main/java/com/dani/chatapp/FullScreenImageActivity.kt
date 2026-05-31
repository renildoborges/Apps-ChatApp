package com.dani.chatapp

import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.Base64
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import coil.load
import java.io.File

class FullScreenImageActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_full_screen_image)

        val imageBase64 = intent.getStringExtra("image_base64")
        val ivFullScreen = findViewById<ImageView>(R.id.ivFullScreen)
        val btnBack = findViewById<ImageButton>(R.id.btnBackFull)

        if (!imageBase64.isNullOrEmpty()) {
            when {
                imageBase64.startsWith("http") -> {
                    ivFullScreen.load(imageBase64) {
                        placeholder(R.drawable.bg_avatar_placeholder)
                        error(R.drawable.bg_avatar_placeholder)
                    }
                }
                imageBase64.startsWith("content://") || imageBase64.startsWith("file://") -> {
                    ivFullScreen.load(android.net.Uri.parse(imageBase64))
                }
                imageBase64.startsWith("/") -> {
                    ivFullScreen.load(File(imageBase64))
                }
                else -> {
                    try {
                        val decodedString = Base64.decode(imageBase64, Base64.DEFAULT)
                        val bitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                        ivFullScreen.setImageBitmap(bitmap)
                    } catch (e: Exception) {
                        ivFullScreen.setImageResource(R.drawable.bg_avatar_placeholder)
                    }
                }
            }
        } else {
            ivFullScreen.setImageResource(R.drawable.bg_avatar_placeholder)
        }

        btnBack.setOnClickListener { finish() }
        
        // Klik di mana saja pada gambar untuk menutup (opsional, seperti gallery)
        ivFullScreen.setOnClickListener { finish() }
    }
}