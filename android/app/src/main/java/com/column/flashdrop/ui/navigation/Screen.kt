package com.column.flashdrop.ui.navigation

object Screen {
    const val SPLASH = "splash"
    const val ONBOARDING_REACH = "onboarding_reach"
    const val ONBOARDING_PRIVACY = "onboarding_privacy"
    const val ONBOARDING_SPEED = "onboarding_speed"
    const val PERMISSIONS = "permissions"
    const val HOME = "home"
    const val PICKER = "picker"
    const val RADAR = "radar"
    const val QR_CONNECT = "qr_connect"
    const val CONNECTION_REQUEST = "connection_request?name={name}&type={type}"
    const val TRANSFER = "transfer?ws={ws}&peer={peer}"
    const val TRANSFER_SIMPLE = "transfer"
    fun connectionRequestRoute(deviceName: String, connectionType: String) =
        "connection_request?name=${java.net.URLEncoder.encode(deviceName, "UTF-8")}&type=${java.net.URLEncoder.encode(connectionType, "UTF-8")}"
    fun transferRoute(wsUrl: String = "", peerName: String = "") =
        "transfer?ws=${java.net.URLEncoder.encode(wsUrl, "UTF-8")}&peer=${java.net.URLEncoder.encode(peerName, "UTF-8")}"
    const val DONE = "done"
    const val RECEIVE_STANDBY = "receive_standby"
    const val INCOMING_REQUEST = "incoming_request"
    const val FILE_PREVIEW = "file_preview"
    const val TOOLBOX = "toolbox"
    const val COMPRESS = "compress"
    const val UNZIP_PREVIEW = "unzip_preview"
    const val HISTORY = "history"
    const val HISTORY_DETAIL = "history_detail/{sessionId}"
    const val SETTINGS = "settings"
    const val ELDER_MODE = "elder_mode"
    const val EMPTY_NO_DEVICES = "empty_no_devices"
    const val EMPTY_HISTORY = "empty_history"
    const val ERROR_OFFLINE = "error_offline"
    const val ERROR_PERMISSION = "error_permission"
    const val ERROR_INTERRUPTED = "error_interrupted"
}

enum class MainTab(val label: String, val icon: String) {
    Home("Home", "⌂"),
    Send("Send", "↗"),
    Log("Log", "☰"),
    Me("Me", "●"),
}
