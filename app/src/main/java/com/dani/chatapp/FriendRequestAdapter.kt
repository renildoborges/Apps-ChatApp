package com.dani.chatapp

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import coil.transform.CircleCropTransformation

class FriendRequestAdapter(
    private val requests: List<User>,
    private val onAcceptClick: (User) -> Unit
) : RecyclerView.Adapter<FriendRequestAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivProfile: ImageView = view.findViewById(R.id.ivUserProfile)
        val tvName: TextView = view.findViewById(R.id.tvUserName)
        val tvEmail: TextView = view.findViewById(R.id.tvUserEmail)
        val btnAccept: Button = view.findViewById(R.id.btnAction)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_user_friend, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val user = requests[position]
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

        holder.btnAccept.text = "Terima"
        holder.btnAccept.setOnClickListener { onAcceptClick(user) }
    }

    override fun getItemCount() = requests.size
}
