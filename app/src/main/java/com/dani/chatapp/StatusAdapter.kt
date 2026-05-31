package com.dani.chatapp

import android.graphics.BitmapFactory
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import java.io.File

class StatusAdapter(
    private var statusList: List<Status>,
    private val myEmail: String,
    private val onClick: (Status) -> Unit,
    private val onLongClick: (Status) -> Unit = {}
) : RecyclerView.Adapter<StatusAdapter.StatusViewHolder>() {

    class StatusViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivProfile: ImageView = view.findViewById(R.id.ivStatusProfile)
        val tvUsername: TextView = view.findViewById(R.id.tvStatusUsername)
        val tvTime: TextView = view.findViewById(R.id.tvStatusTime)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StatusViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_status, parent, false)
        return StatusViewHolder(view)
    }

    override fun onBindViewHolder(holder: StatusViewHolder, position: Int) {
        val status = statusList[position]
        holder.tvUsername.text = status.username
        holder.tvTime.text = TimeAgo.getTimeAgo(status.timestamp)

        status.userProfile?.let { img ->
            if (img.startsWith("http")) {
                holder.ivProfile.load(img)
            } else if (img.startsWith("/")) {
                holder.ivProfile.load(File(img))
            } else {
                try {
                    val decodedString = Base64.decode(img, Base64.DEFAULT)
                    val bitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                    holder.ivProfile.setImageBitmap(bitmap)
                } catch (e: Exception) {
                    holder.ivProfile.setImageResource(R.drawable.bg_avatar_placeholder)
                }
            }
        } ?: run {
            holder.ivProfile.setImageResource(R.drawable.bg_avatar_placeholder)
        }

        holder.itemView.setOnClickListener { onClick(status) }
        
        holder.itemView.setOnLongClickListener {
            if (status.userEmail.lowercase() == myEmail.lowercase()) {
                onLongClick(status)
                true
            } else {
                false
            }
        }
    }

    override fun getItemCount(): Int = statusList.size

    fun updateData(newList: List<Status>) {
        statusList = newList
        notifyDataSetChanged()
    }
}
