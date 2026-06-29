package com.volumemixer.model

import android.graphics.drawable.Drawable

data class ActiveApp(
    val uid: Int,
    val packageName: String,
    val appName: String,
    val icon: Drawable?,
    var volumePercent: Int = 80,   // 0–100 display value
    var isMuted: Boolean = false,
    var streamType: Int = -1       // AudioManager stream type
)
