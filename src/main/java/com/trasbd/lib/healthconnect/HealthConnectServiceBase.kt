package com.trasbd.lib.healthconnect

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import com.trasbd.lib.log.ILogger
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.time.TimeRangeFilter
import com.trasbd.lib.log.fileLogger.LogFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.coroutines.cancellation.CancellationException
import kotlin.reflect.KClass
import kotlin.time.Duration.Companion.hours

abstract class HealthConnectServiceBase (
    protected val client: HealthConnectClient,
    protected val idPrefix: String,
    protected val skippedLog: LogFile,
    protected val logger: ILogger

        ) {

    protected abstract val packageName: String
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
        // NEW: kept outside the try block so the catch block can write the records to skippedLog if insert fails.
        var allRecords: List<Record> = emptyList()
        try {
            // CHANGED: was "val allRecords = records()" inside the try block; batching was removed so saveAll remains a single atomic insertRecords call.
            allRecords = records()
            client.insertRecords(allRecords)
            logger.i(TAG, "✅ Saved All $name${if(allRecords.size>1) "s" else ""}")
        } catch (e: CancellationException) {
            throw e // Not a failure: the app is stopping this coroutine
        } catch (e: SecurityException) {
            logger.e(TAG, "❌ No permission to save $name", e)
            throw HealthConnectWriteException("Health Connect permission is missing", e)
        } catch (e: Exception) {
            logger.e(TAG, "❌ Could not save $name", e)
            // NEW: record each refused item in skippedLog, or the failure message if building records threw.
            val entries = if (allRecords.isEmpty()) {
                listOf("REFUSED by Health Connect ($name): ${e.message}")
            } else {
                allRecords.map { record -> "REFUSED by Health Connect ($name): ${e.message} | $record" }
            }
            logSkipped(entries)
            throw HealthConnectWriteException("Health Connect refused $name", e)
        }
    }

    /** True when every record was saved or written to the skipped log. False when there were no records to save. */
    suspend fun saveEach(name: String = "Record", records: () -> List<Record>): Boolean {
        // CHANGED: batching is performed directly here instead of calling a separate makeBatch helper recursively.
        val allRecords = records()
        if (allRecords.isEmpty()) return false

        val posted = allRecords.chunked(INSERT_BATCH_SIZE).sumOf { batch ->
            try {
                client.insertRecords(batch)
                batch.size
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
                saved
            }
        }
        logger.i(TAG, "✅ Posted $posted of ${allRecords.size} $name${if (allRecords.size != 1) "s" else ""}")
        return true
    }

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


    protected suspend inline fun <reified T : Record> readLastRecord() :T? = readLastRecord(T::class)
    /**
     * Returns the newest weight saved by this app, or null if there is none. Throws
     * SecurityException if reading the weight has not been allowed.
     */
    protected suspend fun <T : Record> readLastRecord(type: KClass<T>): T? {
        val request = ReadRecordsRequest(
            recordType = type,
            timeRangeFilter = TimeRangeFilter.before(Instant.now()),
            // Leaves out weights from other apps, which say nothing about what this app has saved
            dataOriginFilter = setOf(DataOrigin(packageName)),
            ascendingOrder = false, // Newest first
            pageSize = 1 // Only the newest is needed
        )

        return client.readRecords(request).records.firstOrNull()

    }

    protected suspend inline fun <reified T : Record> readDayRecords(
        date: LocalDate,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<T> = readDayRecords(T::class, date, zone)

    protected suspend fun <T : Record> readDayRecords(
        type: KClass<T>,
        date: LocalDate,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<T> {
        val dayStart = date.atStartOfDay(zone).toInstant()
        val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant()
        val allRecords = mutableListOf<T>()
        var pageToken: String? = null

        do {
            val request = ReadRecordsRequest(
                recordType = type,
                timeRangeFilter = TimeRangeFilter.between(dayStart, dayEnd),
                dataOriginFilter = setOf(DataOrigin(packageName)),
                ascendingOrder = true,
                pageToken = pageToken
            )
            val response = client.readRecords(request)
            allRecords.addAll(response.records)
            pageToken = response.pageToken
        } while (pageToken != null)

        return allRecords
    }


}