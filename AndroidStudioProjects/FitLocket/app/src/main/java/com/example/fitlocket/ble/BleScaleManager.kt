package com.example.fitlocket.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BleStatus {
    IDLE, SCANNING, DATA_RECEIVED, ERROR
}

data class ScaleData(
    // Cân nặng (Kg) - luôn đo trực tiếp từ cân
    val weight: Double = 0.0,
    // BMI
    val bmi: Double = 0.0,
    // Tỷ lệ mỡ (%)
    val fatPercentage: Double = 0.0,
    // Trọng lượng mỡ (Kg)
    val fatMass: Double = 0.0,
    // Tỷ lệ cơ bắp gắn với xương (%)
    val skeletalMusclePercentage: Double = 0.0,
    // Trọng lượng cơ bắp gắn với xương (Kg)
    val skeletalMuscleMass: Double = 0.0,
    // Lượng cơ (%)
    val musclePercentage: Double = 0.0,
    // Trọng lượng cơ bắp (Kg)
    val muscleMass: Double = 0.0,
    // Lượng nước (%)
    val waterPercentage: Double = 0.0,
    // Trọng lượng của nước (Kg)
    val waterMass: Double = 0.0,
    // Lượng mỡ nội tạng
    val visceralFat: Double = 0.0,
    // Lượng xương (Kg)
    val boneMass: Double = 0.0,
    // Tỷ lệ trao đổi chất cơ bản (BMR - kcal)
    val bmr: Double = 0.0,
    // Chất đạm (%)
    val proteinPercentage: Double = 0.0,
    // Béo phì (%) - tỷ lệ dư/thừa cân so với chuẩn
    val obesityPercentage: Double = 0.0,
    // Tuổi trao đổi chất
    val metabolicAge: Int = 0,
    // LBM - Lean Body Mass (Kg)
    val lbm: Double = 0.0,
    // Trạng thái ổn định (cân đã chốt số)
    val isStable: Boolean = false,
    // Trở kháng cơ thể (Ohm) - nếu cân gửi, giúp BIA chính xác hơn
    val impedance: Int = 0
)

/**
 * Quản lý kết nối và nhận dữ liệu từ cân Bluetooth (OKOK, Scale, Nuat...)
 * Quét Advertisement Data - không cần GATT connection
 * Hỗ trợ nhiều dòng cân: Chipsea/OKOK, Yolanda, Mi, và các dòng khác
 */
@SuppressLint("MissingPermission")
class BleScaleManager(private val context: Context) {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val bluetoothAdapter = bluetoothManager.adapter
    private val scanner: BluetoothLeScanner? get() = bluetoothAdapter?.bluetoothLeScanner

    private val _status = MutableStateFlow(BleStatus.IDLE)
    val status: StateFlow<BleStatus> = _status.asStateFlow()

    private val _scaleData = MutableStateFlow<ScaleData?>(null)
    val scaleData: StateFlow<ScaleData?> = _scaleData.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    // Thông tin người dùng để tính dự phòng các chỉ số BIA
    // (khi cân không gửi trực tiếp fat/muscle/water...)
    private var userHeightCm: Double = 170.0
    private var userAge: Int = 25
    private var userGender: BodyGender = BodyGender.MALE
    private var userNeckCm: Double? = null
    private var userWaistCm: Double? = null
    private var userHipCm: Double? = null

    /**
     * Cập nhật thông tin hồ sơ người dùng (chiều cao, tuổi, giới tính, số đo vòng).
     * Được dùng để tính dự phòng các chỉ số thành phần cơ thể khi cân không gửi.
     * Số đo vòng (cổ, eo, hông) giúp US Navy formula tính % mỡ chính xác hơn.
     */
    fun setUserProfile(
        heightCm: Double,
        age: Int,
        gender: BodyGender,
        neckCm: Double? = null,
        waistCm: Double? = null,
        hipCm: Double? = null
    ) {
        userHeightCm = heightCm
        userAge = age
        userGender = gender
        userNeckCm = neckCm
        userWaistCm = waistCm
        userHipCm = hipCm
    }

    private val handler = Handler(Looper.getMainLooper())
    private var stopScanRunnable: Runnable? = null

    // Giới hạn log để không spam (cùng 1 thiết bị chỉ log 1 lần/2 giây)
    private val lastLogTime = mutableMapOf<String, Long>()

