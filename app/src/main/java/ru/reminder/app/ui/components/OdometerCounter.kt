package ru.reminder.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

/**
 * Mechanical odometer-style rolling counter that animates each digit vertically
 * (rolling upward on increment, downward on decrement) with clean slot clipping.
 */
@Composable
fun OdometerCounter(
    count: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    var previousCount by remember { mutableIntStateOf(count) }
    val increasing = count >= previousCount

    SideEffect {
        previousCount = count
    }

    val digits = count.toString()

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        digits.forEachIndexed { index, digitChar ->
            AnimatedContent(
                targetState = digitChar,
                transitionSpec = {
                    val animDuration = 340
                    val enter = if (increasing) {
                        slideInVertically(
                            animationSpec = tween(animDuration, easing = FastOutSlowInEasing)
                        ) { fullHeight -> fullHeight } + fadeIn(tween(animDuration / 2))
                    } else {
                        slideInVertically(
                            animationSpec = tween(animDuration, easing = FastOutSlowInEasing)
                        ) { fullHeight -> -fullHeight } + fadeIn(tween(animDuration / 2))
                    }
                    val exit = if (increasing) {
                        slideOutVertically(
                            animationSpec = tween(animDuration, easing = FastOutSlowInEasing)
                        ) { fullHeight -> -fullHeight } + fadeOut(tween(animDuration / 2))
                    } else {
                        slideOutVertically(
                            animationSpec = tween(animDuration, easing = FastOutSlowInEasing)
                        ) { fullHeight -> fullHeight } + fadeOut(tween(animDuration / 2))
                    }
                    (enter togetherWith exit).using(SizeTransform(clip = true))
                },
                label = "odometer_digit_$index"
            ) { targetDigit ->
                Text(
                    text = targetDigit.toString(),
                    style = style,
                    color = color,
                    softWrap = false
                )
            }
        }
    }
}
