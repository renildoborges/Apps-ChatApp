package com.dani.chatapp

import android.content.Context
import android.content.Intent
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

class LoginActivity : AppCompatActivity() {

    private lateinit var dbHelper: ChatDbHelper
    private val client = OkHttpClient()
    private val serverIp = "172.19.199.186" // Pastikan IP ini sama dengan di RegisterActivity

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        dbHelper = ChatDbHelper(this)

        val sharedPref = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        if (sharedPref.getString("logged_in_email", null) != null) {
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_login)

        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val tvRegister = findViewById<TextView>(R.id.tvRegister)

        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim().lowercase()
            val password = etPassword.text.toString().trim()

            if (email.isNotEmpty() && password.isNotEmpty()) {
                loginToServer(email, password)
            } else {
                Toast.makeText(this, "Isi email dan password!", Toast.LENGTH_SHORT).show()
            }
        }

        tvRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun loginToServer(email: String, pass: String) {
        val json = JSONObject()
        json.put("email", email)
        json.put("password", pass)

        val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url("http://$serverIp:8080/login")
            .post(body)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    // Jika gagal konek, coba cek lokal sebagai fallback
                    val user = dbHelper.loginUser(email, pass)
                    if (user != null) {
                        saveSessionAndGo(user)
                    } else {
                        Toast.makeText(this@LoginActivity, "Gagal terhubung ke server", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseBody = response.body?.string()
                runOnUiThread {
                    if (response.isSuccessful && responseBody != null) {
                        val userJson = JSONObject(responseBody).getJSONObject("user")
                        val user = User(
                            id = userJson.optString("id"),
                            username = userJson.getString("username"),
                            email = userJson.getString("email"),
                            profileImage = if (userJson.isNull("profile_image")) null else userJson.getString("profile_image")
                        )
                        // Simpan ke SQLite lokal agar data terbaru tersinkron
                        dbHelper.saveUser(user) 
                        saveSessionAndGo(user)
                    } else {
                        Toast.makeText(this@LoginActivity, "Email atau Password salah!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        })
    }

    private fun saveSessionAndGo(user: User) {
        val sp = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val editor = sp.edit()
        editor.putString("logged_in_email", user.email)
        editor.putString("logged_in_user", user.username)
        editor.putString("img_${user.email}", user.profileImage)
        editor.apply()

        val serviceIntent = Intent(this, ChatService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }

        Toast.makeText(this, "Login Berhasil", Toast.LENGTH_SHORT).show()
        val intent = Intent(this, HomeActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        finish()
    }
}
