package com.vmapps.downloader

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity

class QuickShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sharedText = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
        val launch = Intent(this, MainActivity::class.java).apply {
            action = MainActivity.ACTION_SHARED_LINK
            putExtra(MainActivity.EXTRA_SHARED_URL, sharedText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(launch)
        finish()
    }
}
