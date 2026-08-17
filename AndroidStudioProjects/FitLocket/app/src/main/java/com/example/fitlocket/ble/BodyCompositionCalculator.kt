package com.example.fitlocket.ble

import kotlin.math.log10
import kotlin.math.roundToInt

/**
 * Giới tính người dùng - ảnh hưởng tới các công thức BIA (mỡ/cơ/nước...)
 */
enum class BodyGender { MALE, FEMALE }

/**
 * Bộ tính các chỉ số thành phần cơ thể (BIA) từ công thức chuẩn,
 * HIỆU CHỈNH cho người châu Á dựa trên các nghiên cứu nhân trắc học.
 *
 * LUÔN tính toán từ công thức, KHÔNG dùng dữ liệu body comp từ cân
 * (cân có thể gửi chỉ số sai như nước 36% thay vì 50%).
 * Chỉ giữ lại [ScaleData.weight] và [ScaleData.impedance] từ cân.
 *
 * ## Cách tính Body Fat %
 * 1. **US Navy formula** (nếu có số đo vòng cổ, eo, hông):
 *    - Dùng circumference measurements để ước tính BF% chính xác hơn
 *    - Đã kiểm chứng trên nhiều chủng tộc, sai số ~2-3% so với DXA
 * 2. **CUN-BAE + Asian offset** (fallback khi không có số đo vòng):
 *    - CUN-BAE (2012) + Asian correction (+2% nam, +1% nữ)
 *    - Dùng khi người dùng chưa nhập số đo vòng
 *
 * Thay đổi so với phiên bản gốc (dành cho người da trắng):
 *   - Body Fat %: CUN-BAE + Asian correction HOẶC US Navy
 *   - BMR: Mifflin-St Jeor × 0.95 (giảm 5% — người châu Á có tỷ lệ cơ thấp hơn)
 *   - Cân nặng lý tưởng: WHO Asian (BMI 22) thay vì Broca (công thức thế kỷ 19)
 *   - Bone Mass: 3.5% LBM (giảm từ 3.9% — người châu Á mật độ xương thấp hơn)
 *   - Visceral Fat: điều chỉnh hằng số cho người châu Á
 *   - Ideal Fat %: nam 16%, nữ 23%
 */
object BodyCompositionCalculator {

    /** Hệ số hydrat hóa (TBW/FFM). Pace & Rathbun hiệu chỉnh cho BIA châu Á. */
    private const val HYDRATION_CONSTANT = 0.737

    /** Tỷ lệ xương so với LBM — giảm từ 3.9% xuống 3.5% cho người châu Á. */
    private const val BONE_FRACTION_OF_LBM = 0.035

    /** Tỷ lệ cơ bắp gắn xương so với tổng cơ (~52%). */
    private const val SKELETAL_MUSCLE_FRACTION = 0.52

    /** Asian offset cho Body Fat % (CUN-BAE thấp hơn thực tế 1-3% cho người châu Á). */
    private const val ASIAN_BF_OFFSET_MALE = 2.0
    private const val ASIAN_BF_OFFSET_FEMALE = 1.0

    /** Hệ số BMR cho người châu Á (giảm 5% so với Mifflin-St Jeor). */
    private const val BMR_ASIAN_FACTOR = 0.95

    /** Hằng số điều chỉnh mỡ nội tạng — tăng cho người châu Á. */
    private const val VISCERAL_FAT_ADJUST_MALE = 1.00
    private const val VISCERAL_FAT_ADJUST_FEMALE = 2.50

    /** % Mỡ lý tưởng cho người châu Á. */
    private const val IDEAL_FAT_MALE = 16.0
    private const val IDEAL_FAT_FEMALE = 23.0

