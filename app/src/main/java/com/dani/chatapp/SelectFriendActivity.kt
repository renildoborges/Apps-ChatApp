package com.dani.chatapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class SelectFriendActivity : AppCompatActivity() {

    private lateinit var rvFriends: RecyclerView
    private lateinit var dbHelper: ChatDbHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_select_friend)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Pilih Teman"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { finish() }

        dbHelper = ChatDbHelper(this)
        rvFriends = findViewById(R.id.rvFriends)
        rvFriends.layoutManager = LinearLayoutManager(this)

        loadFriends()
    }

    private fun loadFriends() {
        val sp = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val myEmail = sp.getString("logged_in_email", "") ?: ""
        val friends = dbHelper.getAcceptedFriends(myEmail)

        val adapter = UserFriendAdapter(friends, myEmail, dbHelper, 
            onAddClick = { /* Tidak digunakan di sini */ },
            onDeleteClick = { /* Tidak digunakan di sini */ }
        )
        
        // Override behavior klik untuk mulai chat
        rvFriends.adapter = object : UserFriendAdapter(friends, myEmail, dbHelper, {}, {}) {
            override fun onBindViewHolder(holder: ViewHolder, position: Int) {
                super.onBindViewHolder(holder, position)
                val user = friends[position]
                holder.btnAction.text = "Chat"
                holder.btnAction.isEnabled = true
                holder.btnAction.setOnClickListener {
                    val intent = Intent(this@SelectFriendActivity, MainActivity::class.java)
                    intent.putExtra("target_user_email", user.email)
                    intent.putExtra("target_user_name", user.username)
                    startActivity(intent)
                    finish()
                }
                
                holder.itemView.setOnClickListener {
                    holder.btnAction.performClick()
                }
            }
        }
    }
}
