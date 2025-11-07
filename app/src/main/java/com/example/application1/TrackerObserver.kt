package com.example.application1

/**
 * 심박수 추적 이벤트를 구독하는 옵저버 인터페이스
 */
interface TrackerObserver {
    fun onHeartRateChanged(status: Int, heartRateValue: Int)
    fun notifyTrackerError(errorMessage: String)
}

/**
 * 심박수 추적 데이터를 발행하는 Subject
 * 옵저버 패턴 구현
 */
class TrackerDataSubject {
    private val observers = mutableListOf<TrackerObserver>()

    fun addObserver(observer: TrackerObserver) {
        if (!observers.contains(observer)) {
            observers.add(observer)
        }
    }

    fun removeObserver(observer: TrackerObserver) {
        observers.remove(observer)
    }

    fun notifyHeartRateTrackerObservers(status: Int, heartRateValue: Int) {
        for (observer in observers) {
            observer.onHeartRateChanged(status, heartRateValue)
        }
    }

    fun notifyError(errorMessage: String) {
        for (observer in observers) {
            observer.notifyTrackerError(errorMessage)
        }
    }
}

/**
 * Samsung Health Tracking Service 연결 상태를 관찰하는 인터페이스
 */
interface ConnectionObserver {
    fun onConnectionResult(isConnected: Boolean)
    fun onHeartRateAvailability(isAvailable: Boolean)
}
