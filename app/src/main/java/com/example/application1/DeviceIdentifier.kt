package com.example.heartratewatch

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Log
import java.util.UUID

/**
 * Android 기기 고유 번호 불러오기
 * Wear OS와 일반 Android 모두 지원
 */
object DeviceIdentifier {

    private const val TAG = "DeviceIdentifier"

    /**
     * 기기 고유 번호 (고유도: 높음)
     * Android OS 설치마다 고유한 64비트 ID
     * 기기 초기 부팅 시 생성되며, 초기화되면 변경됨
     * 
     * Wear OS에서도 동일하게 작동
     */
    fun getAndroidId(context: Context): String {
        return try {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ANDROID_ID
            ) ?: "UNKNOWN"
        } catch (e: Exception) {
            Log.e(TAG, "Error getting Android ID", e)
            "UNKNOWN"
        }
    }

    /**
     * 기기 모델명
     * 예: "Galaxy Watch 7", "SM-R950", 등
     */
    fun getDeviceModel(): String {
        return try {
            "${Build.MANUFACTURER} ${Build.MODEL}"
        } catch (e: Exception) {
            Log.e(TAG, "Error getting device model", e)
            "UNKNOWN"
        }
    }

    /**
     * 빌드 Fingerprint
     * 기기 빌드의 고유한 식별 정보
     * 형식: BRAND/PRODUCT/DEVICE:VERSION/BUILD_ID/FINGERPRINT:BUILD_TYPE/TAGS
     * 
     * 예: samsung/r950/r950:14/UP1A.231005.007/M3E1L12345:userdebug/test-keys
     */
    fun getBuildFingerprint(): String {
        return try {
            Build.FINGERPRINT
        } catch (e: Exception) {
            Log.e(TAG, "Error getting build fingerprint", e)
            "UNKNOWN"
        }
    }

    /**
     * 종합 기기 고유 ID 생성 (UUID 기반)
     * 여러 기기 정보를 조합하여 고유한 UUID 생성
     * 가장 신뢰성 높은 방법
     */
    fun generateComprehensiveDeviceId(context: Context): String {
        return try {
            val androidId = getAndroidId(context)
            val model = Build.MODEL
            val manufacturer = Build.MANUFACTURER

            // 여러 정보를 조합하여 UUID 생성
            val combined = "$manufacturer-$model-$androidId"
            val uuid = UUID.nameUUIDFromBytes(combined.toByteArray()).toString()

            Log.d(TAG, "Generated comprehensive device ID: $uuid")
            combined
        } catch (e: Exception) {
            Log.e(TAG, "Error generating comprehensive device ID", e)
            UUID.randomUUID().toString()
        }
    }

    /**
     * 심플한 기기 고유 ID (권장 - Wear OS용)
     * AndroidID만 사용 (가장 간단하고 신뢰성 높음)
     */
    fun getSimpleDeviceId(context: Context): String {
        return getAndroidId(context)
    }

    /**
     * 모든 기기 정보 출력 (디버깅용)
     */
    fun printAllDeviceInfo(context: Context) {
        Log.d(TAG, """
            ===== Device Information =====
            Android ID: ${getAndroidId(context)}
            Device Model: ${getDeviceModel()}
            Build Fingerprint: ${getBuildFingerprint()}
            Manufacturer: ${Build.MANUFACTURER}
            Brand: ${Build.BRAND}
            Product: ${Build.PRODUCT}
            Device: ${Build.DEVICE}
            Board: ${Build.BOARD}
            OS Version: ${Build.VERSION.RELEASE}
            API Level: ${Build.VERSION.SDK_INT}
            Build ID: ${Build.ID}
            Build Type: ${Build.TYPE}
            Comprehensive ID: ${generateComprehensiveDeviceId(context)}
            ================================
        """.trimIndent())
    }

    /**
     * 기기 정보 맵으로 반환
     */
    fun getDeviceInfoMap(context: Context): Map<String, String> {
        return mapOf(
            "androidId" to getAndroidId(context),
            "model" to Build.MODEL,
            "manufacturer" to Build.MANUFACTURER,
            "brand" to Build.BRAND,
            "device" to Build.DEVICE,
            "osVersion" to Build.VERSION.RELEASE,
            "apiLevel" to Build.VERSION.SDK_INT.toString(),
            "buildId" to Build.ID,
            "buildType" to Build.TYPE,
            "fingerprint" to getBuildFingerprint()
        )
    }
}
