package com.jeizi.youprem

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.jeizi.youprem.core.design.YouPremTheme
import com.jeizi.youprem.core.navigation.YouPremNavHost
import com.jeizi.youprem.player.pip.PipHostController

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PipHostController.attach(this)
        enableEdgeToEdge()

        val repository = (application as YouPremApplication).extractorRepository

        setContent {
            val inPip by PipHostController.isInPipMode.collectAsState()
            YouPremTheme {
                YouPremNavHost(
                    repository = repository,
                    isInPipMode = inPip,
                    onUpdatePipState = PipHostController::updatePipHostState,
                    onRequestEnterPip = PipHostController::requestEnterPip
                )
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        PipHostController.onUserLeaveHint(this)
    }

    override fun onResume() {
        super.onResume()
        PipHostController.onResume(this)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PipHostController.onPictureInPictureModeChanged(this, isInPictureInPictureMode)
    }

    override fun onDestroy() {
        PipHostController.detach(this)
        super.onDestroy()
    }
}
