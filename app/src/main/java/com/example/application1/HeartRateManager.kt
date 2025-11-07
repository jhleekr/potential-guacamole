package com.example.application1

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.samsung.android.service.health.tracking.ConnectionListener
import com.samsung.android.service.health.tracking.HealthTracker
import com.samsung.android.service.health.tracking.HealthTrackingService
import com.samsung.android.service.health.tracking.HealthTrackerException
import com.samsung.android.service.health.tracking.data.DataPoint
import com.samsung.android.service.health.tracking.data.HealthTrackerType
import com.samsung.android.service.health.tracking.data.ValueKey

/**
 * Samsung Health Tracking Service를 사용한 심박수 관리 클래스 (최적화 버전)
 * - 불필요한 Flow 제거 (콜백 사용)
 * - Activity import 제거
 * - 불필요한 로깅 제거
 * - 중복 코드 최소화
 */
class HeartRateManager(
    private val context: Context,
    private val onConnectionResult: (Boolean) -> Unit,
    private val onError: (String) -> Unit,
    private val onHeartRateData: ((HeartRateData) -> Unit)? = null
) {

    companion object {
        private const val TAG = "HeartRateManager"
    }

    private var healthTrackingService: HealthTrackingService? = null
    private var heartRateTracker: HealthTracker? = null
    private var heartRateHandler: Handler? = null
    private var isConnected = false
    private var isTracking = false

    /**
     * 심박수 데이터 리스너
     */
    private val heartRateListener = object : HealthTracker.TrackerEventListener {
        override fun onDataReceived(dataPoints: List<DataPoint>) {
            for (dataPoint in dataPoints) {
                try {
                    val heartRate = dataPoint.getValue(ValueKey.HeartRateSet.HEART_RATE)
                    val status = dataPoint.getValue(ValueKey.HeartRateSet.HEART_RATE_STATUS)
                    val timestamp = dataPoint.timestamp

                    onHeartRateData?.invoke(HeartRateData(heartRate, status, timestamp))
                } catch (e: Exception) {
                    Log.e(TAG, "Error processing heart rate data", e)
                }
            }
        }

        override fun onFlushCompleted() {
            Log.d(TAG, "Flush completed")
        }

        override fun onError(trackerError: HealthTracker.TrackerError) {
            val errorMsg = when (trackerError) {
                HealthTracker.TrackerError.PERMISSION_ERROR -> 
                    "Permission error - heart rate permission not granted"
                HealthTracker.TrackerError.SDK_POLICY_ERROR -> 
                    "SDK policy error"
            }
            Log.e(TAG, errorMsg)
            onError(errorMsg)
        }
    }

    /**
     * Samsung Health Tracking Service 연결 리스너
     */
    private val connectionListener = object : ConnectionListener {
        override fun onConnectionSuccess() {
            Log.d(TAG, "Connected to HealthTrackingService")
            isConnected = true
            
            if (isHeartRateAvailable()) {
                Log.d(TAG, "Heart rate tracking available")
            } else {
                onError("Heart rate tracking not available")
            }
            
            onConnectionResult(true)
        }

        override fun onConnectionEnded() {
            Log.d(TAG, "Disconnected from HealthTrackingService")
            isConnected = false
        }

        override fun onConnectionFailed(exception: HealthTrackerException) {
            Log.e(TAG, "Connection failed: ${exception.message}")
            onConnectionResult(false)
            onError(exception.message ?: "Unknown connection error")
        }
    }

    /**
     * HealthTrackingService 연결
     */
    fun connect() {
        if (isConnected) {
            Log.d(TAG, "Already connected")
            return
        }

        try {
            heartRateHandler = Handler(Looper.getMainLooper())
            healthTrackingService = HealthTrackingService(connectionListener, context)
            healthTrackingService?.connectService()
            Log.d(TAG, "Connecting to HealthTrackingService...")
        } catch (e: Exception) {
            Log.e(TAG, "Error connecting to HealthTrackingService", e)
            onError("Connection error: ${e.message}")
        }
    }

    /**
     * 심박수 추적 시작
     */
    fun startTracking() {
        if (!isConnected) {
            onError("Not connected to HealthTrackingService")
            return
        }

        if (isTracking) {
            Log.w(TAG, "Already tracking heart rate")
            return
        }

        if (!isHeartRateAvailable()) {
            onError("Heart rate tracking not available")
            return
        }

        try {
            heartRateTracker = healthTrackingService?.getHealthTracker(
                HealthTrackerType.HEART_RATE_CONTINUOUS
            )

            if (heartRateTracker == null) {
                onError("Failed to create heart rate tracker")
                return
            }

            heartRateHandler?.post {
                try {
                    heartRateTracker?.setEventListener(heartRateListener)
                    isTracking = true
                    Log.d(TAG, "Heart rate tracking started")
                } catch (e: Exception) {
                    Log.e(TAG, "Error setting event listener", e)
                    onError("Error starting tracking: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error starting tracking", e)
            onError("Error starting tracking: ${e.message}")
        }
    }

    /**
     * 심박수 추적 중지
     */
    fun stopTracking() {
        if (!isTracking) return

        try {
            heartRateTracker?.unsetEventListener()
            heartRateHandler?.removeCallbacksAndMessages(null)
            isTracking = false
            Log.d(TAG, "Heart rate tracking stopped")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping tracking", e)
        }
    }

    /**
     * 연결 해제
     */
    fun disconnect() {
        try {
            stopTracking()
            healthTrackingService?.disconnectService()
            isConnected = false
            Log.d(TAG, "Disconnected from HealthTrackingService")
        } catch (e: Exception) {
            Log.e(TAG, "Error disconnecting", e)
        }
    }

    /**
     * 심박수 추적 가능 여부 확인
     */
    private fun isHeartRateAvailable(): Boolean {
        return try {
            healthTrackingService?.trackingCapability?.supportHealthTrackerTypes
                ?.contains(HealthTrackerType.HEART_RATE_CONTINUOUS) ?: false
        } catch (e: Exception) {
            Log.e(TAG, "Error checking availability", e)
            false
        }
    }

    /**
     * HealthTrackingService 인스턴스 반환 (AccelerometerManager용)
     */
    fun getHealthTrackingServiceInstance(): HealthTrackingService? = healthTrackingService

    /**
     * 연결 상태 확인
     */
    fun isHealthConnected(): Boolean = isConnected
}

/**
 * 심박수 데이터 모델
 */
data class HeartRateData(
    val bpm: Int,
    val status: Int,
    val timestamp: Long
)
