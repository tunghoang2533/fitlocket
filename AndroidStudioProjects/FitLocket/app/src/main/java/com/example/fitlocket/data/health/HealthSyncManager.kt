package com.example.fitlocket.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Percentage
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Quản lý đồng bộ dữ liệu với Google Health Connect.
 *
 * Cho phép:
 * - Ghi cân nặng, % mỡ, LBM sau mỗi lần cân
 * - Ghi buổi tập sau khi hoàn thành workout
 * - Đọc bước chân, nhịp tim từ các app khác (Samsung Health, Google Fit...)
 *
 * Yêu cầu:
 * - Android 9+ (API 28)
 * - Health Connect APK (có sẵn trên Android 14+, tải từ Play Store cho Android 9-13)
 * - Người dùng cấp quyền trong app Health Connect
 */
class HealthSyncManager(private val context: Context) {

    /**
     * Kiểm tra Health Connect có sẵn không dùng getSdkStatus() —
     * đây là cách chính xác theo tài liệu Google.
     * getOrCreate() sẽ throw UnsupportedOperationException nếu HC không có,
     * không trả về null → isAvailable check cũ luôn = true là sai.
     */
    val isAvailable: Boolean
        get() = HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    private val healthConnectClient: HealthConnectClient? by lazy {
        if (isAvailable) {
            try {
                HealthConnectClient.getOrCreate(context)
            } catch (e: Exception) {
                android.util.Log.e("HealthSync", "Không thể khởi tạo HealthConnectClient: ${e.message}")
                null
            }
        } else null
    }

    // ─── Danh sách quyền cần thiết ───
    val requiredPermissions: Set<String>
        get() = setOf(
            HealthPermission.getWritePermission(WeightRecord::class),
            HealthPermission.getWritePermission(BodyFatRecord::class),
            HealthPermission.getWritePermission(LeanBodyMassRecord::class),
            HealthPermission.getWritePermission(ExerciseSessionRecord::class),
            HealthPermission.getReadPermission(StepsRecord::class)
        )

    // ====================================================================
    //  KIỂM TRA & YÊU CẦU QUYỀN
    // ====================================================================

    /** Kiểm tra quyền đã được cấp chưa. */
    suspend fun hasAllPermissions(): Boolean {
        val client = healthConnectClient ?: return false
        return try {
            val granted = client.permissionController.getGrantedPermissions()
            granted.containsAll(requiredPermissions)
        } catch (e: Exception) {
            false
        }
    }

    /** Kiểm tra quyền cụ thể. */
    suspend fun hasPermission(permission: String): Boolean {
        val client = healthConnectClient ?: return false
        return try {
            val granted = client.permissionController.getGrantedPermissions()
            granted.contains(permission)
        } catch (e: Exception) {
            false
        }
    }

    /** Kiểm tra quyền đọc bước chân. */
    suspend fun hasStepsReadPermission(): Boolean {
        return hasPermission(HealthPermission.getReadPermission(StepsRecord::class))
    }

    /** Lấy intent để mở màn hình cấp quyền Health Connect. */
    fun getPermissionIntentContract() = PermissionController.createRequestPermissionResultContract()

    /** Lấy danh sách quyền cần yêu cầu. */
    fun getPermissionsToRequest(): Set<String> = requiredPermissions

    // ====================================================================
    //  GHI DỮ LIỆU (FitLocket → Health Connect)
    // ====================================================================

    /**
     * Ghi cân nặng vào Health Connect.
     * Gọi sau mỗi lần cân thành công.
     */
    suspend fun writeWeight(weightKg: Double) {
        val client = healthConnectClient ?: return
        val now = ZonedDateTime.now()
        try {
            val record = WeightRecord(
                weight = Mass.kilograms(weightKg),
                time = now.toInstant(),
                zoneOffset = now.offset,
                metadata = Metadata.manualEntry(
                    clientRecordId = "fitlocket_weight_${System.currentTimeMillis()}"
                )
            )
            client.insertRecords(listOf(record))
        } catch (e: Exception) {
            android.util.Log.e("HealthSync", "Lỗi ghi cân nặng: ${e.message}")
        }
    }

    /**
     * Ghi % mỡ cơ thể vào Health Connect.
     */
    suspend fun writeBodyFat(fatPercentage: Double) {
        val client = healthConnectClient ?: return
        if (fatPercentage <= 0) return
        val now = ZonedDateTime.now()
        try {
            val record = BodyFatRecord(
                percentage = Percentage(fatPercentage),
                time = now.toInstant(),
                zoneOffset = now.offset,
                metadata = Metadata.manualEntry(
                    clientRecordId = "fitlocket_fat_${System.currentTimeMillis()}"
                )
            )
            client.insertRecords(listOf(record))
        } catch (e: Exception) {
            android.util.Log.e("HealthSync", "Lỗi ghi % mỡ: ${e.message}")
        }
    }

