package com.tgdecrypt

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Esecuzione "automatica": una volta al giorno decripta solo i file nuovi.
 */
class AutoDecryptWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val files = TgDecryptor.scan(applicationContext)
        TgDecryptor.decryptBatch(applicationContext, files, onlyNew = true) { _, _, _, _ -> }
        return Result.success()
    }
}

object AutoDecrypt {
    fun schedule(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "tgAutoDecrypt",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<AutoDecryptWorker>(1, TimeUnit.DAYS).build(),
        )
    }
}
