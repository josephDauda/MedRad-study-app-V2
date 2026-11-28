package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = 14.dp, radius: androidx.compose.ui.unit.Dp = 10.dp) {
    val transition = rememberInfiniteTransition(label = "skeleton-shimmer")
    val alpha by transition.animateFloat(initialValue = .42f, targetValue = .78f, animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "skeleton-alpha")
    val base = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier.height(height).clip(RoundedCornerShape(radius)).background(base.copy(alpha = alpha)))
}

@Composable
fun DashboardPageSkeleton() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { SkeletonBlock(Modifier.size(48.dp), 48.dp, 24.dp); Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) { SkeletonBlock(Modifier.fillMaxWidth(.6f), 20.dp); SkeletonBlock(Modifier.fillMaxWidth(.42f), 12.dp) } }
        SkeletonBlock(Modifier.fillMaxWidth(), 148.dp, 22.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { repeat(3) { SkeletonBlock(Modifier.weight(1f), 104.dp, 16.dp) } }
        SkeletonBlock(Modifier.fillMaxWidth(), 92.dp, 18.dp)
        repeat(3) { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { SkeletonBlock(Modifier.size(40.dp), 40.dp, 12.dp); Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { SkeletonBlock(Modifier.fillMaxWidth(.78f)); SkeletonBlock(Modifier.fillMaxWidth(.5f), 11.dp) } } }
    }
}

@Composable
fun ListPageSkeleton(rows: Int = 5, withHeader: Boolean = true) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (withHeader) { SkeletonBlock(Modifier.fillMaxWidth(.7f), 22.dp); SkeletonBlock(Modifier.fillMaxWidth(), 46.dp, 14.dp); SkeletonBlock(Modifier.fillMaxWidth(), 36.dp, 12.dp) }
        repeat(rows) { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { SkeletonBlock(Modifier.size(48.dp), 48.dp, 12.dp); Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { SkeletonBlock(Modifier.fillMaxWidth(.7f), 15.dp); SkeletonBlock(Modifier.fillMaxWidth(), 12.dp); SkeletonBlock(Modifier.fillMaxWidth(.45f), 10.dp) } } }
    }
}

@Composable
fun CoursePageSkeleton() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SkeletonBlock(Modifier.fillMaxWidth(), 44.dp, 14.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { repeat(3) { SkeletonBlock(Modifier.weight(1f), 36.dp, 24.dp) } }
        repeat(4) { SkeletonBlock(Modifier.fillMaxWidth(), 102.dp, 18.dp) }
    }
}

@Composable
fun MaterialsPageSkeleton() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SkeletonBlock(Modifier.fillMaxWidth(), 46.dp, 14.dp)
        SkeletonBlock(Modifier.fillMaxWidth(), 42.dp, 12.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { repeat(4) { SkeletonBlock(Modifier.weight(1f), 34.dp, 22.dp) } }
        repeat(5) { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { SkeletonBlock(Modifier.size(48.dp), 48.dp, 12.dp); Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { SkeletonBlock(Modifier.fillMaxWidth(.72f), 15.dp); SkeletonBlock(Modifier.fillMaxWidth(), 12.dp); SkeletonBlock(Modifier.fillMaxWidth(.45f), 10.dp) } } }
    }
}

@Composable
fun NotificationsPageSkeleton() = ListPageSkeleton(rows = 6)

@Composable
fun ResultsPageSkeleton() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SkeletonBlock(Modifier.fillMaxWidth(), 128.dp, 20.dp)
        repeat(4) { SkeletonBlock(Modifier.fillMaxWidth(), 78.dp, 16.dp) }
    }
}

@Composable
fun ProgressPageSkeleton() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SkeletonBlock(Modifier.fillMaxWidth(), 132.dp, 20.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { repeat(2) { SkeletonBlock(Modifier.weight(1f), 90.dp, 16.dp) } }
        SkeletonBlock(Modifier.fillMaxWidth(), 42.dp, 14.dp)
        repeat(4) { SkeletonBlock(Modifier.fillMaxWidth(), 70.dp, 14.dp) }
    }
}

@Composable
fun SubscriptionPageSkeleton() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SkeletonBlock(Modifier.fillMaxWidth(), 64.dp, 18.dp)
        SkeletonBlock(Modifier.fillMaxWidth(), 118.dp, 20.dp)
        repeat(3) { SkeletonBlock(Modifier.fillMaxWidth(), 74.dp, 14.dp) }
    }
}
