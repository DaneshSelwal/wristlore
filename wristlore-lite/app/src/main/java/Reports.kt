package io.github.daneshselwal.wristlorelite

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.*
import java.util.Locale
import kotlin.reflect.KClass

const val NOTHING = "com.nothing.smartcenter"

data class Day(val date: LocalDate) {
    var steps: Long? = null
    var distance: Double? = null
    var kcal: Double? = null
    val heart = mutableListOf<Long>()
    val resting = mutableListOf<Long>()
    val oxygen = mutableListOf<Double>()
    val workouts = mutableListOf<String>()
    var sleep: Long? = null
    fun describe() = buildList {
        steps?.let { add("$it steps") }
        distance?.let { add("%.2f km".format(Locale.US,it/1000)) }
        kcal?.let { add("%.0f kcal total".format(Locale.US,it)) }
        sleep?.let { add("Sleep sessions ${it/60}h ${it%60}m") }
        if (heart.isNotEmpty()) add("Mean HR %.0f bpm".format(Locale.US,heart.average()))
        if (resting.isNotEmpty()) add("Resting HR %.0f bpm".format(Locale.US,resting.average()))
        if (oxygen.isNotEmpty()) add("Mean SpO₂ %.1f%%".format(Locale.US,oxygen.average()))
        addAll(workouts)
    }.joinToString(" · ")
}

object Reports {
    val types = listOf(StepsRecord::class,DistanceRecord::class,TotalCaloriesBurnedRecord::class,
        HeartRateRecord::class,RestingHeartRateRecord::class,OxygenSaturationRecord::class,
        SleepSessionRecord::class,ExerciseSessionRecord::class)
    val permissions = types.map { HealthPermission.getReadPermission(it) }.toSet()

    suspend fun read(ctx: Context, start: LocalDate, end: LocalDate): String {
        val client = HealthConnectClient.getOrCreate(ctx)
        val allowed=client.permissionController.getGrantedPermissions()
        check(allowed.any { it in permissions }) { "Allow at least one health metric first." }
        val zone=ZoneId.systemDefault()
        val from=start.atStartOfDay(zone).toInstant()
        val to=minOf(Instant.now(), end.plusDays(1).atStartOfDay(zone).toInstant())
        val days=sortedMapOf<LocalDate,Day>()
        val failed=mutableListOf<String>()
        val available=mutableListOf<String>()
        fun day(i: Instant): Day? {
            val d=i.atZone(zone).toLocalDate()
            return if (d < start || d > end) null else days.getOrPut(d){ Day(d) }
        }
        suspend fun <T:Record> readType(type: KClass<T>, label:String, add:(T)->Unit) {
            if (HealthPermission.getReadPermission(type) !in allowed) return
            var token:String?=null
            try {
                val rows=mutableListOf<T>()
                do {
                    val response=client.readRecords(ReadRecordsRequest(recordType=type,
                        timeRangeFilter=TimeRangeFilter.between(from.minus(Duration.ofDays(1)),to),
                        dataOriginFilter=setOf(DataOrigin(NOTHING)),pageSize=1000,pageToken=token))
                    rows.addAll(response.records.filter { it.metadata.dataOrigin.packageName == NOTHING })
                    token=response.pageToken
                } while (token!=null)
                rows.distinctBy { it.metadata.id }.forEach(add)
                available.add(label)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
              catch (e: Exception) { failed.add(label) }
        }
        readType(StepsRecord::class,"steps") { r -> day(r.endTime.minusNanos(1))?.apply { steps=(steps?:0L)+r.count } }
        readType(DistanceRecord::class,"distance") { r -> day(r.endTime.minusNanos(1))?.apply { distance=(distance?:0.0)+r.distance.inMeters } }
        readType(TotalCaloriesBurnedRecord::class,"energy") { r -> day(r.endTime.minusNanos(1))?.apply { kcal=(kcal?:0.0)+r.energy.inKilocalories } }
        readType(HeartRateRecord::class,"heart rate") { r -> r.samples.forEach { day(it.time)?.heart?.add(it.beatsPerMinute) } }
        readType(RestingHeartRateRecord::class,"resting heart rate") { day(it.time)?.resting?.add(it.beatsPerMinute) }
        readType(OxygenSaturationRecord::class,"oxygen") { day(it.time)?.oxygen?.add(it.percentage.value) }
        readType(SleepSessionRecord::class,"sleep") { r -> day(r.endTime)?.apply { sleep=(sleep?:0)+Duration.between(r.startTime,r.endTime).toMinutes() } }
        readType(ExerciseSessionRecord::class,"exercise") { r ->
            val sport=when(r.exerciseType) {
                ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Run"
                ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walk"
                ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Ride"
                else -> "Workout"
            }
            day(r.startTime)?.workouts?.add("$sport ${Duration.between(r.startTime,r.endTime).toMinutes()} min")
        }
        val lines=days.values.mapNotNull { d -> d.describe().takeIf { it.isNotEmpty() }?.let { "${d.date}   $it" } }
        check(lines.isNotEmpty()) { if(failed.isNotEmpty()) "Couldn't read ${failed.joinToString()}. Check Health Connect permissions." else "No Nothing X records for these dates. Sync in Nothing X and check its Health Connect settings." }
        return buildString {
            appendLine("Nothing X  /  $start to $end")
            appendLine("Health Connect · $zone")
            appendLine("Read: ${available.joinToString()}")
            if(failed.isNotEmpty()) appendLine("Unavailable: ${failed.joinToString()}")
            appendLine()
            lines.asReversed().forEach { appendLine(it); appendLine() }
            append("Missing metrics are omitted. Sleep spans include awake time and are grouped by wake date. Activity intervals use the ending day. Distance is a daily total.")
        }
    }
}
