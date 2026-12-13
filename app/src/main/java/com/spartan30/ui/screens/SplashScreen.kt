package com.spartan30.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.spartan30.ui.components.EmblemStyle
import com.spartan30.ui.components.SpartanEmblem
import com.spartan30.ui.components.SpearDivider
import com.spartan30.ui.theme.Spartan
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        reveal.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        delay(500)
        onFinished()
    }
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(Spartan.Crimson.copy(alpha = 0.28f * reveal.value), Color.Transparent),
                        center = center,
                        radius = size.minDimension * 0.7f,
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            SpartanEmblem(
                size = 160.dp,
                style = EmblemStyle.HELMET,
                reveal = reveal.value,
                modifier = Modifier.scale(0.8f + 0.2f * reveal.value).alpha(reveal.value),
            )
            Spacer(Modifier.height(20.dp))
            Text("SPARTAN 30", style = MaterialTheme.typography.displayLarge, color = Spartan.Bone, modifier = Modifier.alpha(reveal.value))
            Spacer(Modifier.height(8.dp))
            SpearDivider(Modifier.width(220.dp * reveal.value).height(8.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                "THIS IS WHERE WE FIGHT",
                style = MaterialTheme.typography.labelLarge,
                color = Spartan.Ash,
                modifier = Modifier.alpha(reveal.value),
            )
        }
    }
}
