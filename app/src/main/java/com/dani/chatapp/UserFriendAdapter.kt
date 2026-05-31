package com.dani.chatapp

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import coil.load
import coil.transform.CircleCropTransformation

open class UserFriendAdapter(
    private var users: List<User>,
    private val myEmail: String,
    private val dbHelper: ChatDbHelper,
    private val onAddClick: (User) -> Unit,
    private val onDeleteClick: (User) -> Unit = {},
    private val onCancelClick: (User) -> Unit = {}
) : RecyclerView.Adapter<UserFriendAdapter.ViewHolder>() {

    open class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivProfile: ImageView = view.findViewById(R.id.ivUserProfile)
        val tvName: TextView = view.findViewById(R.id.tvUserName)
        val tvEmail: TextView = view.findViewById(R.id.tvUserEmail)
        val btnAction: Button = view.findViewById(R.id.btnAction)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_user_friend, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val user = users[position]
        holder.tvName.text = user.username
        holder.tvEmail.text = user.email
        
        val profileUrl = if (user.profileImage?.startsWith("http") == true) user.profileImage 
                         else "http://172.19.199.186:8080${user.profileImage}"

        holder.ivProfile.load(profileUrl) {
            crossfade(true)
            placeholder(R.drawable.bg_avatar_placeholder)
            error(R.drawable.bg_avatar_placeholder)
            transformations(CircleCropTransformation())
        }

        val status = dbHelper.getFriendStatus(myEmail, user.email)
        
        // Klik untuk lihat profil
        holder.itemView.setOnClickListener {
            val intent = Intent(holder.itemView.context, ViewProfileActivity::class.java)
            intent.putExtra("user_data", user)
            holder.itemView.context.startActivity(intent)
        }

        when (status) {
            "accepted" -> {
                holder.btnAction.visibility = View.GONE
            }
            "pending" -> {
                holder.btnAction.text = "Batal"
                holder.btnAction.visibility = View.VISIBLE
                holder.btnAction.setOnClickListener { onCancelClick(user) }
            }
            else -> {
                holder.btnAction.text = "Tambah"
                holder.btnAction.visibility = View.VISIBLE
                holder.btnAction.setOnClickListener { onAddClick(user) }
            }
        }
    }

    override fun getItemCount() = users.size

    fun updateData(newUsers: List<User>) {
        this.users = newUsers
        notifyDataSetChanged()
    }
}
