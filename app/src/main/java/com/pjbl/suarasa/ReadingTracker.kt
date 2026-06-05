package com.pjbl.suarasa

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase

object ReadingTracker {

    private const val PREFS_NAME      = "reading_tracker"
    private const val KEY_PREFIX_READ = "read_once_"
    private const val TAG             = "ReadingTracker"

    fun recordRead(context: Context, storyId: String, db: FirebaseFirestore = Firebase.firestore) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            Log.w(TAG, "uid null, skip recordRead")
            return
        }

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prefKey = "$KEY_PREFIX_READ${uid}_$storyId"

        // Lapis 1: cache lokal
        if (prefs.getBoolean(prefKey, false)) {
            Log.d(TAG, "Cache: sudah pernah baca, skip. uid=$uid storyId=$storyId")
            return
        }

        val userRef  = db.collection("users").document(uid)
        val storyRef = db.collection("stories").document(storyId)

        // Lapis 2: cek Firestore
        userRef.get().addOnSuccessListener { doc ->
            @Suppress("UNCHECKED_CAST")
            val readList = (doc?.get("readList") as? List<String>) ?: emptyList()

            if (readList.contains(storyId)) {
                prefs.edit().putBoolean(prefKey, true).apply()
                Log.d(TAG, "Firestore: sudah pernah baca di device lain, skip. uid=$uid storyId=$storyId")
                return@addOnSuccessListener
            }

            // Belum pernah baca sama sekali
            prefs.edit().putBoolean(prefKey, true).apply()

            // Step 1: update readList & totalRead user
            // (field sudah ada sejak register, tidak perlu set/merge dulu)
            userRef.update(
                "totalRead", FieldValue.increment(1),
                "readList",  FieldValue.arrayUnion(storyId)
            ).addOnSuccessListener {
                Log.d(TAG, "User doc updated: uid=$uid storyId=$storyId")

                // Step 2: increment pembaca SETELAH user doc sukses
                storyRef.update("pembaca", FieldValue.increment(1))
                    .addOnSuccessListener {
                        Log.d(TAG, "Pembaca incremented: storyId=$storyId")
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "Increment pembaca gagal: ${e.message}")
                    }

            }.addOnFailureListener { e ->
                Log.e(TAG, "Update user gagal: ${e.message}")
                // Rollback cache supaya bisa retry
                prefs.edit().putBoolean(prefKey, false).apply()
            }

        }.addOnFailureListener { e ->
            Log.e(TAG, "Get user doc gagal: ${e.message}")
        }
    }
}