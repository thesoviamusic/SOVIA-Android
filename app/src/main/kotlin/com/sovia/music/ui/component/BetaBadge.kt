// the little outlined tag that marks something still settling: modules, lyrics share, which channel a build is

package com.sovia.music.ui.component

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovia.music.R

/** [label] in a thin pill of [color], a yellow "BETA" unless told otherwise */
@Composable
fun BetaBadge(
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.modules_beta),
    color: Color = BetaYellow,
) {
    val resolvedColor = color.takeUnless { it == Color.Unspecified } ?: BetaYellow
    Text(
        label,
        color = resolvedColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        fontSize = 11.sp,
        fontFamily = FontFamily.Monospace,
        letterSpacing = 1.sp,
        modifier = modifier
             .border(1.dp, resolvedColor.copy(alpha = 0.8f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 3.dp),
    )
}

private val BetaYellow = Color(0xFFF5E27A)
