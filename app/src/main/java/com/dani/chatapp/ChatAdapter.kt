package com.dani.chatapp

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import androidx.core.content.ContextCompat
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ChatAdapter(
    private val messages: MutableList<ChatMessage>,
    private val onLongClick: (ChatMessage, Int) -> Unit,
    private val onReplyClick: (ChatMessage) -> Unit
) : RecyclerView.Adapter<ChatAdapter.ChatViewHolder>() {

    class ChatViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvSenderName: TextView = view.findViewById(R.id.tvSenderName)
        val textMsg: TextView = view.findViewById(R.id.tvChatMessage)
        val textTime: TextView = view.findViewById(R.id.tvChatTime)
        val cardBubble: CardView = view.findViewById(R.id.cardChatBubble)
        val llReplyContent: View = view.findViewById(R.id.llReplyContent)
        val tvReplyName: TextView = view.findViewById(R.id.tvReplyName)
        val tvReplyMsg: TextView = view.findViewById(R.id.tvReplyMsg)
        val viewReplyAccent: View = view.findViewById(R.id.viewReplyAccent)
        val ivChatImage: android.widget.ImageView = view.findViewById(R.id.ivChatImage)
        val flImageContainer: View = view.findViewById(R.id.flImageContainer)
        val btnSaveImage: android.widget.ImageButton = view.findViewById(R.id.btnSaveImage)
        val ivMessageStatus: android.widget.ImageView = view.findViewById(R.id.ivMessageStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_chat, parent, false)
        return ChatViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
        val msg = messages[position]
        
        // --- RESET VIEW STATE ---
        val context = holder.itemView.context
        holder.tvSenderName.visibility = View.GONE
        holder.textMsg.visibility = View.VISIBLE
        holder.textMsg.setTypeface(null, Typeface.NORMAL)
        holder.llReplyContent.visibility = View.GONE
        holder.flImageContainer.visibility = View.GONE

        // --- HANDLE SENDER NAME (For Groups) ---
        if (!msg.isMine && !msg.senderName.isNullOrEmpty()) {
            holder.tvSenderName.visibility = View.VISIBLE
            holder.tvSenderName.text = msg.senderName
        }

        // --- HANDLE TEXT & STATUS ---
        if (msg.isDeleted) {
            holder.textMsg.text = if (msg.isMine) "Anda menghapus pesan ini" else "Pesan ini telah dihapus"
            holder.textMsg.setTypeface(null, Typeface.ITALIC)
            holder.textMsg.setTextColor(ContextCompat.getColor(context, R.color.dark_grey))
        } else {
            if (msg.message.isNullOrEmpty()) {
                holder.textMsg.visibility = View.GONE
            } else {
                holder.textMsg.text = msg.message
            }
            
            if (msg.isMine) {
                holder.textMsg.setTextColor(ContextCompat.getColor(context, R.color.white))
            } else {
                holder.textMsg.setTextColor(ContextCompat.getColor(context, R.color.black))
            }

            // Handle Image UI
            if (!msg.imageUrl.isNullOrEmpty()) {
                holder.flImageContainer.visibility = View.VISIBLE
                
                if (msg.imageUrl!!.startsWith("http")) {
                    holder.ivChatImage.load(msg.imageUrl)
                } else if (msg.imageUrl!!.startsWith("/")) {
                    holder.ivChatImage.load(File(msg.imageUrl!!))
                } else {
                    // Fallback for legacy base64 if needed
                    try {
                        val decodedString = android.util.Base64.decode(msg.imageUrl, android.util.Base64.DEFAULT)
                        val bitmap = android.graphics.BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                        holder.ivChatImage.setImageBitmap(bitmap)
                    } catch (e: Exception) {
                        holder.flImageContainer.visibility = View.GONE
                    }
                }

                holder.btnSaveImage.setOnClickListener {
                    val imageUrl = msg.imageUrl!!
                    
                    if (imageUrl.startsWith("http")) {
                        val loader = ImageLoader(context)
                        val request = ImageRequest.Builder(context)
                            .data(imageUrl)
                            .allowHardware(false)
                            .target { result ->
                                if (result is BitmapDrawable) {
                                    saveImageToGallery(context, result.bitmap)
                                }
                            }
                            .build()
                        loader.enqueue(request)
                    } else if (imageUrl.startsWith("/")) {
                        val bitmap = BitmapFactory.decodeFile(imageUrl)
                        if (bitmap != null) {
                            saveImageToGallery(context, bitmap)
                        }
                    }
                }
            }

            // Handle Reply UI
            if (!msg.replyToMsg.isNullOrEmpty()) {
                holder.llReplyContent.visibility = View.VISIBLE
                
                val sharedPref = context.getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
                val myName = sharedPref.getString("logged_in_user", "")
                // Jika nama pengirim pesan yang dibalas sama dengan nama saya, ganti jadi "Anda"
                holder.tvReplyName.text = if (msg.replyToUser == myName || msg.replyToUser == "Anda") "Anda" else msg.replyToUser

                holder.tvReplyMsg.text = msg.replyToMsg
                val accentColor = if (msg.isMine) Color.WHITE else Color.BLACK
                holder.viewReplyAccent.setBackgroundColor(accentColor)
                holder.tvReplyName.setTextColor(accentColor)
                holder.tvReplyMsg.setTextColor(accentColor)
                holder.llReplyContent.setBackgroundColor(if (msg.isMine) Color.parseColor("#20FFFFFF") else Color.parseColor("#10000000"))
            }
        }

        // --- TAMPILAN WAKTU & BUBBLE ---
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        holder.textTime.text = sdf.format(Date(msg.timestamp))

        // Handle Message Status Icon
        if (msg.isMine && !msg.isDeleted) {
            holder.ivMessageStatus.visibility = View.VISIBLE
            when (msg.status) {
                0 -> { // Sent
                    holder.ivMessageStatus.setImageResource(R.drawable.ic_check_single)
                    holder.ivMessageStatus.clearColorFilter()
                    holder.ivMessageStatus.setColorFilter(ContextCompat.getColor(context, R.color.hint_color))
                }
                1 -> { // Delivered
                    holder.ivMessageStatus.setImageResource(R.drawable.ic_check_double)
                    holder.ivMessageStatus.clearColorFilter()
                    holder.ivMessageStatus.setColorFilter(ContextCompat.getColor(context, R.color.hint_color))
                }
                2 -> { // Read
                    holder.ivMessageStatus.setImageResource(R.drawable.ic_check_double)
                    holder.ivMessageStatus.clearColorFilter()
                    holder.ivMessageStatus.setColorFilter(Color.parseColor("#34B7F1")) // Biru WhatsApp
                }
            }
        } else {
            holder.ivMessageStatus.visibility = View.GONE
        }

        val layoutParams = holder.cardBubble.layoutParams as LinearLayout.LayoutParams
        if (msg.isMine) {
            layoutParams.gravity = Gravity.END
            holder.cardBubble.setCardBackgroundColor(ContextCompat.getColor(context, R.color.black))
            holder.textTime.setTextColor(ContextCompat.getColor(context, R.color.hint_color))
            layoutParams.setMargins(100, 4, 16, 4)
        } else {
            layoutParams.gravity = Gravity.START
            holder.cardBubble.setCardBackgroundColor(ContextCompat.getColor(context, R.color.received_msg_bg))
            holder.textTime.setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            layoutParams.setMargins(16, 4, 100, 4)
        }
        holder.cardBubble.layoutParams = layoutParams

        // --- KLIK EVENT ---
        holder.cardBubble.setOnLongClickListener { onLongClick(msg, position); true }
        holder.cardBubble.setOnClickListener { onReplyClick(msg) }
    }

    override fun getItemCount() = messages.size

    fun addMessage(chatMessage: ChatMessage) {
        messages.add(chatMessage)
        notifyItemInserted(messages.size - 1)
    }

    fun removeMessage(position: Int) {
        if (position in messages.indices) {
            messages.removeAt(position)
            notifyItemRemoved(position)
        }
    }

    fun getMessageAt(position: Int) = messages[position]

    fun updateMessages(newMessages: List<ChatMessage>) {
        messages.clear()
        messages.addAll(newMessages)
        notifyDataSetChanged()
    }

    private fun saveImageToGallery(context: Context, bitmap: Bitmap) {
        val filename = "ChatApp_${System.currentTimeMillis()}.jpg"
        var fos: OutputStream? = null
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver?.also { resolver ->
                    val contentValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpg")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES)
                    }
                    val imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                    fos = imageUri?.let { resolver.openOutputStream(it) }
                }
            } else {
                val imagesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                val image = java.io.File(imagesDir, filename)
                fos = java.io.FileOutputStream(image)
            }
            fos?.use {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 100, it)
                Toast.makeText(context, "Gambar berhasil disimpan ke Galeri", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Gagal menyimpan gambar", Toast.LENGTH_SHORT).show()
        }
    }
}
