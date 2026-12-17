package com.vivi.browser.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

object ViviRadius {
    val sm = 8.dp
    val md = 16.dp
    val pill = 50.dp

    val card = RoundedCornerShape(md)
    val sheet = RoundedCornerShape(topStart = md, topEnd = md)
    val chip = RoundedCornerShape(sm)
}