    /**
     * Ghi LBM (Lean Body Mass) vào Health Connect.
     */
    suspend fun writeLeanBodyMass(lbmKg: Double) {
        val client = healthConnectClient ?: return
        if (lbmKg <= 0) return
        val now = ZonedDateTime.now()
        try {
            val record = LeanBodyMassRecord(
                mass = Mass.kilograms(lbmKg),
                time = now.toInstant(),
                zoneOffset = now.offset,
                metadata = Metadata.manualEntry(
                    clientRecordId = "fitlocket_lbm_${System.currentTimeMillis()}"
                )
            )
            client.insertRecords(listOf(record))
        } catch (e: Exception) {
            android.util.Log.e("HealthSync", "Lỗi ghi LBM: ${e.message}")
        }
    }

    /**
     * Ghi đồng thời cân nặng + % mỡ + LBM.
     * Tối ưu: gộp nhiều records vào 1 lần insert.
     */
    suspend fun writeBodyComposition(
        weightKg: Double,
        fatPercentage: Double? = null,
        lbmKg: Double? = null
    ) {
        val client = healthConnectClient ?: return
        val now = ZonedDateTime.now()
        val records = mutableListOf<Record>()

        // Weight
        records.add(
            WeightRecord(
                weight = Mass.kilograms(weightKg),
                time = now.toInstant(),
                zoneOffset = now.offset,
                metadata = Metadata.manualEntry(
                    clientRecordId = "fitlocket_weight_${System.currentTimeMillis()}"
                )
            )
        )

        // Body Fat %
        if (fatPercentage != null && fatPercentage > 0) {
            records.add(
                BodyFatRecord(
                    percentage = Percentage(fatPercentage),
                    time = now.toInstant(),
                    zoneOffset = now.offset,
                    metadata = Metadata.manualEntry(
                        clientRecordId = "fitlocket_fat_${System.currentTimeMillis()}"
                    )
                )
            )
        }

        // Lean Body Mass
        if (lbmKg != null && lbmKg > 0) {
            records.add(
                LeanBodyMassRecord(
                    mass = Mass.kilograms(lbmKg),
                    time = now.toInstant(),
                    zoneOffset = now.offset,
                    metadata = Metadata.manualEntry(
                        clientRecordId = "fitlocket_lbm_${System.currentTimeMillis()}"
                    )
                )
            )
        }

        try {
            client.insertRecords(records)
        } catch (e: Exception) {
            android.util.Log.e("HealthSync", "Lỗi ghi body composition: ${e.message}")
        }
    }

    // ====================================================================
    //  ĐỌC DỮ LIỆU (Health Connect → FitLocket)
    // ====================================================================

    /**
     * Đọc số bước chân trong khoảng thời gian.
     * Có thể dùng để hiển thị steps hôm nay trên dashboard.
     */
    suspend fun readSteps(startTime: Instant, endTime: Instant): Long {
        val client = healthConnectClient ?: return 0L
        return try {
            val request = ReadRecordsRequest(
                recordType = StepsRecord::class,
                timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
            )
            val response = client.readRecords(request)
            response.records.sumOf { it.count }
        } catch (e: Exception) {
            android.util.Log.e("HealthSync", "Lỗi đọc steps: ${e.message}")
            0L
        }
    }

    /** Đọc steps hôm nay (từ 00:00 đến hiện tại). */
    suspend fun readTodaySteps(): Long {
        val now = Instant.now()
        val startOfDay = now.atZone(ZoneId.systemDefault()).toLocalDate()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
        return readSteps(startOfDay, now)
    }

    /** Đọc steps trong 7 ngày gần nhất, trả về map Ngày -> Steps. */
    suspend fun readWeeklySteps(): Map<java.time.LocalDate, Long> {
        val client = healthConnectClient ?: return emptyMap()
        val today = java.time.LocalDate.now()
        val startDate = today.minusDays(6)
        val startOfWeek = startDate.atStartOfDay(ZoneId.systemDefault()).toInstant()
        val endOfToday = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant()

        return try {
            val request = ReadRecordsRequest(
                recordType = StepsRecord::class,
                timeRangeFilter = TimeRangeFilter.between(startOfWeek, endOfToday)
            )
            val response = client.readRecords(request)
            response.records
                .groupBy { it.startTime.atZone(ZoneId.systemDefault()).toLocalDate() }
                .mapValues { (_, records) -> records.sumOf { it.count } }
        } catch (_: Exception) { emptyMap() }
    }

    /**
     * Đọc steps trong khoảng thời gian, trả về map Ngày -> Steps (1 lần gọi API).
     * Tối ưu hơn so với gọi [readSteps] cho từng ngày riêng lẻ.
     * Dùng trong ReportViewModel để lấy steps theo ngày cho cả tháng.
     */
    suspend fun readStepsByDay(startTime: Instant, endTime: Instant): Map<java.time.LocalDate, Long> {
        val client = healthConnectClient ?: return emptyMap()
        return try {
            val request = ReadRecordsRequest(
                recordType = StepsRecord::class,
                timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
            )
            val response = client.readRecords(request)
            response.records
                .groupBy { it.startTime.atZone(ZoneId.systemDefault()).toLocalDate() }
                .mapValues { (_, records) -> records.sumOf { it.count } }
        } catch (_: Exception) { emptyMap() }
    }
}
