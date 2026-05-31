package com.dani.chatapp

import android.content.Intent
import android.graphics.BitmapFactory
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GroupAdapter(private var groupList: List<Group>, private val onClick: (Group) -> Unit) :
    RecyclerView.Adapter<GroupAdapter.GroupViewHolder>() {

    class GroupViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(R.id.ivGroupIcon)
        val tvName: TextView = view.findViewById(R.id.tvGroupName)
        val tvLastMsg: TextView = view.findViewById(R.id.tvGroupLastMsg)
        val tvTime: TextView = view.findViewById(R.id.tvGroupTime)
        val tvUnread: TextView = view.findViewById(R.id.tvGroupUnread)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GroupViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_group, parent, false)
        return GroupViewHolder(view)
    }

    override fun onBindViewHolder(holder: GroupViewHolder, position: Int) {
        val group = groupList[position]
        holder.tvName.text = group.groupName
        holder.tvLastMsg.text = if (group.lastMessage.isEmpty()) "Belum ada pesan" else group.lastMessage
        
        if (group.lastMsgTimestamp > 0) {
            val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
            holder.tvTime.text = sdf.format(Date(group.lastMsgTimestamp))
        } else {
            holder.tvTime.text = ""
        }

        if (group.unreadCount > 0) {
            holder.tvUnread.visibility = View.VISIBLE
            holder.tvUnread.text = group.unreadCount.toString()
        } else {
            holder.tvUnread.visibility = View.GONE
        }

        group.groupIcon?.let { img ->
            try {
                val decodedString = Base64.decode(img, Base64.DEFAULT)
                val bitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                holder.ivIcon.setImageBitmap(bitmap)
            } catch (e: Exception) {
                holder.ivIcon.setImageResource(android.R.drawable.ic_menu_gallery)
            }
        } ?: run {
            holder.ivIcon.setImageResource(android.R.drawable.ic_menu_gallery)
        }

        holder.ivIcon.setOnClickListener {
            if (!group.groupIcon.isNullOrEmpty()) {
                val intent = Intent(holder.itemView.context, FullScreenImageActivity::class.java)
                intent.putExtra("image_base64", group.groupIcon)
                holder.itemView.context.startActivity(intent)
            }
        }

        holder.itemView.setOnClickListener { onClick(group) }
    }

    override fun getItemCount(): Int = groupList.size

    fun updateData(newList: List<Group>) {
        groupList = newList
        notifyDataSetChanged()
    }
}
