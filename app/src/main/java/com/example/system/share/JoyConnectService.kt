package com.example.system.share

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.xos20.launcher.MainActivity
import com.example.R
import com.example.XOSLauncherApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID

class JoyConnectService : Service() {

    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP) {
            stopServer()
            stopSelf()
            return START_NOT_STICKY
        }

        startServer()
        startForegroundNotification()
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val stopIntent = Intent(this, JoyConnectService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            201,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("navigate_to", "joy_connect")
        }
        val openPending = PendingIntent.getActivity(
            this,
            202,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, XOSLauncherApp.CHANNEL_JOY_CONNECT)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("Joy Connect Active")
            .setContentText("Ready for iPhone QR connection at ${_serverUrl.value}")
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop Sharing", stopPending)
            .setOngoing(true)
            .build()

        startForeground(NOTIFICATION_ID, notification)
    }

    private fun startServer() {
        serverJob?.cancel()
        serverJob = scope.launch {
            try {
                val port = 8848
                val token = UUID.randomUUID().toString().take(6).uppercase()
                _sessionToken.value = token

                val ip = getLocalIpAddress() ?: "192.168.1.100"
                val url = "http://$ip:$port/?token=$token"
                _serverUrl.value = url
                _isSharingActive.value = true

                val socket = ServerSocket(port)
                serverSocket = socket

                while (socket.isBound && !socket.isClosed) {
                    try {
                        val client = socket.accept()
                        handleClient(client, token)
                    } catch (_: Exception) {
                        break
                    }
                }
            } catch (e: Exception) {
                _isSharingActive.value = false
            }
        }
    }

    private fun handleClient(client: Socket, token: String) {
        scope.launch {
            try {
                val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                val writer = PrintWriter(client.getOutputStream())

                val requestLine = reader.readLine() ?: ""
                val isAuthed = requestLine.contains("token=$token")

                val html = if (isAuthed) {
                    """
                    <!DOCTYPE html>
                    <html>
                    <head>
                        <meta name="viewport" content="width=device-width, initial-scale=1">
                        <title>Joy Connect - XOS 2.0</title>
                        <style>
                            body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background: #0A0C12; color: #FFF; text-align: center; padding: 24px; }
                            .card { background: rgba(255,255,255,0.08); border: 1px solid rgba(255,255,255,0.2); border-radius: 20px; padding: 24px; margin: 20px auto; max-width: 400px; backdrop-filter: blur(20px); }
                            .btn { background: linear-gradient(135deg, #00D2FF, #0072FF); color: white; border: none; padding: 14px 28px; border-radius: 30px; font-size: 16px; font-weight: bold; cursor: pointer; text-decoration: none; display: inline-block; margin-top: 16px; }
                            h1 { color: #00E5FF; font-size: 24px; }
                        </style>
                    </head>
                    <body>
                        <div class="card">
                            <h1>✨ Joy Connect</h1>
                            <p>Connected to <b>XOS 2.0 Phone</b></p>
                            <p style="color:#AAA;">Session Token: $token</p>
                            <hr style="border-color: rgba(255,255,255,0.1); margin: 20px 0;">
                            <h3>Ready to Transfer</h3>
                            <p>Send and receive photos, videos, and files directly with your browser.</p>
                            <button class="btn" onclick="alert('Session connected securely!')">Select Photos to Send</button>
                        </div>
                    </body>
                    </html>
                    """.trimIndent()
                } else {
                    """
                    <html><body><h1>Invalid or Expired Joy Connect Token</h1></body></html>
                    """.trimIndent()
                }

                writer.println("HTTP/1.1 200 OK")
                writer.println("Content-Type: text/html; charset=utf-8")
                writer.println("Content-Length: ${html.toByteArray().size}")
                writer.println("Connection: close")
                writer.println()
                writer.println(html)
                writer.flush()
                client.close()
            } catch (_: Exception) {
                try { client.close() } catch (_: Exception) {}
            }
        }
    }

    private fun getLocalIpAddress(): String? {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val ipInt = wm.connectionInfo.ipAddress
        if (ipInt == 0) return null
        return String.format(
            "%d.%d.%d.%d",
            ipInt and 0xff,
            ipInt shr 8 and 0xff,
            ipInt shr 16 and 0xff,
            ipInt shr 24 and 0xff
        )
    }

    private fun stopServer() {
        try {
            serverSocket?.close()
            serverJob?.cancel()
        } catch (_: Exception) {}
        _isSharingActive.value = false
        _serverUrl.value = ""
        _sessionToken.value = ""
    }

    override fun onDestroy() {
        stopServer()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 8848
        const val ACTION_START = "com.example.joyconnect.START"
        const val ACTION_STOP = "com.example.joyconnect.STOP"

        private val _isSharingActive = MutableStateFlow(false)
        val isSharingActive: StateFlow<Boolean> = _isSharingActive.asStateFlow()

        private val _serverUrl = MutableStateFlow("")
        val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

        private val _sessionToken = MutableStateFlow("")
        val sessionToken: StateFlow<String> = _sessionToken.asStateFlow()
    }
}
