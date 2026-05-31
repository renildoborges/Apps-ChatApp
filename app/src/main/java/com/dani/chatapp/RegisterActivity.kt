package com.dani.chatapp

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

class RegisterActivity : AppCompatActivity() {

    private lateinit var dbHelper: ChatDbHelper
    private val client = OkHttpClient()
    private val serverIp = "172.19.199.186" // Pastikan IP ini sesuai dengan server Anda

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        dbHelper = ChatDbHelper(this)

        val etUsername = findViewById<EditText>(R.id.etRegUsername)
        val etEmail = findViewById<EditText>(R.id.etRegEmail)
        val etPassword = findViewById<EditText>(R.id.etRegPassword)
        val btnRegister = findViewById<Button>(R.id.btnRegister)
        val tvBackToLogin = findViewById<TextView>(R.id.tvBackToLogin)

        btnRegister.setOnClickListener {
            val username = etUsername.text.toString().trim()
            val email = etEmail.text.toString().trim().lowercase()
            val password = etPassword.text.toString().trim()

            if (username.isNotEmpty() && email.isNotEmpty() && password.isNotEmpty()) {
                registerToServer(username, email, password)
            } else {
                Toast.makeText(this, "Semua data harus diisi", Toast.LENGTH_SHORT).show()
            }
        }

        tvBackToLogin.setOnClickListener { finish() }
    }

    private fun registerToServer(username: String, email: String, pass: String) {
        val json = JSONObject()
        json.put("username", username)
        json.put("email", email)
        json.put("password", pass)

        val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url("http://$serverIp:8080/register") // Asumsi endpoint server Anda adalah /register
            .post(body)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    Toast.makeText(this@RegisterActivity, "Gagal terhubung ke server: ${e.message}", Toast.LENGTH_LONG).show()
                    // Opsional: Simpan lokal jika server mati
                    // saveLocally(username, email, pass)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseBody = response.body?.string()
                runOnUiThread {
                    if (response.isSuccessful) {
                        // Jika server berhasil, simpan juga di lokal sebagai cache
                        dbHelper.registerUser(username, email, pass)
                        Toast.makeText(this@RegisterActivity, "Registrasi Berhasil!", Toast.LENGTH_SHORT).show()
                        finish()
                    } else {
                        val errorMsg = try { JSONObject(responseBody ?: "").getString("message") } catch (e: Exception) { "Email sudah terdaftar" }
                        Toast.makeText(this@RegisterActivity, "Gagal: $errorMsg", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        })
    }
}
