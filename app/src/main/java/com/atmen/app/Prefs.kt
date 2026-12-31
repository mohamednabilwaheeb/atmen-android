package com.atmen.app

import android.content.Context
import com.google.firebase.messaging.FirebaseMessaging
import java.security.MessageDigest

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("atmen", Context.MODE_PRIVATE)
    fun code(c: Context): String = sp(c).getString("code", "") ?: ""
    fun role(c: Context): String = sp(c).getString("role", "") ?: ""

    fun setUpdateStatus(c: Context, s: String) = sp(c).edit().putString("update_status", s).apply()
    fun updateStatus(c: Context): String = sp(c).getString("update_status", "") ?: ""

    fun topic(code: String): String = "atmen_" + MessageDigest.getInstance("SHA-256")
        .digest(code.toByteArray()).joinToString("") { "%02x".format(it) }.take(40)

    /** جهاز البيت بس هو اللي بيشترك في إشارة الإيقاظ */
    fun save(c: Context, code: String, role: String) {
        val oldCode = code(c)
        sp(c).edit().putString("code", code).putString("role", role).apply()
        try {
            val fm = FirebaseMessaging.getInstance()
            if (oldCode.isNotEmpty()) fm.unsubscribeFromTopic(topic(oldCode))
            if (role == "home") fm.subscribeToTopic(topic(code))
        } catch (_: Exception) {
            // Firebase لسه متظبطش
        }
    }
}
