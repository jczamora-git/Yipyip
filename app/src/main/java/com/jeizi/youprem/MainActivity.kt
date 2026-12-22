package com.jeizi.youprem

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jeizi.youprem.core.design.YouPremTheme
import com.jeizi.youprem.core.navigation.YouPremNavHost

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = (application as YouPremApplication).extractorRepository

        setContent {
            YouPremTheme {
                YouPremNavHost(repository = repository)
            }
        }
    }
}
