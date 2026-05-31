package com.dani.chatapp

import android.graphics.BitmapFactory
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class SelectMemberAdapter(
    private val userList: List<User>,
    private val onSelectionChanged: (List<User>) -> Unit
) : RecyclerView.Adapter<SelectMemberAdapter.MemberViewHolder>() {

    private val selectedUsers = mutableListOf<User>()

    class MemberViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivProfile: ImageView = view.findViewById(R.id.ivProfile)
        val tvName: TextView = view.findViewById(R.id.tvUsername)
        val checkBox: CheckBox = view.findViewById(R.id.cbSelect)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MemberViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_select_member, parent, false)
        return MemberViewHolder(view)
    }

    override fun onBindViewHolder(holder: MemberViewHolder, position: Int) {
        val user = userList[position]
        holder.tvName.text = user.username
        
        holder.checkBox.setOnCheckedChangeListener(null)
        holder.checkBox.isChecked = selectedUsers.contains(user)
        
        holder.checkBox.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) selectedUsers.add(user)
            else selectedUsers.remove(user)
            onSelectionChanged(selectedUsers)
        }

        user.profileImage?.let { img ->
            try {
                val decodedString = Base64.decode(img, Base64.DEFAULT)
                val bitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                holder.ivProfile.setImageBitmap(bitmap)
            } catch (e: Exception) {
                holder.ivProfile.setImageResource(R.drawable.bg_avatar_placeholder)
            }
        } ?: holder.ivProfile.setImageResource(R.drawable.bg_avatar_placeholder)
    }

    override fun getItemCount(): Int = userList.size
}