    // Nhớ địa chỉ MAC của cân để chỉ nhận data từ cân, bỏ qua thiết bị khác
    private var scaleAddress: String? = null

    // Cờ lưu trạng thái scan để pause/resume khi app xuống/nên background
    private var wasScanningBeforePause = false

    // Coroutine scope cho debounce chốt số — tự động cancel khi scope bị huỷ
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    // Cờ "đã chốt số thật": đợi cân ổn định 1.5 giây trước khi chốt.
    // Không tin cờ isStable từ cân (Format A luôn báo true kể cả khi đang cân).
    private var lockTrackedWeight: Double? = null   // Cân nặng đang theo dõi
    private var isLocked = false                     // Đã chốt số thật
    private var lockConfirmJob: Job? = null          // Job debounce
    private var latestProcessedData: ScaleData? = null // Dữ liệu đã tính BIA mới nhất
    // Đếm số lần cân ổn định liên tiếp — yêu cầu ít nhất 3 lần trước khi debounce
    private var stableCount = 0
    // Pha thu thập: 2 giây đầu không compare stability, chỉ track max weight
    private var firstPacketTime: Long = 0L     // Thời điểm nhận gói tin hợp lệ đầu tiên
    private var maxWeightSeen: Double = 0.0   // Cân nặng lớn nhất thấy được (chống ramp-up)

    fun hasPermissions(): Boolean {
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        return permissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun startScanning() {
        if (!hasPermissions() || bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            _status.value = BleStatus.ERROR
            Log.e("BleScaleManager", "Không đủ quyền hoặc Bluetooth chưa bật")
            return
        }

        if (_isScanning.value) return

        // Hủy mọi debounce còn treo trước khi bắt đầu quét mới
        lockConfirmJob?.cancel()
        lockConfirmJob = null
        lockTrackedWeight = null
        stableCount = 0
        firstPacketTime = 0L
        maxWeightSeen = 0.0
        isLocked = false
        latestProcessedData = null

        _isScanning.value = true
        _status.value = BleStatus.SCANNING
        _scaleData.value = null
        scaleAddress = null
        lastLogTime.clear()

        stopScanRunnable?.let { handler.removeCallbacks(it) }
        stopScanRunnable = null

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setReportDelay(0)
            .build()

        try {
            scanner?.startScan(null, settings, scanCallback)
            Log.d("BleScaleManager", "Bắt đầu quét BLE...")
        } catch (e: SecurityException) {
            Log.e("BleScaleManager", "SecurityException startScan: ${e.message}")
            _status.value = BleStatus.ERROR
            _isScanning.value = false
        } catch (e: Exception) {
            Log.e("BleScaleManager", "Lỗi startScan: ${e.message}")
            _status.value = BleStatus.ERROR
            _isScanning.value = false
        }
    }

    fun stopScanning() {
        if (!_isScanning.value) return
        try {
            scanner?.stopScan(scanCallback)
        } catch (e: Exception) {
            Log.e("BleScaleManager", "Lỗi stopScan: ${e.message}")
        }
        lockConfirmJob?.cancel()
        lockConfirmJob = null
        lockTrackedWeight = null
        stableCount = 0
        firstPacketTime = 0L
        maxWeightSeen = 0.0
        isLocked = false
        latestProcessedData = null
        _isScanning.value = false
        _status.value = BleStatus.IDLE
        _scaleData.value = null
        scaleAddress = null
        stopScanRunnable?.let { handler.removeCallbacks(it) }
        stopScanRunnable = null
        Log.d("BleScaleManager", "Đã dừng quét.")
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            try {
                val deviceName = result.device?.name ?: ""
                val scanRecord = result.scanRecord ?: return

                // Rate-limit log: mỗi device chỉ log mỗi 2 giây
                val now = System.currentTimeMillis()
                val addr = result.device?.address ?: ""
                if (now - (lastLogTime[addr] ?: 0) > 2000) {
                    lastLogTime[addr] = now
                    Log.d("BleScaleManager", "=== Thiết bị: $deviceName ($addr) ===")
                }

                // Parse TỪNG gói tin - không filter tên, thử parse tất cả
                parseAdvertisementData(result, deviceName)
            } catch (e: Exception) {
                Log.e("BleScaleManager", "Lỗi onScanResult: ${e.message}")
            }
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e("BleScaleManager", "Quét thất bại: mã $errorCode")
            _status.value = BleStatus.ERROR
            _isScanning.value = false
        }
    }

