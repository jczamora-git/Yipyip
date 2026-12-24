package com.jeizi.youprem.core.design

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.jeizi.youprem.R

/**
 * Official scalable, dynamically tintable Yipyip vector logo.
 * Uses [R.drawable.ic_yipyip] generated from the master SVG path.
 */
@Composable
fun YipyipLogo(
    modifier: Modifier = Modifier,
    color: Color = PlayerLavender,
    contentDescription: String? = null
) {
    Icon(
        painter = painterResource(id = R.drawable.ic_yipyip),
        contentDescription = contentDescription,
        tint = color,
        modifier = modifier
    )
}
