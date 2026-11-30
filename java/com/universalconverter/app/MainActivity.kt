package com.universalconverter.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.universalconverter.app.core.ui.ConverterTheme
import com.universalconverter.app.hub.ConverterHubScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            // Fresh start: forget working copies and unsaved results from the last run.
            com.universalconverter.app.core.io.ResultStore.purge(applicationContext)
            com.universalconverter.app.core.io.SessionFiles.clear(applicationContext)
            com.universalconverter.app.core.io.Session.workspace = null
        }
        setContent {
            ConverterTheme {
                ConverterHubScreen()
            }
        }
    }
}