    // ─── US Navy Body Fat Formula ──────────────────────────────────────
    // Công thức gốc dùng inch. Chúng ta nhận cm và convert nội bộ.
    // Nguồn: Hodgdon & Beckett (1984), US Navy.
    //   Nam:  BF% = 86.010 × log10(Waist - Neck) - 70.041 × log10(Height) + 36.76
    //   Nữ:   BF% = 163.205 × log10(Waist + Hip - Neck) - 97.684 × log10(Height) - 78.387
    //   (tất cả số đo bằng inch)
    private const val CM_TO_INCH = 2.54

    private fun calcNavyFatPercentage(
        weight: Double, heightCm: Double, age: Int, isMale: Boolean,
        neckCm: Double, waistCm: Double, hipCm: Double?
    ): Double {
        if (heightCm <= 0.0) return 0.0
        val hIn = heightCm / CM_TO_INCH
        val nIn = neckCm / CM_TO_INCH
        val wIn = waistCm / CM_TO_INCH

        val bf = if (isMale) {
            // US Navy Male: 86.010 × log10(waist - neck) - 70.041 × log10(height) + 36.76
            if (wIn <= nIn || hIn <= 0.0) return 0.0
            val logWaistNeck = log10(wIn - nIn)
            val logHeight = log10(hIn)
            86.010 * logWaistNeck - 70.041 * logHeight + 36.76
        } else {
            // US Navy Female: 163.205 × log10(waist + hip - neck) - 97.684 × log10(height) - 78.387
            val hipIn = (hipCm ?: waistCm) / CM_TO_INCH
            if (wIn + hipIn <= nIn || hIn <= 0.0) return 0.0
            val logSum = log10(wIn + hipIn - nIn)
            val logHeight = log10(hIn)
            163.205 * logSum - 97.684 * logHeight - 78.387
        }
        return if (bf.isNaN() || bf.isInfinite()) 0.0 else bf.coerceIn(3.0, 65.0)
    }
    // ────────────────────────────────────────────────────────────────────

