package com.dani.chatapp

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.File
import java.io.FileOutputStream

class ChatDbHelper(private val context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "ChatApp.db"
        private const val DATABASE_VERSION = 10 // Naikkan ke 10 untuk menambah kolom status pesan

        const val TABLE_USERS = "users"
        const val COL_USER_ID = "id"
        const val COL_USER_NAME = "username"
        const val COL_USER_EMAIL = "email"
        const val COL_USER_PROFILE = "profile_image"
        const val COL_USER_PASS = "password"
        const val COL_USER_ONLINE = "is_online"
        const val COL_USER_LAST_SEEN = "last_seen"

        const val TABLE_MESSAGES = "messages"
        const val COL_MSG_ID = "id"
        const val COL_MSG_ROOM = "room_id"
        const val COL_MSG_SENDER = "sender_email"
        const val COL_MSG_TEXT = "message_text"
        const val COL_MSG_TIME = "timestamp"
        const val COL_MSG_REPLY_TEXT = "reply_to_msg"
        const val COL_MSG_REPLY_USER = "reply_to_user"
        const val COL_MSG_IMAGE = "image_url"
        const val COL_MSG_IS_DELETED = "is_deleted"
        const val COL_MSG_STATUS = "status" // 0: sent, 1: delivered, 2: read

        // Tabel Baru untuk Grup
        const val TABLE_GROUPS = "groups"
        const val COL_GROUP_ID = "group_id"
        const val COL_GROUP_NAME = "group_name"
        const val COL_GROUP_ICON = "group_icon"
        const val COL_GROUP_ADMIN = "admin_email"

        const val TABLE_GROUP_MEMBERS = "group_members"
        const val COL_MEMBER_ID = "id"
        const val COL_MEMBER_GROUP_ID = "group_id"
        const val COL_MEMBER_EMAIL = "user_email"

        // Tabel Baru untuk Status
        const val TABLE_STATUS = "status"
        const val COL_STATUS_ID = "status_id"
        const val COL_STATUS_USER_EMAIL = "user_email"
        const val COL_STATUS_MEDIA_URL = "media_url"
        const val COL_STATUS_TYPE = "media_type" // "image" atau "video"
        const val COL_STATUS_CAPTION = "caption"
        const val COL_STATUS_TIME = "timestamp"

        // Tabel Baru untuk Pertemanan
        const val TABLE_FRIENDS = "friends"
        const val COL_FRIEND_MY_EMAIL = "my_email"
        const val COL_FRIEND_TARGET_EMAIL = "target_email"
        const val COL_FRIEND_STATUS = "status" // "pending", "accepted"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createUsers = "CREATE TABLE $TABLE_USERS ($COL_USER_ID INTEGER PRIMARY KEY AUTOINCREMENT, $COL_USER_NAME TEXT, $COL_USER_EMAIL TEXT UNIQUE, $COL_USER_PROFILE TEXT, $COL_USER_PASS TEXT, $COL_USER_ONLINE INTEGER DEFAULT 0, $COL_USER_LAST_SEEN LONG DEFAULT 0)"
        val createMessages = "CREATE TABLE $TABLE_MESSAGES ($COL_MSG_ID INTEGER PRIMARY KEY AUTOINCREMENT, $COL_MSG_ROOM TEXT, $COL_MSG_SENDER TEXT, $COL_MSG_TEXT TEXT, $COL_MSG_TIME LONG, $COL_MSG_REPLY_TEXT TEXT, $COL_MSG_REPLY_USER TEXT, $COL_MSG_IMAGE TEXT, $COL_MSG_IS_DELETED INTEGER DEFAULT 0, $COL_MSG_STATUS INTEGER DEFAULT 0)"
        
        val createGroups = "CREATE TABLE $TABLE_GROUPS ($COL_GROUP_ID TEXT PRIMARY KEY, $COL_GROUP_NAME TEXT, $COL_GROUP_ICON TEXT, $COL_GROUP_ADMIN TEXT)"
        val createGroupMembers = "CREATE TABLE $TABLE_GROUP_MEMBERS ($COL_MEMBER_ID INTEGER PRIMARY KEY AUTOINCREMENT, $COL_MEMBER_GROUP_ID TEXT, $COL_MEMBER_EMAIL TEXT, UNIQUE($COL_MEMBER_GROUP_ID, $COL_MEMBER_EMAIL) ON CONFLICT REPLACE)"
        
        val createStatus = "CREATE TABLE $TABLE_STATUS ($COL_STATUS_ID INTEGER PRIMARY KEY AUTOINCREMENT, $COL_STATUS_USER_EMAIL TEXT, $COL_STATUS_MEDIA_URL TEXT, $COL_STATUS_TYPE TEXT, $COL_STATUS_CAPTION TEXT, $COL_STATUS_TIME LONG, UNIQUE($COL_STATUS_USER_EMAIL, $COL_STATUS_MEDIA_URL) ON CONFLICT REPLACE)"

        val createFriends = "CREATE TABLE $TABLE_FRIENDS ($COL_FRIEND_MY_EMAIL TEXT, $COL_FRIEND_TARGET_EMAIL TEXT, $COL_FRIEND_STATUS TEXT, PRIMARY KEY($COL_FRIEND_MY_EMAIL, $COL_FRIEND_TARGET_EMAIL))"

        db.execSQL(createUsers)
        db.execSQL(createMessages)
        db.execSQL(createGroups)
        db.execSQL(createGroupMembers)
        db.execSQL(createStatus)
        db.execSQL(createFriends)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 10) {
            // Untuk mempermudah pengembangan, kita reset tabel
            db.execSQL("DROP TABLE IF EXISTS $TABLE_USERS")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_MESSAGES")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_GROUPS")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_GROUP_MEMBERS")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_STATUS")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_FRIENDS")
            onCreate(db)
        }
    }

    fun registerUser(username: String, email: String, pass: String): Boolean {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_USER_NAME, username)
            put(COL_USER_EMAIL, email.lowercase())
            put(COL_USER_PASS, pass)
        }
        val res = db.insert(TABLE_USERS, null, values)
        return res != -1L
    }

    fun loginUser(email: String, pass: String): User? {
        val db = readableDatabase
        val cursor = db.query(TABLE_USERS, null, "$COL_USER_EMAIL=? AND $COL_USER_PASS=?", arrayOf(email.lowercase(), pass), null, null, null)
        if (cursor.moveToFirst()) {
            val user = User(
                id = cursor.getInt(cursor.getColumnIndexOrThrow(COL_USER_ID)).toString(),
                username = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_NAME)),
                email = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_EMAIL)),
                profileImage = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_PROFILE)),
                isOnline = cursor.getInt(cursor.getColumnIndexOrThrow(COL_USER_ONLINE)) == 1,
                lastSeen = cursor.getLong(cursor.getColumnIndexOrThrow(COL_USER_LAST_SEEN))
            )
            cursor.close()
            return user
        }
        cursor.close()
        return null
    }

    fun saveUser(user: User) {
        val db = writableDatabase
        
        var profilePath = user.profileImage
        if (profilePath != null && !profilePath.startsWith("/") && profilePath.length > 500) {
            val fileName = "profile_${user.email.lowercase().replace("@", "_").replace(".", "_")}.jpg"
            val savedPath = saveImageToFile(profilePath, fileName)
            if (savedPath != null) profilePath = savedPath
        }

        val values = ContentValues().apply {
            put(COL_USER_NAME, user.username)
            put(COL_USER_EMAIL, user.email.lowercase())
            put(COL_USER_PROFILE, profilePath)
            put(COL_USER_ONLINE, if (user.isOnline) 1 else 0)
            put(COL_USER_LAST_SEEN, user.lastSeen)
        }
        db.insertWithOnConflict(TABLE_USERS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun updateProfile(email: String, username: String, profileImage: String?): Boolean {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_USER_NAME, username)
            if (profileImage != null) {
                var profilePath = profileImage
                if (!profilePath.startsWith("/") && profilePath.length > 500) {
                    val fileName = "profile_${email.lowercase().replace("@", "_").replace(".", "_")}.jpg"
                    val savedPath = saveImageToFile(profilePath, fileName)
                    if (savedPath != null) profilePath = savedPath
                }
                put(COL_USER_PROFILE, profilePath)
            }
        }
        return db.update(TABLE_USERS, values, "$COL_USER_EMAIL=?", arrayOf(email.lowercase())) > 0
    }

    fun getUserByEmail(email: String): User? {
        val db = readableDatabase
        val cursor = db.query(TABLE_USERS, null, "$COL_USER_EMAIL=?", arrayOf(email.lowercase()), null, null, null)
        if (cursor.moveToFirst()) {
            val user = User(
                id = cursor.getInt(cursor.getColumnIndexOrThrow(COL_USER_ID)).toString(),
                username = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_NAME)),
                email = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_EMAIL)),
                profileImage = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_PROFILE)),
                isOnline = cursor.getInt(cursor.getColumnIndexOrThrow(COL_USER_ONLINE)) == 1,
                lastSeen = cursor.getLong(cursor.getColumnIndexOrThrow(COL_USER_LAST_SEEN))
            )
            cursor.close()
            return user
        }
        cursor.close()
        return null
    }

    fun getAllUsers(): List<User> {
        val list = mutableListOf<User>()
        val db = readableDatabase
        val cursor = db.query(TABLE_USERS, null, null, null, null, null, null)
        while (cursor.moveToNext()) {
            list.add(User(
                id = cursor.getInt(cursor.getColumnIndexOrThrow(COL_USER_ID)).toString(),
                username = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_NAME)),
                email = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_EMAIL)),
                profileImage = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_PROFILE)),
                isOnline = cursor.getInt(cursor.getColumnIndexOrThrow(COL_USER_ONLINE)) == 1,
                lastSeen = cursor.getLong(cursor.getColumnIndexOrThrow(COL_USER_LAST_SEEN))
            ))
        }
        cursor.close()
        return list
    }

    fun updateUserOnlineStatus(email: String, isOnline: Boolean, lastSeen: Long) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_USER_ONLINE, if (isOnline) 1 else 0)
            put(COL_USER_LAST_SEEN, lastSeen)
        }
        db.update(TABLE_USERS, values, "$COL_USER_EMAIL=?", arrayOf(email.lowercase()))
    }

    fun saveMessage(room: String, sender: String, text: String, time: Long, replyText: String?, replyUser: String?, img: String?, status: Int = 0) {
        var finalImg = img
        if (img != null && !img.startsWith("/") && img.length > 200) {
            val fileName = "img_${time}_${sender.hashCode()}.jpg"
            val savedPath = saveImageToFile(img, fileName)
            if (savedPath != null) finalImg = savedPath
        }

        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_MSG_ROOM, room)
            put(COL_MSG_SENDER, sender.lowercase())
            put(COL_MSG_TEXT, text)
            put(COL_MSG_TIME, time)
            put(COL_MSG_REPLY_TEXT, replyText)
            put(COL_MSG_REPLY_USER, replyUser)
            put(COL_MSG_IMAGE, finalImg)
            put(COL_MSG_STATUS, status)
        }
        db.insert(TABLE_MESSAGES, null, values)
    }

    private fun saveImageToFile(base64: String, fileName: String): String? {
        return try {
            val decodedString = Base64.decode(base64, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size) ?: return null
            val file = File(context.filesDir, fileName)
            val outputStream = FileOutputStream(file)
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
            outputStream.close()
            file.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    fun loadMessages(room: String, myEmail: String): List<ChatMessage> {
        val list = mutableListOf<ChatMessage>()
        val db = readableDatabase
        val cursor = db.query(TABLE_MESSAGES, null, "$COL_MSG_ROOM=?", arrayOf(room), null, null, "$COL_MSG_ID ASC")
        while (cursor.moveToNext()) {
            val sender = cursor.getString(cursor.getColumnIndexOrThrow(COL_MSG_SENDER))
            val isMine = sender.lowercase() == myEmail.lowercase()
            val msg = ChatMessage(
                cursor.getString(cursor.getColumnIndexOrThrow(COL_MSG_TEXT)),
                isMine,
                cursor.getLong(cursor.getColumnIndexOrThrow(COL_MSG_TIME)),
                cursor.getInt(cursor.getColumnIndexOrThrow(COL_MSG_IS_DELETED)) == 1,
                cursor.getString(cursor.getColumnIndexOrThrow(COL_MSG_REPLY_TEXT)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_MSG_REPLY_USER))
            )
            msg.imageUrl = cursor.getString(cursor.getColumnIndexOrThrow(COL_MSG_IMAGE))
            msg.status = cursor.getInt(cursor.getColumnIndexOrThrow(COL_MSG_STATUS))
            list.add(msg)
        }
        cursor.close()
        return list
    }

    fun markAsDeleted(room: String, timestamp: Long) {
        val db = writableDatabase
        val values = ContentValues().apply { put(COL_MSG_IS_DELETED, 1) }
        db.update(TABLE_MESSAGES, values, "$COL_MSG_ROOM=? AND $COL_MSG_TIME=?", arrayOf(room, timestamp.toString()))
    }

    fun deleteMessageLocally(room: String, timestamp: Long) {
        val db = writableDatabase
        db.delete(TABLE_MESSAGES, "$COL_MSG_ROOM=? AND $COL_MSG_TIME=?", arrayOf(room, timestamp.toString()))
    }

    fun getAllRoomKeys(): List<String> {
        val list = mutableListOf<String>()
        val db = readableDatabase
        val cursor = db.query(true, TABLE_MESSAGES, arrayOf(COL_MSG_ROOM), null, null, null, null, null, null, null)
        while (cursor.moveToNext()) {
            list.add(cursor.getString(cursor.getColumnIndexOrThrow(COL_MSG_ROOM)))
        }
        cursor.close()
        return list
    }

    fun getLastMessage(room: String, myEmail: String): ChatMessage? {
        val db = readableDatabase
        val cursor = db.query(TABLE_MESSAGES, null, "$COL_MSG_ROOM=?", arrayOf(room), null, null, "$COL_MSG_ID DESC", "1")
        if (cursor.moveToFirst()) {
            val sender = cursor.getString(cursor.getColumnIndexOrThrow(COL_MSG_SENDER))
            val isMine = sender.lowercase() == myEmail.lowercase()
            val msg = ChatMessage(
                cursor.getString(cursor.getColumnIndexOrThrow(COL_MSG_TEXT)),
                isMine,
                cursor.getLong(cursor.getColumnIndexOrThrow(COL_MSG_TIME)),
                cursor.getInt(cursor.getColumnIndexOrThrow(COL_MSG_IS_DELETED)) == 1,
                cursor.getString(cursor.getColumnIndexOrThrow(COL_MSG_REPLY_TEXT)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_MSG_REPLY_USER))
            )
            msg.imageUrl = cursor.getString(cursor.getColumnIndexOrThrow(COL_MSG_IMAGE))
            msg.status = cursor.getInt(cursor.getColumnIndexOrThrow(COL_MSG_STATUS))
            cursor.close()
            return msg
        }
        cursor.close()
        return null
    }

    fun updateMessageStatus(room: String, timestamp: Long, status: Int) {
        val db = writableDatabase
        val values = ContentValues().apply { put(COL_MSG_STATUS, status) }
        db.update(TABLE_MESSAGES, values, "$COL_MSG_ROOM=? AND $COL_MSG_TIME=?", arrayOf(room, timestamp.toString()))
    }

    // --- FITUR STATUS ---
    fun saveStatus(email: String, username: String, profile: String?, media: String, caption: String, type: String, timestamp: Long = System.currentTimeMillis()): Boolean {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_STATUS_USER_EMAIL, email.lowercase())
            put(COL_STATUS_MEDIA_URL, media)
            put(COL_STATUS_TYPE, type)
            put(COL_STATUS_CAPTION, caption)
            put(COL_STATUS_TIME, timestamp)
        }
        return db.insertWithOnConflict(TABLE_STATUS, null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L
    }

    fun getAllActiveStatus(myEmail: String): List<Status> {
        val list = mutableListOf<Status>()
        val db = readableDatabase
        val twentyFourHoursAgo = System.currentTimeMillis() - (24 * 60 * 60 * 1000)
        
        val query = """
            SELECT DISTINCT s.*, IFNULL(u.$COL_USER_NAME, s.$COL_STATUS_USER_EMAIL) AS display_name, u.$COL_USER_PROFILE 
            FROM $TABLE_STATUS s 
            LEFT JOIN $TABLE_USERS u ON LOWER(s.$COL_STATUS_USER_EMAIL) = LOWER(u.$COL_USER_EMAIL) 
            LEFT JOIN $TABLE_FRIENDS f ON LOWER(f.$COL_FRIEND_MY_EMAIL) = LOWER(?) AND LOWER(f.$COL_FRIEND_TARGET_EMAIL) = LOWER(s.$COL_STATUS_USER_EMAIL)
            WHERE s.$COL_STATUS_TIME > ? 
            AND (LOWER(s.$COL_STATUS_USER_EMAIL) = LOWER(?) OR f.$COL_FRIEND_STATUS = 'accepted')
            ORDER BY s.$COL_STATUS_TIME DESC
        """.trimIndent()
        
        val cursor = db.rawQuery(query, arrayOf(
            myEmail, 
            twentyFourHoursAgo.toString(), 
            myEmail
        ))
        
        while (cursor.moveToNext()) {
            list.add(Status(
                id = cursor.getInt(cursor.getColumnIndexOrThrow(COL_STATUS_ID)),
                userEmail = cursor.getString(cursor.getColumnIndexOrThrow(COL_STATUS_USER_EMAIL)),
                username = cursor.getString(cursor.getColumnIndexOrThrow("display_name")),
                userProfile = cursor.getString(cursor.getColumnIndex(COL_USER_PROFILE) ?: -1).takeIf { it != null },
                mediaUrl = cursor.getString(cursor.getColumnIndexOrThrow(COL_STATUS_MEDIA_URL)),
                caption = cursor.getString(cursor.getColumnIndexOrThrow(COL_STATUS_CAPTION)),
                timestamp = cursor.getLong(cursor.getColumnIndexOrThrow(COL_STATUS_TIME)),
                type = cursor.getString(cursor.getColumnIndexOrThrow(COL_STATUS_TYPE))
            ))
        }
        cursor.close()
        return list
    }

    fun deleteStatus(statusId: Int): Boolean {
        val db = writableDatabase
        return db.delete(TABLE_STATUS, "$COL_STATUS_ID=?", arrayOf(statusId.toString())) > 0
    }

    fun deleteStatusByMediaUrl(email: String, mediaUrl: String): Boolean {
        val db = writableDatabase
        return db.delete(TABLE_STATUS, "$COL_STATUS_USER_EMAIL=? AND $COL_STATUS_MEDIA_URL=?", arrayOf(email.lowercase(), mediaUrl)) > 0
    }

    // --- FITUR GRUP ---
    fun createGroup(group: Group): Boolean {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_GROUP_ID, group.groupId)
            put(COL_GROUP_NAME, group.groupName)
            put(COL_GROUP_ICON, group.groupIcon)
            put(COL_GROUP_ADMIN, group.adminEmail.lowercase())
        }
        val res = db.insertWithOnConflict(TABLE_GROUPS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        if (res != -1L) {
            // Tambahkan admin sebagai anggota pertama
            addMemberToGroup(group.groupId, group.adminEmail)
        }
        return res != -1L
    }

    fun addMemberToGroup(groupId: String, email: String) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_MEMBER_GROUP_ID, groupId)
            put(COL_MEMBER_EMAIL, email.lowercase())
        }
        db.insertWithOnConflict(TABLE_GROUP_MEMBERS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getMyGroups(myEmail: String): List<Group> {
        val list = mutableListOf<Group>()
        val db = readableDatabase
        val query = "SELECT g.* FROM $TABLE_GROUPS g JOIN $TABLE_GROUP_MEMBERS m ON g.$COL_GROUP_ID = m.$COL_MEMBER_GROUP_ID WHERE m.$COL_MEMBER_EMAIL = ?"
        val cursor = db.rawQuery(query, arrayOf(myEmail.lowercase()))
        while (cursor.moveToNext()) {
            list.add(Group(
                groupId = cursor.getString(cursor.getColumnIndexOrThrow(COL_GROUP_ID)),
                groupName = cursor.getString(cursor.getColumnIndexOrThrow(COL_GROUP_NAME)),
                groupIcon = cursor.getString(cursor.getColumnIndexOrThrow(COL_GROUP_ICON)),
                adminEmail = cursor.getString(cursor.getColumnIndexOrThrow(COL_GROUP_ADMIN))
            ))
        }
        cursor.close()
        return list
    }

    fun leaveGroup(groupId: String, email: String): Boolean {
        val db = writableDatabase
        return db.delete(TABLE_GROUP_MEMBERS, "$COL_MEMBER_GROUP_ID=? AND $COL_MEMBER_EMAIL=?", arrayOf(groupId, email.lowercase())) > 0
    }

    fun getGroupMembers(groupId: String): List<User> {
        val list = mutableListOf<User>()
        val db = readableDatabase
        val query = """
            SELECT u.* FROM $TABLE_USERS u 
            JOIN $TABLE_GROUP_MEMBERS m ON u.$COL_USER_EMAIL = m.$COL_MEMBER_EMAIL 
            WHERE m.$COL_MEMBER_GROUP_ID = ?
        """.trimIndent()
        val cursor = db.rawQuery(query, arrayOf(groupId))
        while (cursor.moveToNext()) {
            list.add(User(
                id = cursor.getInt(cursor.getColumnIndexOrThrow(COL_USER_ID)).toString(),
                username = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_NAME)),
                email = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_EMAIL)),
                profileImage = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_PROFILE)),
                isOnline = cursor.getInt(cursor.getColumnIndexOrThrow(COL_USER_ONLINE)) == 1,
                lastSeen = cursor.getLong(cursor.getColumnIndexOrThrow(COL_USER_LAST_SEEN))
            ))
        }
        cursor.close()
        return list
    }

    // --- FITUR TEMAN ---
    fun sendFriendRequest(myEmail: String, targetEmail: String) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_FRIEND_MY_EMAIL, myEmail.lowercase())
            put(COL_FRIEND_TARGET_EMAIL, targetEmail.lowercase())
            put(COL_FRIEND_STATUS, "pending")
        }
        db.insertWithOnConflict(TABLE_FRIENDS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun acceptFriendRequest(myEmail: String, targetEmail: String) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_FRIEND_MY_EMAIL, myEmail.lowercase())
            put(COL_FRIEND_TARGET_EMAIL, targetEmail.lowercase())
            put(COL_FRIEND_STATUS, "accepted")
        }
        db.insertWithOnConflict(TABLE_FRIENDS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        
        // Simetri: target juga teman kita
        val values2 = ContentValues().apply {
            put(COL_FRIEND_MY_EMAIL, targetEmail.lowercase())
            put(COL_FRIEND_TARGET_EMAIL, myEmail.lowercase())
            put(COL_FRIEND_STATUS, "accepted")
        }
        db.insertWithOnConflict(TABLE_FRIENDS, null, values2, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun isFriend(myEmail: String, targetEmail: String): Boolean {
        val db = readableDatabase
        val cursor = db.query(TABLE_FRIENDS, null, "$COL_FRIEND_MY_EMAIL=? AND $COL_FRIEND_TARGET_EMAIL=? AND $COL_FRIEND_STATUS='accepted'", arrayOf(myEmail.lowercase(), targetEmail.lowercase()), null, null, null)
        val exists = cursor.count > 0
        cursor.close()
        return exists
    }

    fun getFriendStatus(myEmail: String, targetEmail: String): String? {
        val db = readableDatabase
        val cursor = db.query(TABLE_FRIENDS, arrayOf(COL_FRIEND_STATUS), "$COL_FRIEND_MY_EMAIL=? AND $COL_FRIEND_TARGET_EMAIL=?", arrayOf(myEmail.lowercase(), targetEmail.lowercase()), null, null, null)
        var status: String? = null
        if (cursor.moveToFirst()) {
            status = cursor.getString(0)
        }
        cursor.close()
        return status
    }

    fun getPendingRequests(myEmail: String): List<User> {
        val list = mutableListOf<User>()
        val db = readableDatabase
        // Request yang masuk ke saya (target_email = me)
        val query = "SELECT u.* FROM $TABLE_USERS u JOIN $TABLE_FRIENDS f ON u.$COL_USER_EMAIL = f.$COL_FRIEND_MY_EMAIL WHERE f.$COL_FRIEND_TARGET_EMAIL = ? AND f.$COL_FRIEND_STATUS = 'pending'"
        val cursor = db.rawQuery(query, arrayOf(myEmail.lowercase()))
        while (cursor.moveToNext()) {
            list.add(User(
                id = cursor.getInt(cursor.getColumnIndexOrThrow(COL_USER_ID)).toString(),
                username = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_NAME)),
                email = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_EMAIL)),
                profileImage = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_PROFILE)),
                isOnline = cursor.getInt(cursor.getColumnIndexOrThrow(COL_USER_ONLINE)) == 1,
                lastSeen = cursor.getLong(cursor.getColumnIndexOrThrow(COL_USER_LAST_SEEN))
            ))
        }
        cursor.close()
        return list
    }

    fun deleteFriend(myEmail: String, targetEmail: String): Boolean {
        val db = writableDatabase
        val result = db.delete(TABLE_FRIENDS, 
            "($COL_FRIEND_MY_EMAIL=? AND $COL_FRIEND_TARGET_EMAIL=?) OR ($COL_FRIEND_MY_EMAIL=? AND $COL_FRIEND_TARGET_EMAIL=?)", 
            arrayOf(myEmail.lowercase(), targetEmail.lowercase(), targetEmail.lowercase(), myEmail.lowercase()))
        return result > 0
    }

    fun getAcceptedFriends(myEmail: String): List<User> {
        val list = mutableListOf<User>()
        val db = readableDatabase
        val query = """
            SELECT u.* FROM $TABLE_USERS u 
            JOIN $TABLE_FRIENDS f ON (u.$COL_USER_EMAIL = f.$COL_FRIEND_TARGET_EMAIL OR u.$COL_USER_EMAIL = f.$COL_FRIEND_MY_EMAIL)
            WHERE (f.$COL_FRIEND_MY_EMAIL = ? OR f.$COL_FRIEND_TARGET_EMAIL = ?) 
            AND f.$COL_FRIEND_STATUS = 'accepted'
            AND u.$COL_USER_EMAIL != ?
        """.trimIndent()
        
        val cursor = db.rawQuery(query, arrayOf(myEmail.lowercase(), myEmail.lowercase(), myEmail.lowercase()))
        while (cursor.moveToNext()) {
            list.add(User(
                id = cursor.getInt(cursor.getColumnIndexOrThrow(COL_USER_ID)).toString(),
                username = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_NAME)),
                email = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_EMAIL)),
                profileImage = cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_PROFILE)),
                isOnline = cursor.getInt(cursor.getColumnIndexOrThrow(COL_USER_ONLINE)) == 1,
                lastSeen = cursor.getLong(cursor.getColumnIndexOrThrow(COL_USER_LAST_SEEN))
            ))
        }
        cursor.close()
        return list
    }
}