    /**
     * Parse gói tin BLE - thử tất cả nguồn dữ liệu và tất cả format
     */
    private fun parseAdvertisementData(result: ScanResult, deviceName: String) {
        val scanRecord = result.scanRecord ?: return
        val now = System.currentTimeMillis()
        val addr = result.device?.address ?: ""

        // Nếu đã biết địa chỉ cân, chỉ nhận data từ cân đó
        if (scaleAddress != null && scaleAddress != addr) return

        // Thu thập TẤT CẢ dữ liệu có thể từ gói tin
        // QUAN TRỌNG: MFR trước SD/RAW vì MFR có format A chính xác nhất
        val allDataChunks = mutableListOf<Pair<String, ByteArray>>()

        // 1. Manufacturer Data (ưu tiên cao nhất — FORMAT A chính xác nhất)
        scanRecord.manufacturerSpecificData?.let { sparseArray ->
            for (i in 0 until sparseArray.size()) {
                val key = sparseArray.keyAt(i)
                val data = sparseArray.valueAt(i)
                if (data.size >= 3) {
                    allDataChunks.add("MFR[0x${String.format("%04X", key)}]" to data)
                    Log.d("BleScaleManager", "  MfrData[0x${String.format("%04X", key)}] (${data.size}B): ${data.toHexString()}")
                }
            }
        }

        // 2. Service Data (ưu tiên thấp — dễ bị parse sai bởi brute-force)
        scanRecord.serviceData?.forEach { (uuid, data) ->
            if (data.size >= 3) {
                allDataChunks.add("SD[$uuid]" to data)
                Log.d("BleScaleManager", "  ServiceData[${uuid}] (${data.size}B): ${data.toHexString()}")
            }
        }

        // 3. Raw bytes AD structure (cuối cùng — dễ bị nhiễu nhất)
        val rawBytes = scanRecord.bytes
        if (rawBytes != null) {
            if (now - (lastLogTime[addr] ?: 0) <= 2000) {
                Log.d("BleScaleManager", "  RawBytes (${rawBytes.size}B): ${rawBytes.toHexString()}")
            }
            extractAdStructures(rawBytes, allDataChunks)
        }

        // Thử parse từng chunk: tách riêng "cân nặng" và "body-composition"
        // vì OKOK thường gửi 2 frame khác nhau trong cùng 1 advertisement.
        var weightResult: ScaleData? = null
        var bodyCompExtra: ScaleData? = null

        for ((source, data) in allDataChunks) {
            // Thử parse cân nặng trước
            if (weightResult == null) {
                weightResult = tryParseAllFormats(data, source, deviceName, addr)
            }
            // Thử parse body-composition — chỉ từ MFR[..] thật (của cân), bỏ RAW + Microsoft/Apple
            if (bodyCompExtra == null && data.size >= 10 && source.startsWith("MFR[") && !source.contains("0x0006") && !source.contains("0x004C")) {
                bodyCompExtra = parseOkokBodyComposition(data, source)
            }
            if (weightResult != null && bodyCompExtra != null) break
        }

        if (weightResult != null) {
            // Gộp body-comp vào cân nặng (ưu tiên giá trị cân gửi)
            val merged = mergeBodyComposition(weightResult, bodyCompExtra)

            // Điền các chỉ số còn thiếu bằng công thức BIA dự phòng (tính mỗi gói tin)
            // Ưu tiên US Navy nếu có số đo vòng, fallback CUN-BAE + Asian
            val withIsStable = merged.copy(isStable = isLocked)
            val filled = BodyCompositionCalculator.fillMissing(
                withIsStable, userHeightCm, userAge, userGender,
                userNeckCm, userWaistCm, userHipCm
            )
            // Lưu dữ liệu mới nhất để debounce job dùng khi chốt
            latestProcessedData = filled

            val w = merged.weight

            // ===== CHỐT SỐ: Thu thập → Ổn định → Debounce =====
            // PHA 1 (0-2s): Thu thập, KHÔNG so stability, chỉ track max weight
            // PHA 2 (2s+):  Ổn định, 3 lần ±0.1kg + 3s debounce
            // LUÔN cập nhật _scaleData để UI hiển thị weight real-time

            // Ưu tiên: log mọi packet để debug
            Log.d("BleScaleManager", "WEIGHT: merged=$w kg | isLocked=$isLocked | firstTime=$firstPacketTime | stable=$stableCount")

            if (!isLocked) {
                if (firstPacketTime == 0L) {
                    firstPacketTime = System.currentTimeMillis()
                    maxWeightSeen = w
                    lockTrackedWeight = w
                    scaleAddress = addr
                    Log.d("BleScaleManager", "Gói đầu tiên: $w kg [$addr]")
                } else {
                    // Luôn cập nhật maxWeightSeen
                    if (w > maxWeightSeen) {
                        maxWeightSeen = w
                    }

                    val elapsed = System.currentTimeMillis() - firstPacketTime
                    val isInCollectionPhase = elapsed < 2000

                    if (isInCollectionPhase) {
                        // PHA THU THẬP
                        lockTrackedWeight = maxWeightSeen
                        Log.d("BleScaleManager", "Collection: w=$w kg, max=$maxWeightSeen kg (${elapsed}ms)")
                    } else {
                        // PHA CHỐT
                        val trackedWeight = lockTrackedWeight
                        if (stableCount == 0) {
                            lockTrackedWeight = maxWeightSeen
                            stableCount = 1
                            Log.d("BleScaleManager", "Stability start: ref=$maxWeightSeen kg, current=$w kg")
                        } else if (trackedWeight != null && kotlin.math.abs(w - trackedWeight) <= 0.1) {
                            stableCount++
                            Log.d("BleScaleManager", "Stable #$stableCount: $w kg (ref=$lockTrackedWeight)")

                            if (stableCount >= 3 && lockConfirmJob == null) {
                                Log.d("BleScaleManager", "Đủ $stableCount lần, đợi 3s debounce...")
                                lockConfirmJob = scope.launch {
                                    delay(3000)
                                    if (!isLocked) {
                                        isLocked = true
                                        val finalData = this@BleScaleManager.latestProcessedData
                                        Log.d("BleScaleManager", "LOCKED: ${finalData?.weight ?: lockTrackedWeight} kg")
                                        if (finalData != null) {
                                            _scaleData.value = finalData.copy(isStable = true)
                                            _status.value = BleStatus.DATA_RECEIVED
                                            stopScanImmediately()
                                        }
                                    }
                                    lockConfirmJob = null
                                }
                            }
                        } else {
                            Log.d("BleScaleManager", "Weight changed: $w kg (ref=$lockTrackedWeight) — reset")
                            lockConfirmJob?.cancel()
                            lockConfirmJob = null
                            lockTrackedWeight = w
                            stableCount = 1
                        }
                    }
                }

                // LUÔN cập nhật UI real-time
                _scaleData.value = filled.copy(isStable = false)
            }
            // Nếu isLocked=true: scanner đã dừng, không cần update
        }
    }