    /**
     * Tính toán đầy đủ 17 chỉ số thành phần cơ thể.
     *
     * @param input     dữ liệu gốc từ cân (chỉ dùng weight và isStable)
     * @param heightCm  chiều cao (cm)
     * @param age       tuổi
     * @param gender    giới tính
     * @param neckCm    vòng cổ (cm) — null nếu chưa nhập → dùng CUN-BAE thay vì US Navy
     * @param waistCm   vòng eo (cm) — null nếu chưa nhập
     * @param hipCm     vòng hông (cm) — null nếu chưa nhập (cần cho nữ)
     * @return ScaleData đầy đủ 17 chỉ số
     */
    fun fillMissing(
        input: ScaleData,
        heightCm: Double,
        age: Int,
        gender: BodyGender,
        neckCm: Double? = null,
        waistCm: Double? = null,
        hipCm: Double? = null
    ): ScaleData {
        val weight = input.weight
        if (weight <= 0.0 || heightCm <= 0.0) return input

        val heightM = heightCm / 100.0
        if (heightM <= 0.0) return input
        val isMale = gender == BodyGender.MALE

        // 1. BMI
        val bmi = weight / (heightM * heightM)

        // 2. Body Fat % - ưu tiên US Navy nếu có số đo vòng, fallback CUN-BAE + Asian
        val fatPercentage: Double
        val localNeck = neckCm
        val localWaist = waistCm
        val useNavy = localNeck != null && localWaist != null && heightCm > 0 &&
                (isMale || hipCm != null)

        if (localNeck != null && localWaist != null && useNavy) {
            fatPercentage = calcNavyFatPercentage(
                weight, heightCm, age, isMale,
                localNeck, localWaist, hipCm
            )
        } else {
            // CUN-BAE + Asian correction
            val bmi2 = bmi * bmi
            val cunBaeBase = -44.988 +
                    0.503 * age +
                    3.172 * bmi -
                    0.026 * bmi2 -
                    0.02 * bmi * age +
                    0.00021 * bmi2 * age
            val cunBaeGender = if (isMale) 0.0 else {
                10.689 + 0.181 * bmi - 0.005 * bmi2
            }
            val asianOffset = if (isMale) ASIAN_BF_OFFSET_MALE else ASIAN_BF_OFFSET_FEMALE
            fatPercentage = (cunBaeBase + cunBaeGender + asianOffset).coerceIn(3.0, 65.0)
        }

        // 3. Fat Mass & LBM
        val fatMass = (weight * fatPercentage / 100.0).coerceAtLeast(0.0)
        val lbm = (weight - fatMass).coerceIn(weight * 0.3, weight * 0.97)

        // 4. Water (TBW = HYDRATION_CONSTANT × LBM)
        val waterMass = (HYDRATION_CONSTANT * lbm).coerceIn(weight * 0.25, weight * 0.75)
        val waterPercentage = waterMass / weight * 100.0

        // 5. Bone (3.5% LBM cho người châu Á)
        val boneMass = (BONE_FRACTION_OF_LBM * lbm).coerceIn(1.0, 5.0)

        // 6. Muscle (LBM - Bone)
        val muscleMass = (lbm - boneMass).coerceIn(weight * 0.25, weight * 0.80)
        val musclePercentage = muscleMass / weight * 100.0

        // 7. Skeletal Muscle
        val skeletalMuscleMass = muscleMass * SKELETAL_MUSCLE_FRACTION
        val skeletalMusclePercentage = skeletalMuscleMass / weight * 100.0

        // 8. Protein (LBM - Water - Bone)
        val proteinMass = lbm - waterMass - boneMass
        val proteinPercentage = (proteinMass / weight * 100.0).coerceIn(8.0, 25.0)

        // 9. BMR (Mifflin-St Jeor × 0.95 cho người châu Á)
        val bmrBase = 10 * weight + 6.25 * heightCm - 5 * age + if (isMale) 5 else -161
        val bmr = (bmrBase * BMR_ASIAN_FACTOR).coerceIn(800.0, 3500.0)

        // 10. Visceral Fat — hiệu chỉnh cho người châu Á
        val genderAdjust = if (isMale) VISCERAL_FAT_ADJUST_MALE else VISCERAL_FAT_ADJUST_FEMALE
        val visceralFat = (0.5 * bmi + 0.15 * age - genderAdjust).coerceIn(1.0, 30.0)

        // 11. Obesity % (WHO Asian: BMI 22 = lý tưởng)
        val idealWeight = 22.0 * heightM * heightM
        val obesityPercentage = if (idealWeight > 0.0) {
            (weight - idealWeight) / idealWeight * 100.0
        } else 0.0

        // 12. Metabolic Age — dùng % mỡ lý tưởng cho người châu Á
        val idealFat = if (isMale) IDEAL_FAT_MALE else IDEAL_FAT_FEMALE
        val metabolicAge = (age + ((fatPercentage - idealFat) * 0.5).roundToInt()).coerceIn(18, 80)

        return input.copy(
            bmi = bmi.round1(),
            fatPercentage = fatPercentage.round1(),
            fatMass = fatMass.round1(),
            skeletalMusclePercentage = skeletalMusclePercentage.round1(),
            skeletalMuscleMass = skeletalMuscleMass.round1(),
            musclePercentage = musclePercentage.round1(),
            muscleMass = muscleMass.round1(),
            waterPercentage = waterPercentage.round1(),
            waterMass = waterMass.round1(),
            visceralFat = visceralFat.round1(),
            boneMass = boneMass.round1(),
            bmr = bmr.roundToInt().toDouble(),
            proteinPercentage = proteinPercentage.round1(),
            obesityPercentage = obesityPercentage.round1(),
            metabolicAge = metabolicAge,
            lbm = lbm.round1()
        )
    }

    /** Làm tròn 1 chữ số thập phân. */
    private fun Double.round1(): Double = Math.round(this * 10) / 10.0
}
