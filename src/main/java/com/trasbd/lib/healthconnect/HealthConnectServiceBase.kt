package com.trasbd.lib.healthconnect

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import com.trasbd.lib.ILogger
import androidx.health.connect.client.records.Record
import com.trasbd.lib.LogFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import kotlin.coroutines.cancellation.CancellationException

abstract class HealthConnectServiceBase (
    protected val client: HealthConnectClient,
    protected val idPrefix: String,
    protected val skippedLog: LogFile,
    protected val logger: ILogger

        ) {
    protected companion object {
        const val TAG = "HealthConnect"
        // NEW: Google says to write at most 1000 records at a time.
        // https://developer.android.com/health-and-fitness/health-connect/write-data
        // This is lower because a refused batch is retried one record at a time, and Android also
        // limits how often an app can write (1000 times per 15 minutes by default).
        const val INSERT_BATCH_SIZE = 500

    }

    // The same reading always gets the same ID, so saving it twice does not create a duplicate.
    // A higher version replaces the saved record.
    protected fun metadata(device: Device, kind: String, startMillis: Long, version: Long = 0) =
        Metadata.autoRecorded(device, "$idPrefix-$kind-$startMillis", version)
    protected fun metadata(device: Device, kind: String, time: Instant, version: Long = 0): Metadata =
        metadata(device, kind, time.toEpochMilli(), version)

    // The { } block builds the records, and only runs when save() calls records(). That puts it
    // inside the try, because building a record with a value Health Connect refuses is an error too.
    suspend fun saveAll(name: String = "Record", records: () -> List<Record>) {
        try {
            val allRecords = records()
            client.insertRecords(allRecords)
            logger.i(TAG, "✅ Saved All $name${if(allRecords.size>1) "s" else ""}")
        } catch (e: CancellationException) {
            throw e // Not a failure: the app is stopping this coroutine
        } catch (e: SecurityException) {
            logger.e(TAG, "❌ No permission to save $name", e)
            throw HealthConnectWriteException("Health Connect permission is missing", e)
        } catch (e: Exception) {
            logger.e(TAG, "❌ Could not save $name", e)
            throw HealthConnectWriteException("Health Connect refused $name", e)
        }
    }

    /** Returns how many records were saved. Refused ones go to the skipped log. */
    suspend fun saveEach(name: String = "Record", records: () -> List<Record>): Int {
        val batch = records()
        try {
            client.insertRecords(batch)
            logger.i(TAG, "✅ Saved All $name${if(batch.size>1) "s" else ""}")
            return batch.size
        } catch (e: IllegalArgumentException) {
            // Something in the batch was refused. Save the others and log the refused ones.
            logger.w(TAG, "Batch refused, saving one at a time", e)
            var saved = 0
            batch.forEach { record ->
                try {
                    client.insertRecords(listOf(record))
                    saved++
                } catch (e: IllegalArgumentException) {
                    logSkipped(listOf("REFUSED by Health Connect: ${e.message} | $record"))
                }
            }
            return saved
        }
    }

    /*
    private suspend fun makeBatch(records: List<Record>): Boolean {
        if (records.isEmpty()) {
            logger.w("RingBridge", "⚠️ No records to insert")
            return false
        }

        try {
            // CHANGED: saved in batches, since the ring may hold many records after a long gap.
            // sumOf adds up how many each batch saved, so refused records aren't counted as posted.
            val posted = records.chunked(INSERT_BATCH_SIZE).sumOf { insertBatch(it) }
            logger.i("RingBridge", "✅ Posted $posted of ${records.size} records")


        } catch (e: Exception) {
            logger.e("RingBridge", "❌ Health Connect insert failed", e)
            throw HealthConnectWriteException("Insert failed", e)
        }

        return true

    }
*/
    /** Written before anything is deleted from the ring. If this throws, the ring keeps its copy. */
    protected suspend fun logSkipped(entries: List<String>) {
        if (entries.isEmpty()) return
        // NEW: writes the file on a background thread so the screen doesn't stutter, and waits for
        // it.
        withContext(Dispatchers.IO) {
            val time = LocalDateTime.now().withNano(0)
            entries.forEach { skippedLog.append("$time $it") }
        }
        logger.w(TAG, "⚠️ ${entries.size} records had values that were skipped, see Skipped records")
    }

}