    /**
     * Trích từng AD structure từ raw bytes theo chuẩn BLE
     * Format: length, type, data...
     */
    private fun extractAdStructures(rawBytes: ByteArray, output: MutableList<Pair<String, ByteArray>>) {
        var offset = 0
        while (offset < rawBytes.size - 2) {
            val length = rawBytes[offset].toInt() and 0xFF
            if (length == 0 || offset + 1 + length > rawBytes.size) break
            val type = rawBytes[offset + 1].toInt() and 0xFF
            val typeName = when (type) {
                0xFF -> "MFR_SPEC"
                0x16 -> "SD_16"
                0x20 -> "SD_128"
                0x21 -> "SD_32"
                else -> "TYPE_0x${String.format("%02X", type)}"
            }
            // Type 0xFF: Manufacturer Specific = [2 byte mfrID] + data
            // Type 0x16: Service Data 16-bit = [2 byte UUID] + data
            // Type 0x20/0x21: Service Data 128/32-bit = [UUID] + data
            val payloadStart = when (type) {
                0xFF, 0x16, 0x20 -> offset + 2 + 2 // skip length, type, 2-byte ID/UUID
                0x21 -> offset + 2 + 4         // skip length, type, 4-byte UUID
                else -> offset + 2              // skip length, type
            }
            val payloadEnd = offset + 1 + length
            if (payloadEnd > payloadStart && payloadEnd <= rawBytes.size) {
                val payload = rawBytes.copyOfRange(payloadStart, payloadEnd)
                if (payload.size >= 3) {
                    output.add("RAW_$typeName" to payload)
                    Log.d("BleScaleManager", "  AD[$typeName] (${payload.size}B): ${payload.toHexString()}")
                }
            }
            offset += 1 + length
        }
    }

