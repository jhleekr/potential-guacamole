package com.example.application1

import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.heartratewatch.DeviceIdentifier.generateComprehensiveDeviceId
import com.example.heartratewatch.HttpServerClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

class HeartRateService : Service() {

    companion object {
        private const val TAG = "HeartRateService"
        private const val CHANNEL_ID = "heart_rate_channel"
        private const val NOTIFICATION_ID = 1

        // 데이터 전송 조건
        private const val BUFFER_SIZE = 50          // 50개 데이터 모으면 전송
        private const val MAX_WAIT_TIME_MS = 60000L // 30초마다 강제 전송
        private const val MIN_CHECK_INTERVAL_MS = 5000L  // 5초마다 체크
    }

    private val job = Job()
    private val scope = CoroutineScope(Dispatchers.Default + job)
    private lateinit var heartRateManager: HeartRateManager
    private var accelerometerManager: AccelerometerManager? = null
    private lateinit var httpClient: HttpServerClient

    private val heartRateBuffer = mutableListOf<HeartRateData>()
    private val accelerometerBuffer = mutableListOf<AccelerometerData>()

    private var wakeLock: PowerManager.WakeLock? = null
    private val isSendingData = AtomicBoolean(false)
    private var lastSendTime = System.currentTimeMillis()
    private lateinit var devId: String

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "HeartRateService onCreate")

        acquireWakeLock()

        // HttpServerClient 초기화
        httpClient = HttpServerClient("https://hr.bfy.kr/")

        devId = generateComprehensiveDeviceId(this)

        val onConnectionResult: (Boolean) -> Unit = { isConnected ->
            if (isConnected) {
                Log.d(TAG, "Successfully connected to Samsung Health Tracking Service")
                heartRateManager.startTracking()
                accelerometerManager?.startTracking()
            } else {
                Log.w(TAG, "Failed to connect to Samsung Health Tracking Service")
            }
        }

        val onError: (String) -> Unit = { errorMsg ->
            Log.e(TAG, "HeartRateManager error: $errorMsg")
        }

        heartRateManager = HeartRateManager(
            context = this,
            onConnectionResult = onConnectionResult,
            onError = onError,
            onHeartRateData = { heartRateData ->
                addHeartRateData(heartRateData)
            }
        )

        heartRateManager.connect()

        val healthService = heartRateManager.getHealthTrackingServiceInstance()
        if (healthService != null) {
            accelerometerManager = AccelerometerManager(
                healthTrackingService = healthService,
                onAccelerometerData = { accelerometerData ->
                    addAccelerometerData(accelerometerData)
                }
            )
            Log.d(TAG, "Accelerometer manager initialized with Samsung Health SDK")
        } else {
            Log.e(TAG, "Failed to get HealthTrackingService instance")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand called")

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())

        // 백그라운드 모니터링 루프
        scope.launch {
            Log.d(TAG, "Starting monitoring loop...")
            while (job.isActive) {
                try {
                    val currentTime = System.currentTimeMillis()
                    val timeSinceLastSend = currentTime - lastSendTime

                    synchronized(heartRateBuffer) {
                        synchronized(accelerometerBuffer) {
                            Log.d(
                                TAG,
                                "Buffer check - HR: ${heartRateBuffer.size}, Accel: ${accelerometerBuffer.size}, " +
                                        "Time since last send: ${timeSinceLastSend}ms"
                            )
                        }
                    }

                    // 전송 조건 체크
                    val shouldSend = synchronized(heartRateBuffer) {
                        synchronized(accelerometerBuffer) {
                            when {
                                /**
                                // 조건 1: 심박수 데이터가 50개 이상
                                heartRateBuffer.size >= BUFFER_SIZE -> {
                                    Log.d(
                                        TAG,
                                        "Condition 1 met: Buffer size ${heartRateBuffer.size} >= $BUFFER_SIZE"
                                    )
                                    true
                                }
                                // 조건 2: 가속도 데이터가 많이 쌓임
                                accelerometerBuffer.size >= BUFFER_SIZE * 15 -> {
                                    Log.d(
                                        TAG,
                                        "Condition 2 met: Accelerometer buffer size ${accelerometerBuffer.size}"
                                    )
                                    true
                                }
                                */
                                // 조건 3: 30초 이상 경과하고 데이터가 있음
                                timeSinceLastSend >= MAX_WAIT_TIME_MS &&
                                        (heartRateBuffer.isNotEmpty() || accelerometerBuffer.isNotEmpty()) -> {
                                    Log.d(
                                        TAG,
                                        "Condition 3 met: Time elapsed ${timeSinceLastSend}ms >= $MAX_WAIT_TIME_MS"
                                    )
                                    true
                                }
                                else -> false
                            }
                        }
                    }

                    // 전송 실행
                    if (shouldSend && !isSendingData.get()) {
                        Log.d(TAG, "Calling sendToServer()...")
                        sendToServer()
                        lastSendTime = currentTime
                    }

                    // 5초 대기
                    delay(MIN_CHECK_INTERVAL_MS)
                } catch (e: Exception) {
                    Log.e(TAG, "Error in monitoring loop", e)
                }
            }
            Log.d(TAG, "Monitoring loop ended")
        }

        return START_STICKY
    }

    /**
     * 심박수 데이터를 버퍼에 추가
     */
    fun addHeartRateData(heartRateData: HeartRateData) {
        synchronized(heartRateBuffer) {
            //if (heartRateBuffer.size < 50000) {
                heartRateBuffer.add(heartRateData)
                //Log.d(TAG, "Heart rate added. Buffer size: ${heartRateBuffer.size}")
            //}
        }
    }

    /**
     * 가속도 센서 데이터를 버퍼에 추가
     */
    fun addAccelerometerData(accelerometerData: AccelerometerData) {
        synchronized(accelerometerBuffer) {
            //if (accelerometerBuffer.size < 50000) {
                accelerometerBuffer.add(accelerometerData)
                //Log.d(TAG, "Accelerometer data added. Buffer size: ${accelerometerBuffer.size}")
            //}
        }
    }

    /**
     * 서버로 실시간 데이터 전송
     * sendToServer()는 onStartCommand의 모니터링 루프에서 5초마다 체크되어
     * 다음 조건을 만족할 때 호출됨:
     * 1. 심박수 데이터가 50개 이상
     * 2. 가속도 데이터가 100개 이상
     * 3. 30초 이상 경과하고 데이터가 있음
     */
    private fun sendToServer() {
        // 중복 전송 방지
        if (isSendingData.getAndSet(true)) {
            Log.d(TAG, "Already sending data, skipping...")
            return
        }

        synchronized(heartRateBuffer) {
            synchronized(accelerometerBuffer) {
                if (heartRateBuffer.isEmpty() && accelerometerBuffer.isEmpty()) {
                    Log.d(TAG, "No data to send")
                    isSendingData.set(false)
                    return
                }

                val heartRateData = heartRateBuffer.toList()
                val accelData = accelerometerBuffer.toList()
                heartRateBuffer.clear()
                accelerometerBuffer.clear()

                Log.d(TAG, "===== BEGIN TRANSACTION =====")
                Log.d(TAG, "Heart rate records: ${heartRateData.size}")
                Log.d(TAG, "Accelerometer records: ${accelData.size}")

                // JSON 데이터 생성
                val requestJson = JSONObject().apply {
                    put("watchId", devId)
                    put("timestamp", System.currentTimeMillis())
                    put("hrsize", heartRateData.size)
                    put("acsize", accelData.size)

                    // 심박수 데이터 배열
                    val heartRateArray = JSONArray()
                    for (data in heartRateData) {
                        val obj = JSONObject()
                        obj.put("b", data.bpm)
                        obj.put("s", data.status)
                        obj.put("t", data.timestamp)
                        heartRateArray.put(obj)
                    }
                    put("heartRateData", heartRateArray)

                    // 가속도 데이터 배열
                    val accelArray = JSONArray()
                    for (data in accelData) {
                        val obj = JSONObject()
                        obj.put("x", data.x)
                        obj.put("y", data.y)
                        obj.put("z", data.z)
                        obj.put("t", data.timestamp)
                        accelArray.put(obj)
                    }
                    put("accelerometerData", accelArray)
                }

                // 비동기로 서버에 전송
                scope.launch {
                    try {
                        val response = httpClient.postJson(
                            "/api/sensor-data",
                            requestJson
                        )

                        if (response != null) {
                            Log.d(TAG, "✓ Data sent successfully")
                        } else {
                            Log.e(TAG, "✗ Failed to send data - response null")
                            // 재전송을 위해 데이터 다시 버퍼에 추가
                            synchronized(heartRateBuffer) {
                                heartRateBuffer.addAll(heartRateData)
                                accelerometerBuffer.addAll(accelData)
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "✗ Error sending data: ${e.message}", e)
                        // 재전송을 위해 데이터 다시 버퍼에 추가
                        synchronized(heartRateBuffer) {
                            heartRateBuffer.addAll(heartRateData)
                            accelerometerBuffer.addAll(accelData)
                        }
                    } finally {
                        isSendingData.set(false)
                        Log.d(TAG, "===== END OF TRANSACTION =====")
                    }
                }
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Heart Rate Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitoring heart rate in background"
                setShowBadge(false)
            }

            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val intent = Intent(this, com.example.application1.presentation.MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Heart Rate Monitor")
            .setContentText("Monitoring in background...")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun acquireWakeLock() {
        try {
            val powerManager = getSystemService(POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "heartrateapp::HeartRateService"
            ).apply {
                acquire()
            }
            Log.d(TAG, "WakeLock acquired")
        } catch (e: Exception) {
            Log.e(TAG, "Error acquiring WakeLock", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        job.cancel()
        heartRateManager.stopTracking()
        heartRateManager.disconnect()
        accelerometerManager?.stopTracking()

        try {
            wakeLock?.let {
                if (it.isHeld) {
                    it.release()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing WakeLock", e)
        }

        Log.d(TAG, "HeartRateService destroyed")
    }

    override fun onBind(intent: Intent?): IBinder? = null
}