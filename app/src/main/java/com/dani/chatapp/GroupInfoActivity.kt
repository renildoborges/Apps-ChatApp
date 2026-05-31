package com.dani.chatapp

import android.content.Context
import android.os.Bundle
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load

class GroupInfoActivity : AppCompatActivity() {

    private lateinit var dbHelper: ChatDbHelper
    private lateinit var ivGroupIcon: ImageView
    private lateinit var tvGroupName: TextView
    private lateinit var tvMemberCount: TextView
    private lateinit var rvMembers: RecyclerView
    private lateinit var adapter: UserAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_group_info)

        dbHelper = ChatDbHelper(this)
        val groupId = intent.getStringExtra("GROUP_ID") ?: ""

        ivGroupIcon = findViewById(R.id.ivGroupIconInfo)
        tvGroupName = findViewById(R.id.tvGroupNameInfo)
        tvMemberCount = findViewById(R.id.tvMemberCountInfo)
        rvMembers = findViewById(R.id.rvMembersInfo)
        val btnBack = findViewById<ImageButton>(R.id.btnBackInfo)

        btnBack.setOnClickListener { finish() }

        loadGroupData(groupId)
    }

    private fun loadGroupData(groupId: String) {
        val sp = getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val myEmail = sp.getString("logged_in_email", "") ?: ""
        
        val groups = dbHelper.getMyGroups(myEmail)
        val group = groups.find { it.groupId == groupId }

        if (group != null) {
            tvGroupName.text = group.groupName
            if (!group.groupIcon.isNullOrEmpty()) {
                ivGroupIcon.load(group.groupIcon) {
                    placeholder(R.drawable.bg_avatar_placeholder)
                    error(R.drawable.bg_avatar_placeholder)
                }
            }

            val members = dbHelper.getGroupMembers(groupId)
            tvMemberCount.text = "${members.size} Anggota"
            
            adapter = UserAdapter(members) { user ->
                // Opsional: Klik anggota untuk lihat profil
            }
            rvMembers.layoutManager = LinearLayoutManager(this)
            rvMembers.adapter = adapter
        }
    }
}