    /**
     * Thử tất cả format parse trên một chunk dữ liệu
     * Ưu tiên format theo manufacturer ID trước, rồi brute-force
     */
    /** Debug flag: bật = in log brute-force chi tiết (default tắt) */
    private val DEBUG_BRUTE_FORCE = false

    private fun tryParseAllFormats(data: ByteArray, source: String, deviceName: String, addr: String): ScaleData? {
        // CHỈ parse từ MFR[x] (có mã nhà sản xuất), bỏ qua RAW_MFR_SPEC (mất mã)
        val isMfr = source.startsWith("MFR[") && !source.contains("0x0006") && !source.contains("0x004C")

        // =============================================
        // FORMAT A: Cân OKOK/Chipsea - MfrData (ưu tiên cao nhất)
        //   offset 0-1 = control/status byte (LUÔN SAI — 0x2009=82.01, 0x2022=82.26)
        //   offset 2-3 = weight THẬT (0x246D=93.25 kg, 0x121B=46.35 kg)
        //   offset 1-2 = một số dòng cũ gửi weight ở đây
        // → Thử offset 2 trước, rồi 1 (KHÔNG BAO GIỜ thử offset 0)
        // =============================================
        if (isMfr) {
            if (data.size >= 8) {
                Log.d("BleScaleManager", "  FORMAT A: ${data.size}B: ${data.toHexString()} [$source]")
                // Thử offset 0-1 trước (chuẩn OKOK: weight ở đây)
                for (startIdx in intArrayOf(0, 2, 1)) {
                    if (startIdx + 1 >= data.size) continue
                    val wH = data[startIdx].toInt() and 0xFF
                    val wL = data[startIdx + 1].toInt() and 0xFF
                    val raw = (wH shl 8) or wL
                    val kg = raw / 100.0
                    if (kg in 10.0..250.0) {
                        Log.d("BleScaleManager", "  >> FORMAT A offset=$startIdx: 0x${String.format("%04X", raw)} -> $kg kg ✅")
                        return ScaleData(weight = kg, bmi = 0.0, isStable = true)
                    } else {
                        Log.d("BleScaleManager", "  FORMAT A offset=$startIdx: 0x${String.format("%04X", raw)} -> $kg kg (out of range)")
                    }
                }
                Log.d("BleScaleManager", "  FORMAT A: no valid weight at offset 0, 2, or 1")
            } else {
                Log.d("BleScaleManager", "  FORMAT A skipped: data too small (${data.size}B, need >=8)")
            }
        }

        // =============================================
        // FORMAT 1: Chipsea/OKOK LE ÷200, status byte 6
        // =============================================
        if (isMfr && data.size >= 7) {
            val rawLE = ((data[1].toInt() and 0xFF) shl 8) or (data[0].toInt() and 0xFF)
            val kg = rawLE / 200.0
            if (kg in 10.0..250.0) {
                val status = data[6].toInt() and 0xFF
                if (status == 0x02 || status == 0x03) {
                    Log.d("BleScaleManager", "  >> FORMAT 1: $kg kg (status=0x${String.format("%02X", status)}) [$source]")
                    return ScaleData(weight = kg, bmi = 0.0, isStable = status == 0x03)
                }
            }
        }

        // =============================================
        // FORMAT 2: Yolanda BE ÷10, status byte 0
        // =============================================
        if (isMfr && data.size >= 3) {
            val status = data[0].toInt() and 0xFF
            val wH = data[1].toInt() and 0xFF
            val wL = data[2].toInt() and 0xFF
            val kg = ((wH shl 8) or wL) / 10.0
            if (kg in 10.0..250.0 && (status == 0x02 || status == 0x03)) {
                Log.d("BleScaleManager", "  >> FORMAT 2: $kg kg (status=0x${String.format("%02X", status)}) [$source]")
                return ScaleData(weight = kg, bmi = 0.0, isStable = status == 0x03)
            }
        }

        // =============================================
        // FORMAT 3: Brute-force — quét mọi offset, mọi divisor
        // =============================================
        if (isMfr && data.size >= 3) {
            for (divisor in intArrayOf(10, 20, 100, 200)) {
                for (startIdx in 0..maxOf(0, data.size - 2)) {
                    val wH = data[startIdx].toInt() and 0xFF
                    val wL = data[startIdx + 1].toInt() and 0xFF
                    val raw = (wH shl 8) or wL
                    val kg = raw / divisor.toDouble()
                    if (kg in 20.0..200.0) {
                        val statusIdx = startIdx + 2
                        if (statusIdx < data.size) {
                            val status = data[statusIdx].toInt() and 0xFF
                            if (status == 0x02 || status == 0x03) {
                                Log.d("BleScaleManager", "  >> FORMAT 3 idx=$startIdx div=$divisor: $kg kg [$source]")
                                return ScaleData(weight = kg, bmi = 0.0, isStable = status == 0x03)
                            } else if (DEBUG_BRUTE_FORCE) {
                                Log.d("BleScaleManager", "    FORMAT 3 idx=$startIdx div=$divisor: $kg kg (status=0x${String.format("%02X", status)} wrong)")
                            }
                        }
                    } else if (DEBUG_BRUTE_FORCE) {
                        Log.d("BleScaleManager", "    FORMAT 3 idx=$startIdx div=$divisor: $kg kg (out of range)")
                    }
                }
            }
        }

        // FORMATS 1&2 chỉ chạy trên MFR — SD/RAW từ thiết bị lạ dễ gây false positive!
        return null
    }

