package com.dani.chatapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class GroupsFragment : Fragment() {

    private lateinit var rvGroups: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var dbHelper: ChatDbHelper
    private var myGroups = mutableListOf<Group>()

    private lateinit var groupAdapter: GroupAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_groups, container, false)
        rvGroups = view.findViewById(R.id.rvGroups)
        tvEmpty = view.findViewById(R.id.tvEmptyGroups)
        dbHelper = ChatDbHelper(requireContext())

        groupAdapter = GroupAdapter(emptyList()) { group ->
            // Buka Chat Grup (Logika sama dengan MainActivity tapi untuk grup)
            val intent = Intent(requireContext(), MainActivity::class.java)
            intent.putExtra("CHAT_WITH_USER", group.groupName)
            intent.putExtra("CHAT_WITH_GROUP_ID", group.groupId) // Flag bahwa ini chat grup
            startActivity(intent)
        }
        
        rvGroups.layoutManager = LinearLayoutManager(context)
        rvGroups.adapter = groupAdapter
        
        return view
    }

    override fun onResume() {
        super.onResume()
        loadGroups()
    }

    fun loadGroups() {
        val sp = requireContext().getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val myEmail = sp.getString("logged_in_email", "")?.lowercase() ?: ""
        if (myEmail.isEmpty()) return

        val groups = dbHelper.getMyGroups(myEmail)
        for (group in groups) {
            // Ambil pesan terakhir dari database untuk grup ini
            val lastMsg = dbHelper.getLastMessage(group.groupId, myEmail)
            if (lastMsg != null) {
                group.lastMessage = if (lastMsg.isDeleted) {
                    if (lastMsg.isMine) "Anda menghapus pesan ini" else "Pesan ini telah dihapus"
                } else if (lastMsg.message.isEmpty() && !lastMsg.imageUrl.isNullOrEmpty()) {
                    "[Gambar]"
                } else {
                    if (lastMsg.isMine) "Anda: ${lastMsg.message}" else "${lastMsg.senderName ?: "Anggota"}: ${lastMsg.message}"
                }
                group.lastMsgTimestamp = lastMsg.timestamp
            }
            // Ambil jumlah pesan belum dibaca khusus grup
            group.unreadCount = sp.getInt("unread_${group.groupId}", 0)
        }

        myGroups.clear()
        // Urutkan grup berdasarkan pesan terbaru
        myGroups.addAll(groups.sortedByDescending { it.lastMsgTimestamp })
        
        groupAdapter.updateData(myGroups)
        tvEmpty.visibility = if (myGroups.isEmpty()) View.VISIBLE else View.GONE
    }
}
