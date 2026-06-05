package com.pjbl.suarasa

import android.content.Context
import androidx.work.*
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import java.util.concurrent.TimeUnit

class RatingRecalculateWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {

    override fun doWork(): Result {
        val db = Firebase.firestore

        db.collection("stories").get().addOnSuccessListener { snapshot ->
            for (doc in snapshot.documents) {
                val storyId = doc.id
                val storyRef = db.collection("stories").document(storyId)

                // Ambil semua sub-collection ratings untuk cerita ini
                storyRef.collection("ratings").get().addOnSuccessListener { ratings ->
                    val count = ratings.size()
                    if (count == 0) return@addOnSuccessListener

                    val total = ratings.documents.sumOf {
                        (it.get("rating") as? Number)?.toDouble() ?: 0.0
                    }
                    val avg = Math.round((total / count) * 10.0) / 10.0

                    storyRef.update(
                        mapOf(
                            "rating" to avg,
                            "totalRating" to total,
                            "jumlahPenilai" to count
                        )
                    )
                }
            }
        }

        return Result.success()
    }
}

/**
 * Panggil fungsi ini di MainActivity.onCreate() untuk mendaftarkan
 * WorkManager recalculate rating setiap 1 minggu sekali.
 */
fun scheduleWeeklyRatingRecalculate(context: Context) {
    val request = PeriodicWorkRequestBuilder<RatingRecalculateWorker>(
        repeatInterval = 7,
        repeatIntervalTimeUnit = TimeUnit.DAYS
    )
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
        )
        .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        "rating_recalculate_weekly",
        ExistingPeriodicWorkPolicy.KEEP, // Tidak reset timer jika sudah terjadwal
        request
    )
}