    /**
     * Parse các chỉ số thành phần cơ thể từ frame OKOK/Chipsea.
     *
     * OKOK gửi body-composition trong một frame riêng (thường 16-20 byte) CÁCH frame cân nặng.
     * Cấu trúc phổ biến (sau khi bỏ prefix vendor/UUID):
     *   [0]    control/seq byte
     *   [1,2]  weight (Big Endian) / 200  -> kg
     *   [3,4]  impedance (Big Endian)     -> Ohm
     *   [5]    body fat %        / 1.0
     *   [6]    body water %      / 1.0
     *   [7]    muscle %          / 1.0
     *   [8]    skeletal muscle % / 1.0
     *   [9]    bone mass (kg*10) / 10.0
     *   [10]   protein %         / 1.0
     *   [11,12]BMR (Big Endian)  -> kcal
     *   [13]   visceral fat
     *   [14]   metabolic age
     *   [15,16]LBM (Big Endian/10) -> kg
     *
     * LƯU Ý: Offset trên là phổ biến nhưng CÓ THỂ LỆCH theo từng model cân.
     * Nếu các chỉ số hiển thị sai, mở Logcat tag "BleScaleManager", tìm dòng
     * "BODY-COMP frame" rồi gửi hex cho dev để chỉnh offset.
     */
    private fun parseOkokBodyComposition(data: ByteArray, source: String): ScaleData? {
        if (data.size < 10) return null

        // Log chi tiết frame dài để debug offset
        Log.d("BleScaleManager", "BODY-COMP frame (${data.size}B) [$source]: ${data.toHexString()}")

        // Trở kháng (impedance) - giúp BIA chính xác hơn, thường ở offset 3-4
        val impedance = if (data.size > 4) {
            val iH = data[3].toInt() and 0xFF
            val iL = data[4].toInt() and 0xFF
            ((iH shl 8) or iL)
        } else 0

        // Fat % - offset 5
        val fatPct = if (data.size > 5) (data[5].toInt() and 0xFF).toDouble() else 0.0
        // Water % - offset 6
        val waterPct = if (data.size > 6) (data[6].toInt() and 0xFF).toDouble() else 0.0
        // Muscle % - offset 7
        val musclePct = if (data.size > 7) (data[7].toInt() and 0xFF).toDouble() else 0.0
        // Skeletal muscle % - offset 8
        val skeletalPct = if (data.size > 8) (data[8].toInt() and 0xFF).toDouble() else 0.0
        // Bone mass (kg) - offset 9 (giá trị thường /10)
        val boneMass = if (data.size > 9) (data[9].toInt() and 0xFF) / 10.0 else 0.0
        // Protein % - offset 10
        val proteinPct = if (data.size > 10) (data[10].toInt() and 0xFF).toDouble() else 0.0
        // BMR (kcal) - offset 11-12 Big Endian
        val bmr = if (data.size > 12) {
            val bH = data[11].toInt() and 0xFF
            val bL = data[12].toInt() and 0xFF
            ((bH shl 8) or bL).toDouble()
        } else 0.0
        // Visceral fat - offset 13 (trả về Double để hỗ trợ giá trị thập phân từ công thức BIA)
        val visceralFat = if (data.size > 13) (data[13].toInt() and 0xFF).toDouble() else 0.0
        // Metabolic age - offset 14
        val metabolicAge = if (data.size > 14) data[14].toInt() and 0xFF else 0
        // LBM (kg) - offset 15-16 Big Endian /10
        val lbm = if (data.size > 16) {
            val lH = data[15].toInt() and 0xFF
            val lL = data[16].toInt() and 0xFF
            ((lH shl 8) or lL) / 10.0
        } else 0.0

        // Chỉ trả về nếu có ít nhất 1 chỉ số thành phần hợp lệ
        val hasBodyComp = fatPct > 0 || waterPct > 0 || musclePct > 0 || impedance > 0 || bmr > 0
        if (!hasBodyComp) return null

        // Log các giá trị đã parse để dễ đối chiếu
        Log.d("BleScaleManager", "  BODY-COMP parsed: impedance=$impedance Ω, fat=$fatPct%, water=$waterPct%, " +
                "muscle=$musclePct%, skeletal=$skeletalPct%, bone=${boneMass}kg, protein=$proteinPct%, " +
                "bmr=${bmr}kcal, visceral=$visceralFat, metaAge=$metabolicAge, lbm=${lbm}kg")

        return ScaleData(
            fatPercentage = if (fatPct in 3.0..60.0) fatPct else 0.0,
            waterPercentage = if (waterPct in 35.0..75.0) waterPct else 0.0,
            musclePercentage = if (musclePct in 20.0..70.0) musclePct else 0.0,
            skeletalMusclePercentage = if (skeletalPct in 20.0..60.0) skeletalPct else 0.0,
            boneMass = if (boneMass in 1.0..6.0) boneMass else 0.0,
            proteinPercentage = if (proteinPct in 10.0..25.0) proteinPct else 0.0,
            bmr = if (bmr in 800.0..4000.0) bmr else 0.0,
            visceralFat = if (visceralFat in 1.0..59.0) visceralFat else 0.0,
            metabolicAge = if (metabolicAge in 10..100) metabolicAge else 0,
            lbm = if (lbm in 20.0..150.0) lbm else 0.0,
            impedance = impedance
        )
    }

