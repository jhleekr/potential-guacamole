package com.example.application1

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.samsung.android.service.health.tracking.HealthTracker
import com.samsung.android.service.health.tracking.HealthTrackingService
import com.samsung.android.service.health.tracking.data.DataPoint
import com.samsung.android.service.health.tracking.data.HealthTrackerType
import com.samsung.android.service.health.tracking.data.ValueKey

/**
 * Samsung Health Tracking Service를 사용한 가속도 센서 관리 클래스
 * SensorManager 대신 Samsung Health SDK를 사용하여 Doze 모드 문제 해결
 */
class AccelerometerManager(
    private val healthTrackingService: HealthTrackingService?,
    private val onAccelerometerData: ((AccelerometerData) -> Unit)? = null
) {

    companion object {
        private const val TAG = "AccelerometerManager"
    }

    private var accelerometerTracker: HealthTracker? = null
    private var accelerometerHandler: Handler? = null
    private var isTracking = false

    /**
     * 가속도 센서 데이터 리스너
     */
    private val accelerometerListener = object : HealthTracker.TrackerEventListener {
        override fun onDataReceived(dataPoints: List<DataPoint>) {
            for (dataPoint in dataPoints) {
                updateAccelerometer(dataPoint)
            }
        }

        override fun onFlushCompleted() {
            Log.d(TAG, "Accelerometer flush completed")
        }

        override fun onError(trackerError: HealthTracker.TrackerError) {
            Log.e(TAG, "Accelerometer tracker error: $trackerError")
        }
    }

    /**
     * 가속도 센서 추적 가능 여부 확인
     */
    fun isAccelerometerAvailable(): Boolean {
        return try {
            if (healthTrackingService == null) {
                return false
            }

            val availableTrackers = healthTrackingService
                .trackingCapability
                .supportHealthTrackerTypes

            availableTrackers.contains(HealthTrackerType.ACCELEROMETER_CONTINUOUS)
        } catch (e: Exception) {
            Log.e(TAG, "Error checking accelerometer availability", e)
            false
        }
    }

    /**
     * 가속도 센서 추적 시작
     */
    fun startTracking() {
        try {
            if (healthTrackingService == null) {
                Log.e(TAG, "HealthTrackingService is null")
                return
            }

            if (isTracking) {
                Log.w(TAG, "Already tracking accelerometer")
                return
            }

            if (!isAccelerometerAvailable()) {
                Log.w(TAG, "Accelerometer not available on this device")
                return
            }

            // Handler를 Main 스레드에서 생성
            if (accelerometerHandler == null) {
                accelerometerHandler = Handler(Looper.getMainLooper())
            }

            // HealthTracker 생성
            accelerometerTracker = healthTrackingService.getHealthTracker(
                HealthTrackerType.ACCELEROMETER
            )

            if (accelerometerTracker == null) {
                Log.e(TAG, "Failed to create accelerometer tracker")
                return
            }

            // Main 스레드에서 리스너 설정
            accelerometerHandler?.post {
                try {
                    accelerometerTracker?.setEventListener(accelerometerListener)
                    isTracking = true
                    Log.d(TAG, "Accelerometer tracking started")
                } catch (e: Exception) {
                    Log.e(TAG, "Error setting accelerometer event listener", e)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error starting accelerometer tracking", e)
        }
    }

    /**
     * 가속도 센서 추적 중지
     */
    fun stopTracking() {
        try {
            if (accelerometerTracker != null) {
                accelerometerTracker?.unsetEventListener()
            }

            accelerometerHandler?.removeCallbacksAndMessages(null)
            isTracking = false
            Log.d(TAG, "Accelerometer tracking stopped")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping accelerometer tracking", e)
        }
    }

    /**
     * 가속도 센서 데이터 업데이트
     * DataPoint에서 X, Y, Z 값과 타임스탐프 추출
     */
    private fun updateAccelerometer(dataPoint: DataPoint) {
        try {
            // X, Y, Z 값 추출
            val x = dataPoint.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_X)
            val y = dataPoint.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_Y)
            val z = dataPoint.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_Z)

            // 타임스탐프 추출
            val timestamp = dataPoint.timestamp

            val accelerometerData = AccelerometerData(
                x = x,
                y = y,
                z = z,
                timestamp = timestamp
            )

            // 콜백으로 데이터 전달
            onAccelerometerData?.invoke(accelerometerData)
        } catch (e: Exception) {
            Log.e(TAG, "Error updating accelerometer", e)
        }
    }

    /**
     * 추적 상태 확인
     */
    fun isTracking(): Boolean = isTracking
}

/**
 * 가속도 센서 데이터 모델
 * X, Y, Z축의 가속도 값을 포함 (단위: m/s²)
 */
data class AccelerometerData(
    val x: Int,       // X축 가속도
    val y: Int,       // Y축 가속도
    val z: Int,       // Z축 가속도
    val timestamp: Long  // 센서 측정 시간 (밀리초)
)