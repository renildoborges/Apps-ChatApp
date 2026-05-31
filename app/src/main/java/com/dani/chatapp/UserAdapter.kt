package com.dani.chatapp

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.core.content.ContextCompat
import coil.load
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class UserAdapter(private var users: List<User>, private val onClick: (User) -> Unit) :
    RecyclerView.Adapter<UserAdapter.UserViewHolder>() {

    class UserViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvUsername: TextView = view.findViewById(R.id.tvUsername)
        val tvLastMessage: TextView = view.findViewById(R.id.tvLastMessage)
        val tvUnreadCount: TextView = view.findViewById(R.id.tvUnreadCount)
        val tvAvatarInitials: TextView = view.findViewById(R.id.tvAvatarInitials)
        val ivUserAvatar: ImageView = view.findViewById(R.id.ivUserAvatar)
        val tvLastMsgTime: TextView = view.findViewById(R.id.tvLastMsgTime)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_user, parent, false)
        return UserViewHolder(view)
    }

    override fun onBindViewHolder(holder: UserViewHolder, position: Int) {
        val user = users[position]
        val sharedPref = holder.itemView.context.getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val alias = sharedPref.getString("alias_${user.email}", null)
        
        holder.tvUsername.text = alias ?: user.username

        // Logic Foto Profil
        if (!user.profileImage.isNullOrEmpty()) {
            if (user.profileImage!!.startsWith("http")) {
                holder.ivUserAvatar.load(user.profileImage) {
                    listener(onSuccess = { _, _ -> holder.tvAvatarInitials.visibility = View.GONE },
                             onError = { _, _ -> 
                                holder.ivUserAvatar.setImageResource(R.drawable.bg_avatar_placeholder)
                                holder.tvAvatarInitials.text = user.username.take(1).uppercase()
                                holder.tvAvatarInitials.visibility = View.VISIBLE
                             })
                }
            } else if (user.profileImage!!.startsWith("/")) {
                holder.ivUserAvatar.load(File(user.profileImage!!)) {
                    listener(onSuccess = { _, _ -> holder.tvAvatarInitials.visibility = View.GONE })
                }
            } else {
                try {
                    val decodedString = Base64.decode(user.profileImage, Base64.DEFAULT)
                    val bitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                    if (bitmap != null) {
                        holder.ivUserAvatar.setImageBitmap(bitmap)
                        holder.tvAvatarInitials.visibility = View.GONE
                    }
                } catch (e: Exception) {
                    holder.ivUserAvatar.setImageResource(R.drawable.bg_avatar_placeholder)
                    holder.tvAvatarInitials.text = user.username.take(1).uppercase()
                    holder.tvAvatarInitials.visibility = View.VISIBLE
                }
            }
        } else {
            holder.ivUserAvatar.setImageResource(R.drawable.bg_avatar_placeholder)
            holder.tvAvatarInitials.text = user.username.take(1).uppercase()
            holder.tvAvatarInitials.visibility = View.VISIBLE
        }

        if (user.lastMessage.isNotEmpty()) {
            val prefix = if (user.lastMsgIsMine) "Anda: " else ""
            holder.tvLastMessage.text = "$prefix${user.lastMessage}"
            holder.tvLastMessage.setTextColor(ContextCompat.getColor(holder.itemView.context, R.color.text_secondary))
        } else {
            holder.tvLastMessage.text = "Ketuk untuk memulai chat"
            holder.tvLastMessage.setTextColor(ContextCompat.getColor(holder.itemView.context, R.color.text_secondary))
        }

        if (user.lastMessage.isNotEmpty()) {
            holder.tvLastMessage.visibility = View.VISIBLE
            
            // Tampilkan Waktu
            if (user.lastMsgTimestamp > 0) {
                val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
                holder.tvLastMsgTime.text = sdf.format(Date(user.lastMsgTimestamp))
                holder.tvLastMsgTime.visibility = View.VISIBLE
            } else {
                holder.tvLastMsgTime.visibility = View.GONE
            }
        } else {
            holder.tvLastMessage.visibility = View.VISIBLE
            holder.tvLastMsgTime.visibility = View.GONE
        }

        if (user.unreadCount > 0) {
            holder.tvUnreadCount.text = user.unreadCount.toString()
            holder.tvUnreadCount.visibility = View.VISIBLE
            holder.tvLastMsgTime.setTextColor(ContextCompat.getColor(holder.itemView.context, R.color.primary))
        } else {
            holder.tvUnreadCount.visibility = View.GONE
            holder.tvLastMsgTime.setTextColor(ContextCompat.getColor(holder.itemView.context, R.color.text_secondary))
        }

        holder.itemView.setOnClickListener { onClick(user) }
    }

    override fun getItemCount() = users.size

    fun updateData(newUsers: List<User>) {
        users = newUsers
        notifyDataSetChanged()
    }
}