    /**
     * Gộp chỉ số body-comp (từ [extra]) vào dữ liệu cân nặng [base].
     * Ưu tiên giá trị không bằng 0. isStable theo base.
     */
    private fun mergeBodyComposition(base: ScaleData, extra: ScaleData?): ScaleData {
        if (extra == null) return base
        fun pick(b: Double, e: Double) = if (e > 0.0) e else b
        return base.copy(
            fatPercentage = pick(base.fatPercentage, extra.fatPercentage),
            waterPercentage = pick(base.waterPercentage, extra.waterPercentage),
            musclePercentage = pick(base.musclePercentage, extra.musclePercentage),
            skeletalMusclePercentage = pick(base.skeletalMusclePercentage, extra.skeletalMusclePercentage),
            boneMass = pick(base.boneMass, extra.boneMass),
            proteinPercentage = pick(base.proteinPercentage, extra.proteinPercentage),
            bmr = pick(base.bmr, extra.bmr),
            visceralFat = if (extra.visceralFat > 0.0) extra.visceralFat else base.visceralFat,
            metabolicAge = if (extra.metabolicAge > 0) extra.metabolicAge else base.metabolicAge,
            lbm = pick(base.lbm, extra.lbm),
            impedance = if (extra.impedance > 0) extra.impedance else base.impedance
        )
    }

    /**
     * Dừng quét ngay lập tức nhưng KHÔNG xoá dữ liệu cân đã hiển thị.
     * Được gọi tự động khi cơ chế lock xác nhận cân đã chốt số.
     * Giữ nguyên [_scaleData] và [_status] để UI tiếp tục hiển thị kết quả.
     */
    private fun stopScanImmediately() {
        if (!_isScanning.value) return
        try {
            scanner?.stopScan(scanCallback)
        } catch (e: Exception) {
            Log.e("BleScaleManager", "Lỗi stopScan ngay: ${e.message}")
        }
        _isScanning.value = false
        // KHÔNG xoá _scaleData, KHÔNG đổi _status — giữ DATA_RECEIVED để UI hiển thị
        stopScanRunnable?.let { handler.removeCallbacks(it) }
        stopScanRunnable = null
        Log.d("BleScaleManager", "Đã dừng quét ngay sau khi chốt số.")
    }

