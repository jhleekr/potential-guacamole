package com.example.heartratewatch

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * HttpURLConnection을 사용한 서버 통신 클래스
 * Retrofit 없이 순수 Java 표준 라이브러리만 사용
 */
class HttpServerClient(
    private val baseUrl: String  // 예: "http://192.168.1.100:8000"
) {

    companion object {
        private const val TAG = "HttpServerClient"
        private const val CONNECT_TIMEOUT = 10000  // 10초
        private const val READ_TIMEOUT = 10000     // 10초
    }

    /**
     * POST 요청으로 JSON 데이터 전송
     * @param endpoint 엔드포인트 (예: "/api/heart-rate/data")
     * @param jsonData 전송할 JSON 데이터
     * @return 서버 응답 (성공하면 response body, 실패하면 null)
     */
    suspend fun postJson(
        endpoint: String,
        jsonData: JSONObject
    ): String? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        return@withContext try {
            val url = URL("$baseUrl$endpoint")
            connection = url.openConnection() as HttpURLConnection

            // 요청 설정
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "application/json")
            connection.connectTimeout = CONNECT_TIMEOUT
            connection.readTimeout = READ_TIMEOUT
            connection.doOutput = true  // POST 데이터 전송
            connection.doInput = true   // 응답 수신

            // JSON 데이터 전송
            val jsonString = jsonData.toString()
            Log.d(TAG, "Sending POST request to: $url")
            //Log.d(TAG, "Request body: $jsonString")

            connection.outputStream.use { outputStream ->
                BufferedWriter(OutputStreamWriter(outputStream, "UTF-8")).use { writer ->
                    writer.write(jsonString)
                    writer.flush()
                }
            }

            // 응답 처리
            val responseCode = connection.responseCode
            //Log.d(TAG, "Response code: $responseCode")

            if (responseCode == HttpURLConnection.HTTP_OK || responseCode == HttpURLConnection.HTTP_CREATED) {
                val response = connection.inputStream.use { inputStream ->
                    InputStreamReader(inputStream, "UTF-8").use { reader ->
                        reader.readText()
                    }
                }
                //Log.d(TAG, "Response: $response")
                response
            } else {
                val errorResponse = connection.errorStream?.use { errorStream ->
                    InputStreamReader(errorStream, "UTF-8").use { reader ->
                        reader.readText()
                    }
                } ?: "Unknown error"
                Log.e(TAG, "HTTP Error $responseCode: $errorResponse")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error sending POST request", e)
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * POST 요청으로 JSON 배열 데이터 전송
     */
    suspend fun postJsonArray(
        endpoint: String,
        jsonArray: JSONArray
    ): String? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        return@withContext try {
            val url = URL("$baseUrl$endpoint")
            connection = url.openConnection() as HttpURLConnection

            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "application/json")
            connection.connectTimeout = CONNECT_TIMEOUT
            connection.readTimeout = READ_TIMEOUT
            connection.doOutput = true
            connection.doInput = true

            val jsonString = jsonArray.toString()
            Log.d(TAG, "Sending POST array request to: $url")
            Log.d(TAG, "Array size: ${jsonArray.length()}")

            connection.outputStream.use { outputStream ->
                BufferedWriter(OutputStreamWriter(outputStream, "UTF-8")).use { writer ->
                    writer.write(jsonString)
                    writer.flush()
                }
            }

            val responseCode = connection.responseCode
            Log.d(TAG, "Response code: $responseCode")

            if (responseCode == HttpURLConnection.HTTP_OK || responseCode == HttpURLConnection.HTTP_CREATED) {
                val response = connection.inputStream.use { inputStream ->
                    InputStreamReader(inputStream, "UTF-8").use { reader ->
                        reader.readText()
                    }
                }
                Log.d(TAG, "Response: $response")
                response
            } else {
                val errorResponse = connection.errorStream?.use { errorStream ->
                    InputStreamReader(errorStream, "UTF-8").use { reader ->
                        reader.readText()
                    }
                } ?: "Unknown error"
                Log.e(TAG, "HTTP Error $responseCode: $errorResponse")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error sending POST array request", e)
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * GET 요청
     */
    suspend fun get(endpoint: String): String? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        return@withContext try {
            val url = URL("$baseUrl$endpoint")
            connection = url.openConnection() as HttpURLConnection

            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/json")
            connection.connectTimeout = CONNECT_TIMEOUT
            connection.readTimeout = READ_TIMEOUT

            Log.d(TAG, "Sending GET request to: $url")

            val responseCode = connection.responseCode
            Log.d(TAG, "Response code: $responseCode")

            if (responseCode == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.use { inputStream ->
                    InputStreamReader(inputStream, "UTF-8").use { reader ->
                        reader.readText()
                    }
                }
                Log.d(TAG, "Response: $response")
                response
            } else {
                Log.e(TAG, "HTTP Error $responseCode")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error sending GET request", e)
            null
        } finally {
            connection?.disconnect()
        }
    }
}
