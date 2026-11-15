package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.model.Track

@Composable
fun AlbumArtworkCard(
    track: Track?,
    isPlaying: Boolean,
    accentColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.94f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "artwork_scale"
    )
    val vinylPeekOffset by animateDpAsState(
        targetValue = if (isPlaying) 28.dp else 10.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 220f),
        label = "vinyl_peek"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "vinyl_spin")
    val vinylAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vinyl_angle"
    )

    val title = track?.title ?: "Sonora"

    Box(
        modifier = modifier
            .scale(scale)
            .padding(end = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        // Peeking rotating vinyl disc behind sleeve
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = vinylPeekOffset)
                .size(210.dp)
                .rotate(if (isPlaying) vinylAngle else 0f)
                .clip(CircleShape)
                .background(Color(0xFF0E1017))
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f
                listOf(0.88f, 0.76f, 0.64f, 0.52f).forEach { factor ->
                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f),
                        radius = maxR * factor,
                        center = center,
                        style = Stroke(width = 1.2f)
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor, secondaryColor.copy(alpha = 0.7f)),
                        center = center,
                        radius = maxR * 0.28f
                    ),
                    radius = maxR * 0.28f,
                    center = center
                )
                drawCircle(
                    color = Color(0xFF0B0D12),
                    radius = maxR * 0.07f,
                    center = center
                )
            }
        }

        // Main Album Sleeve Card
        Box(
            modifier = Modifier
                .fillMaxSize()
                .aspectRatio(1f)
                .shadow(
                    elevation = if (isPlaying) 28.dp else 14.dp,
                    shape = RoundedCornerShape(28.dp),
                    ambientColor = accentColor.copy(alpha = 0.55f),
                    spotColor = accentColor.copy(alpha = 0.65f)
                )
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f),
                            Color.White.copy(alpha = 0.05f),
                            accentColor.copy(alpha = 0.32f)
                        )
                    ),
                    shape = RoundedCornerShape(28.dp)
                )
                .testTag("album_artwork"),
            contentAlignment = Alignment.Center
        ) {
            when {
                track?.artworkResId != null -> {
                    Image(
                        painter = painterResource(id = track.artworkResId),
                        contentDescription = stringResource(R.string.cd_album_art, title),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                track?.artworkBytes != null -> {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(track.artworkBytes)
                            .crossfade(true)
                            .build(),
                        contentDescription = stringResource(R.string.cd_album_art, title),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        accentColor.copy(alpha = 0.35f),
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        secondaryColor.copy(alpha = 0.25f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = stringResource(R.string.cd_album_art, title),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                            modifier = Modifier.size(80.dp)
                        )
                    }
                }
            }
        }
    }
}