    /**
     * Hủy quét Bluetooth ngay lập tức và đưa UI về trạng thái IDLE.
     * Khác với [stopScanning] ở chỗ KHÔNG kiểm tra [_isScanning] — luôn thực hiện.
     * An toàn khi gọi liên tục (check null adapter/scanner trước khi stop).
     * Dùng khi user bấm nút "Hủy tìm kiếm" trên màn hình chờ.
     */
    fun cancelScanning() {
        // Hủy debounce đang chạy (nếu có)
        lockConfirmJob?.cancel()
        lockConfirmJob = null
        lockTrackedWeight = null
        stableCount = 0
        firstPacketTime = 0L
        maxWeightSeen = 0.0
        isLocked = false
        latestProcessedData = null
        // Dừng scanner an toàn: check null tránh crash
        try {
            val s = scanner
            if (s != null && bluetoothAdapter?.isEnabled == true) {
                s.stopScan(scanCallback)
            }
        } catch (e: Exception) {
            Log.e("BleScaleManager", "Lỗi cancelScanning - stopScan: ${e.message}")
        }
        // Luôn reset state bất kể scanner có đang chạy hay không
        _isScanning.value = false
        _status.value = BleStatus.IDLE
        stopScanRunnable?.let { handler.removeCallbacks(it) }
        stopScanRunnable = null
        Log.d("BleScaleManager", "Đã hủy quét Bluetooth.")
    }

    /**
     * Đặt lại toàn bộ trạng thái để sẵn sàng cho lần cân mới.
     * Xoá sạch dữ liệu cân cũ, mở chốt khóa, reset address filter.
     * KHÔNG ảnh hưởng đến scanner (đã dừng hoặc đang chạy đều được).
     * Dùng khi user bấm "Đóng" kết quả hoặc muốn cân lại.
     */
    fun resetForNewScan() {
        lockConfirmJob?.cancel()
        lockConfirmJob = null
        lockTrackedWeight = null
        stableCount = 0
        firstPacketTime = 0L
        maxWeightSeen = 0.0
        isLocked = false
        latestProcessedData = null
        _scaleData.value = null
        _status.value = BleStatus.IDLE
        _isScanning.value = false
        scaleAddress = null
        lastLogTime.clear()
        stopScanRunnable?.let { handler.removeCallbacks(it) }
        stopScanRunnable = null
        Log.d("BleScaleManager", "Đã reset sẵn sàng cho lần cân mới.")
    }

    // Extension: ByteArray → hex string
    private fun ByteArray.toHexString() = joinToString(" ") { String.format("%02X", it) }

    /**
     * Tạm dừng quét Bluetooth khi app xuống background.
     * Lưu trạng thái để có thể resume sau.
     * Tránh tốn pin khi app không hiển thị.
     */
    fun pauseScanning() {
        wasScanningBeforePause = _isScanning.value
        if (_isScanning.value) {
            try {
                scanner?.stopScan(scanCallback)
            } catch (e: Exception) {
                Log.e("BleScaleManager", "Lỗi khi stopScan", e)
            }
            _isScanning.value = false
            Log.d("BleScaleManager", "Đã tạm dừng quét (app xuống background).")
        }
    }

    /**
     * Tiếp tục quét Bluetooth khi app lên foreground.
     * Chỉ quét lại nếu trước khi pause đang quét.
     */
    fun resumeScanning() {
        if (wasScanningBeforePause && !_isScanning.value && !isLocked) {
            wasScanningBeforePause = false
            // Khởi tạo lại scan với settings cũ
            try {
                val settings = ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .setReportDelay(0)
                    .build()
                scanner?.startScan(null, settings, scanCallback)
                _isScanning.value = true
                Log.d("BleScaleManager", "Đã tiếp tục quét (app lên foreground).")
            } catch (e: SecurityException) {
                Log.e("BleScaleManager", "SecurityException resumeScan: ${e.message}")
                _isScanning.value = false
                _status.value = BleStatus.ERROR
            } catch (e: Exception) {
                Log.e("BleScaleManager", "Lỗi resumeScan: ${e.message}")
                _isScanning.value = false
                _status.value = BleStatus.ERROR
            }
        } else {
            wasScanningBeforePause = false
        }
    }

    fun disconnect() {
        lockConfirmJob?.cancel()
        lockConfirmJob = null
        lockTrackedWeight = null
        stableCount = 0
        firstPacketTime = 0L
        maxWeightSeen = 0.0
        isLocked = false
        latestProcessedData = null
        wasScanningBeforePause = false
        stopScanning()
    }
}
