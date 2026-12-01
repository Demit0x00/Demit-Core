package com.demitcore.remote

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.content.pm.PackageManager
import android.Manifest
import android.graphics.Color
import android.widget.*
import okhttp3.*
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.UUID

class MainActivity : Activity() {
    private val client = OkHttpClient.Builder().readTimeout(0, TimeUnit.MILLISECONDS).build()
    private var socket: WebSocket? = null
    private lateinit var log: TextView
    private lateinit var url: EditText
    private lateinit var token: EditText
    private lateinit var deviceId: EditText
    private lateinit var code: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32,32,32,32); setBackgroundColor(Color.rgb(13,18,30)) }
        fun field(hint: String, secret: Boolean = false): EditText = EditText(this).apply { this.hint = hint; setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY); if(secret) inputType= android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD }
        url = field("Relay wss://host")
        token = field("Owner token (controller)", true)
        deviceId = field("Device ID").apply { setText("android-" + UUID.randomUUID().toString().take(8)) }
        code = field("Pair code from Target")
        status = TextView(this).apply { text="DISCONNECTED"; setTextColor(Color.CYAN); textSize=18f }
        log = TextView(this).apply { setTextColor(Color.WHITE); text="Consent-based Android phone support\n"; textSize=14f }
        fun button(label: String, action: () -> Unit) = Button(this).apply { text=label; setOnClickListener { action() } }
        root.addView(TextView(this).apply { text="DEMIT CORE REMOTE"; setTextColor(Color.CYAN); textSize=24f })
        root.addView(status); root.addView(url); root.addView(token); root.addView(deviceId); root.addView(code)
        root.addView(button("Connect as Controller", ::connectController))
        root.addView(button("Connect as Target (request pairing code)", ::connectTarget))
        root.addView(button("Pair Target using code", ::pairTarget))
        root.addView(button("Refresh device list", ::listDevices))
        root.addView(button("PING selected device", { command("PING") }))
        root.addView(button("STATUS selected device", { command("STATUS") }))
        root.addView(button("RING selected device", { command("RING") }))
        root.addView(button("Disconnect", { socket?.close(1000,"user"); socket=null; stopTargetNotice(); status.text="DISCONNECTED" }))
        root.addView(TextView(this).apply { text="Activity log"; setTextColor(Color.CYAN); textSize=16f })
        root.addView(log, LinearLayout.LayoutParams(-1, 240))
        val scroll = ScrollView(this); scroll.addView(root)
        setContentView(scroll)
    }
    private fun say(s: String) { runOnUiThread { log.append("$s\n") } }
    private fun connectController() {
        val ws = connectSocket()
        ws?.let { socket=it; it.send(JSONObject().put("type","OWNER_AUTH").put("token",token.text.toString()).toString()) }
    }
    private fun connectTarget() {
        startTargetNoticeIfAllowed()
        val ws = connectSocket()
        ws?.let { socket=it; it.send(JSONObject().put("type","DEVICE_PAIR_REQUEST").toString()) }
    }
    private fun startTargetNoticeIfAllowed() {
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 501)
        }
        val intent = Intent(this, TargetSessionService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
    }
    private fun stopTargetNotice() { stopService(Intent(this, TargetSessionService::class.java)) }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 501 && (grantResults.isEmpty() || grantResults[0] != PackageManager.PERMISSION_GRANTED)) say("Notification permission denied. Target session notice may be hidden by Android.")
    }
    private fun connectSocket(): WebSocket? {
        val endpoint=url.text.toString().trim()
        if (!endpoint.startsWith("wss://")) { say("Use secure wss:// relay."); return null }
        return client.newWebSocket(Request.Builder().url(endpoint).build(), object: WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) { runOnUiThread { status.text="CONNECTED" }; say("Socket connected") }
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val msg=JSONObject(text); when(msg.optString("type")) {
                        "PAIR_CODE" -> { code.setText(msg.optString("code")); say("Pair code received; expires in " + msg.optInt("expiresIn") + " seconds.") }
                        "PAIRED" -> { val pairedId=msg.optString("deviceId"); deviceId.setText(pairedId); webSocket.send(JSONObject().put("type","DEVICE_READY").toString()); say("Paired and online: " + pairedId + ". Keep the target app visible.") }
                        "AUTH_OK" -> say("Controller authenticated.")
                        "PAIR_SUCCESS" -> say("Pairing completed: " + msg.optString("deviceId"))
                        "DEVICES" -> say("Devices: " + msg.optJSONArray("devices"))
                        "DEVICE_ONLINE" -> say("Device online: " + msg.optString("deviceId"))
                        "DEVICE_OFFLINE" -> say("Device offline: " + msg.optString("deviceId"))
                        "COMMAND_RESULT" -> say("Result [" + msg.optString("deviceId") + "]: " + msg.optString("result"))
                        "ERROR" -> say("Relay error: " + msg.optString("message"))
                        "COMMAND" -> { val cmd=msg.optString("command"); val result=when(cmd) { "PING" -> "PONG"; "STATUS" -> "APP_ACTIVE"; "RING" -> "RING_REQUEST_RECEIVED"; else -> "REJECTED" }; webSocket.send(JSONObject().put("type","COMMAND_RESULT").put("commandId",msg.optString("commandId")).put("result",result).toString()); say("Allowlisted command received: " + cmd) }
                        else -> say(text)
                    }
                } catch(e:Exception) { say("Message parse error") }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { runOnUiThread { status.text="CONNECTION ERROR" }; say("Connection failed: " + (t.message ?: "network error")) }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { runOnUiThread { status.text="DISCONNECTED" }; say("Closed") }
        })
    }
    private fun pairTarget() {
        val id=deviceId.text.toString().trim()
        val c=code.text.toString().trim()
        if(id.isBlank()||c.length!=6) { say("Enter device ID and 6-digit pair code."); return }
        socket?.send(JSONObject().put("type","PAIR_DEVICE").put("deviceId",id).put("code",c).toString()) ?: say("Connect controller first.")
    }
    private fun listDevices() { socket?.send(JSONObject().put("type","LIST_DEVICES").toString()) ?: say("Connect first.") }
    private fun command(cmd:String) {
        val id=deviceId.text.toString().trim()
        if(id.isBlank()) { say("Enter a device ID first."); return }
        socket?.send(JSONObject().put("type","COMMAND").put("deviceId",id).put("command",cmd).put("commandId",cmd.lowercase()+"-"+System.currentTimeMillis()).toString()) ?: say("Connect controller first.")
    }
    override fun onDestroy() { socket?.close(1000,"activity destroyed"); stopTargetNotice(); client.dispatcher.executorService.shutdown(); super.onDestroy() }
}
