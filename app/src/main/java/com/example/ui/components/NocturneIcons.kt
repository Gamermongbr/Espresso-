package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalNocturneColors
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.g2Squircle

object NocturneIcons {

    private fun strokeVector(
        name: String,
        strokeWidth: Float = 1.85f,
        builder: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = builder
        )
    }.build()

    private fun fillVector(
        name: String,
        builder: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathBuilder = builder
        )
    }.build()

    // Sleek 3-line drawer hamburger menu icon
    val MenuLines: ImageVector by lazy {
        strokeVector("EspressoMenuLines", 1.95f) {
            moveTo(4.2f, 7f)
            lineTo(19.8f, 7f)
            moveTo(4.2f, 12f)
            lineTo(16.2f, 12f)
            moveTo(4.2f, 17f)
            lineTo(19.8f, 17f)
        }
    }

    // Modern precision Settings gear
    val Settings: ImageVector by lazy {
        ImageVector.Builder(
            name = "EspressoSettings",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 8.7f)
                arcToRelative(3.3f, 3.3f, 0f, true, true, 0f, 6.6f)
                arcToRelative(3.3f, 3.3f, 0f, true, true, 0f, -6.6f)
                moveTo(19.4f, 15f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 0.33f, 1.82f)
                lineToRelative(0.06f, 0.06f)
                arcToRelative(2f, 2f, 0f, true, true, -2.83f, 2.83f)
                lineToRelative(-0.06f, -0.06f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -1.82f, -0.33f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -1f, 1.51f)
                verticalLineTo(21f)
                arcToRelative(2f, 2f, 0f, true, true, -4f, 0f)
                verticalLineToRelative(-0.09f)
                arcTo(1.65f, 1.65f, 0f, false, false, 9f, 19.4f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -1.82f, 0.33f)
                lineToRelative(-0.06f, 0.06f)
                arcToRelative(2f, 2f, 0f, true, true, -2.83f, -2.83f)
                lineToRelative(0.06f, -0.06f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 0.33f, -1.82f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -1.51f, -1f)
                horizontalLineTo(3f)
                arcToRelative(2f, 2f, 0f, true, true, 0f, -4f)
                horizontalLineToRelative(0.09f)
                arcTo(1.65f, 1.65f, 0f, false, false, 4.6f, 9f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -0.33f, -1.82f)
                lineToRelative(-0.06f, -0.06f)
                arcToRelative(2f, 2f, 0f, true, true, 2.83f, -2.83f)
                lineToRelative(0.06f, 0.06f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 1.82f, 0.33f)
                horizontalLineTo(9f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 1f, -1.51f)
                verticalLineTo(3f)
                arcToRelative(2f, 2f, 0f, true, true, 4f, 0f)
                verticalLineToRelative(0.09f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 1f, 1.51f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 1.82f, -0.33f)
                lineToRelative(0.06f, -0.06f)
                arcToRelative(2f, 2f, 0f, true, true, 2.83f, 2.83f)
                lineToRelative(-0.06f, 0.06f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -0.33f, 1.82f)
                verticalLineTo(9f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 1.51f, 1f)
                horizontalLineTo(21f)
                arcToRelative(2f, 2f, 0f, true, true, 0f, 4f)
                horizontalLineToRelative(-0.09f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -1.51f, 1f)
                close()
            }
        }.build()
    }

    // Dual-state Modern Bottom Bar Icons (Big-Tech Music App Grade)
    val Discover: ImageVector by lazy {
        ImageVector.Builder(
            name = "EspressoHomeOutline",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 10.2f)
                lineTo(10.8f, 4.4f)
                quadTo(12f, 3.4f, 13.2f, 4.4f)
                lineTo(20f, 10.2f)
                lineTo(20f, 18.2f)
                quadTo(20f, 20f, 18.2f, 20f)
                lineTo(5.8f, 20f)
                quadTo(4f, 20f, 4f, 18.2f)
                close()
                moveTo(9.8f, 20f)
                lineTo(9.8f, 14.5f)
                quadTo(9.8f, 13.3f, 11f, 13.3f)
                lineTo(13f, 13.3f)
                quadTo(14.2f, 13.3f, 14.2f, 14.5f)
                lineTo(14.2f, 20f)
            }
        }.build()
    }

    val DiscoverFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "EspressoHomeFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(10.7f, 3.9f)
                quadTo(12f, 2.8f, 13.3f, 3.9f)
                lineTo(20.2f, 9.8f)
                quadTo(20.8f, 10.3f, 20.8f, 11.1f)
                lineTo(20.8f, 18.4f)
                quadTo(20.8f, 20.5f, 18.7f, 20.5f)
                lineTo(5.3f, 20.5f)
                quadTo(3.2f, 20.5f, 3.2f, 18.4f)
                lineTo(3.2f, 11.1f)
                quadTo(3.2f, 10.3f, 3.8f, 9.8f)
                close()
                moveTo(10.4f, 13.5f)
                quadTo(9.6f, 13.5f, 9.6f, 14.3f)
                lineTo(9.6f, 20.5f)
                lineTo(14.4f, 20.5f)
                lineTo(14.4f, 14.3f)
                quadTo(14.4f, 13.5f, 13.6f, 13.5f)
                close()
            }
        }.build()
    }

    val Spotify: ImageVector by lazy {
        strokeVector("EspressoSpotifyOutline", 1.75f) {
            moveTo(12f, 3.2f)
            arcToRelative(8.8f, 8.8f, 0f, true, true, 0f, 17.6f)
            arcToRelative(8.8f, 8.8f, 0f, true, true, 0f, -17.6f)
            moveTo(7.4f, 9.6f)
            quadTo(12.2f, 8.2f, 16.8f, 10.2f)
            moveTo(8.3f, 12.6f)
            quadTo(12.1f, 11.5f, 15.8f, 13.1f)
            moveTo(9.2f, 15.4f)
            quadTo(12f, 14.7f, 14.7f, 15.8f)
        }
    }

    val SpotifyFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "EspressoSpotifyFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 2.8f)
                arcToRelative(9.2f, 9.2f, 0f, true, true, 0f, 18.4f)
                arcToRelative(9.2f, 9.2f, 0f, true, true, 0f, -18.4f)
            }
            path(
                stroke = SolidColor(Color(0xFF0E1118)),
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(7.2f, 9.4f)
                quadTo(12.3f, 8.0f, 17.1f, 10.1f)
                moveTo(8.1f, 12.4f)
                quadTo(12.1f, 11.3f, 16.0f, 13.0f)
                moveTo(9.0f, 15.3f)
                quadTo(12.0f, 14.5f, 14.9f, 15.8f)
            }
        }.build()
    }

    val Search: ImageVector by lazy {
        strokeVector("EspressoSearchOutline", 1.85f) {
            moveTo(10.8f, 3.8f)
            arcToRelative(7f, 7f, 0f, true, true, 0f, 14f)
            arcToRelative(7f, 7f, 0f, true, true, 0f, -14f)
            moveTo(16.2f, 16.2f)
            lineTo(20.2f, 20.2f)
        }
    }

    val SearchFilled: ImageVector by lazy {
        strokeVector("EspressoSearchFilled", 2.35f) {
            moveTo(10.8f, 3.8f)
            arcToRelative(7f, 7f, 0f, true, true, 0f, 14f)
            arcToRelative(7f, 7f, 0f, true, true, 0f, -14f)
            moveTo(16.1f, 16.1f)
            lineTo(20.4f, 20.4f)
        }
    }

    val Videos: ImageVector by lazy {
        ImageVector.Builder(
            name = "EspressoVideosOutline",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6.2f, 4.8f)
                lineTo(17.8f, 4.8f)
                quadTo(20.8f, 4.8f, 20.8f, 7.8f)
                lineTo(20.8f, 16.2f)
                quadTo(20.8f, 19.2f, 17.8f, 19.2f)
                lineTo(6.2f, 19.2f)
                quadTo(3.2f, 19.2f, 3.2f, 16.2f)
                lineTo(3.2f, 7.8f)
                quadTo(3.2f, 4.8f, 6.2f, 4.8f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(10.2f, 8.8f)
                lineTo(15.6f, 12f)
                lineTo(10.2f, 15.2f)
                close()
            }
        }.build()
    }

    val VideosFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "EspressoVideosFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(6.2f, 4.4f)
                lineTo(17.8f, 4.4f)
                quadTo(21.2f, 4.4f, 21.2f, 7.8f)
                lineTo(21.2f, 16.2f)
                quadTo(21.2f, 19.6f, 17.8f, 19.6f)
                lineTo(6.2f, 19.6f)
                quadTo(2.8f, 19.6f, 2.8f, 16.2f)
                lineTo(2.8f, 7.8f)
                quadTo(2.8f, 4.4f, 6.2f, 4.4f)
                close()
                moveTo(10f, 8.4f)
                lineTo(10f, 15.6f)
                lineTo(16.1f, 12f)
                close()
            }
        }.build()
    }

    val Library: ImageVector by lazy {
        ImageVector.Builder(
            name = "EspressoLibraryOutline",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Sleek rounded media collection frame + top shelf bar + music note
                moveTo(6.5f, 3.6f)
                lineTo(17.5f, 3.6f)
                moveTo(4.5f, 6.4f)
                lineTo(19.5f, 6.4f)
                moveTo(6f, 9f)
                lineTo(18f, 9f)
                quadTo(20.4f, 9f, 20.4f, 11.4f)
                lineTo(20.4f, 18f)
                quadTo(20.4f, 20.4f, 18f, 20.4f)
                lineTo(6f, 20.4f)
                quadTo(3.6f, 20.4f, 3.6f, 18f)
                lineTo(3.6f, 11.4f)
                quadTo(3.6f, 9f, 6f, 9f)
                close()
                moveTo(12.2f, 16.2f)
                lineTo(12.2f, 12f)
                lineTo(15f, 11.6f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(10.7f, 14.8f)
                arcToRelative(1.65f, 1.65f, 0f, true, true, 0f, 3.3f)
                arcToRelative(1.65f, 1.65f, 0f, true, true, 0f, -3.3f)
            }
        }.build()
    }

    val LibraryFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "EspressoLibraryFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(6.5f, 3.6f)
                lineTo(17.5f, 3.6f)
                moveTo(4.5f, 6.4f)
                lineTo(19.5f, 6.4f)
            }
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(6f, 8.8f)
                lineTo(18f, 8.8f)
                quadTo(20.6f, 8.8f, 20.6f, 11.4f)
                lineTo(20.6f, 18f)
                quadTo(20.6f, 20.6f, 18f, 20.6f)
                lineTo(6f, 20.6f)
                quadTo(3.4f, 20.6f, 3.4f, 18f)
                lineTo(3.4f, 11.4f)
                quadTo(3.4f, 8.8f, 6f, 8.8f)
                close()
                moveTo(12.4f, 11.8f)
                lineTo(12.4f, 15.6f)
                arcToRelative(1.75f, 1.75f, 0f, true, true, -1.6f, -1.0f)
                lineTo(10.8f, 11.3f)
                lineTo(15.2f, 10.6f)
                lineTo(15.2f, 12.2f)
                close()
            }
        }.build()
    }

    // Player & Transport Icons
    val Pause: ImageVector by lazy {
        fillVector("EspressoPause") {
            moveTo(7f, 5f)
            lineTo(10.5f, 5f)
            lineTo(10.5f, 19f)
            lineTo(7f, 19f)
            close()
            moveTo(13.5f, 5f)
            lineTo(17f, 5f)
            lineTo(17f, 19f)
            lineTo(13.5f, 19f)
            close()
        }
    }

    val SkipNext: ImageVector by lazy {
        fillVector("EspressoSkipNext") {
            moveTo(5.5f, 5.5f)
            lineTo(14.5f, 12f)
            lineTo(5.5f, 18.5f)
            close()
            moveTo(16f, 5.5f)
            lineTo(18.5f, 5.5f)
            lineTo(18.5f, 18.5f)
            lineTo(16f, 18.5f)
            close()
        }
    }

    val SkipPrevious: ImageVector by lazy {
        fillVector("EspressoSkipPrevious") {
            moveTo(18.5f, 5.5f)
            lineTo(9.5f, 12f)
            lineTo(18.5f, 18.5f)
            close()
            moveTo(5.5f, 5.5f)
            lineTo(8f, 5.5f)
            lineTo(8f, 18.5f)
            lineTo(5.5f, 18.5f)
            close()
        }
    }

    val Shuffle: ImageVector by lazy {
        strokeVector("EspressoShuffle", 1.85f) {
            moveTo(3.5f, 7f)
            lineTo(7.5f, 7f)
            lineTo(15.5f, 17f)
            lineTo(20.5f, 17f)
            moveTo(18f, 14.5f)
            lineTo(20.5f, 17f)
            lineTo(18f, 19.5f)
            moveTo(3.5f, 17f)
            lineTo(7.5f, 17f)
            lineTo(10.2f, 13.6f)
            moveTo(13.8f, 10.4f)
            lineTo(15.5f, 7f)
            lineTo(20.5f, 7f)
            moveTo(18f, 4.5f)
            lineTo(20.5f, 7f)
            lineTo(18f, 9.5f)
        }
    }

    val Repeat: ImageVector by lazy {
        strokeVector("EspressoRepeat", 1.85f) {
            moveTo(4f, 11f)
            lineTo(4f, 8.5f)
            quadTo(4f, 6.5f, 6f, 6.5f)
            lineTo(19.5f, 6.5f)
            moveTo(17f, 4f)
            lineTo(19.5f, 6.5f)
            lineTo(17f, 9f)
            moveTo(20f, 13f)
            lineTo(20f, 15.5f)
            quadTo(20f, 17.5f, 18f, 17.5f)
            lineTo(4.5f, 17.5f)
            moveTo(7f, 15f)
            lineTo(4.5f, 17.5f)
            lineTo(7f, 20f)
        }
    }

    val RepeatOne: ImageVector by lazy {
        strokeVector("EspressoRepeatOne", 1.85f) {
            moveTo(4f, 11f)
            lineTo(4f, 8.5f)
            quadTo(4f, 6.5f, 6f, 6.5f)
            lineTo(19.5f, 6.5f)
            moveTo(17f, 4f)
            lineTo(19.5f, 6.5f)
            lineTo(17f, 9f)
            moveTo(20f, 13f)
            lineTo(20f, 15.5f)
            quadTo(20f, 17.5f, 18f, 17.5f)
            lineTo(4.5f, 17.5f)
            moveTo(7f, 15f)
            lineTo(4.5f, 17.5f)
            lineTo(7f, 20f)
            moveTo(12f, 9.8f)
            lineTo(12f, 14.5f)
            moveTo(10.8f, 10.8f)
            lineTo(12f, 9.8f)
        }
    }

    val Queue: ImageVector by lazy {
        strokeVector("EspressoQueue", 1.85f) {
            moveTo(4f, 6.5f)
            lineTo(16f, 6.5f)
            moveTo(4f, 11.5f)
            lineTo(16f, 11.5f)
            moveTo(4f, 16.5f)
            lineTo(11.5f, 16.5f)
            moveTo(15f, 14.5f)
            lineTo(20f, 17.2f)
            lineTo(15f, 19.8f)
            close()
        }
    }

    val Headphones: ImageVector by lazy {
        strokeVector("EspressoHeadphones", 1.85f) {
            moveTo(4f, 15f)
            lineTo(4f, 12f)
            arcToRelative(8f, 8f, 0f, false, true, 16f, 0f)
            lineTo(20f, 15f)
            moveTo(4f, 14f)
            lineTo(6.5f, 14f)
            quadTo(7.5f, 14f, 7.5f, 15.5f)
            lineTo(7.5f, 18.5f)
            quadTo(7.5f, 19.5f, 6.2f, 19.5f)
            lineTo(5.2f, 19.5f)
            quadTo(4f, 19.5f, 4f, 18f)
            close()
            moveTo(20f, 14f)
            lineTo(17.5f, 14f)
            quadTo(16.5f, 14f, 16.5f, 15.5f)
            lineTo(16.5f, 18.5f)
            quadTo(16.5f, 19.5f, 17.8f, 19.5f)
            lineTo(18.8f, 19.5f)
            quadTo(20f, 19.5f, 20f, 18f)
            close()
        }
    }

    val MusicNote: ImageVector by lazy {
        strokeVector("EspressoMusicNote", 1.85f) {
            moveTo(10f, 17f)
            lineTo(10f, 5.5f)
            lineTo(17.5f, 4.5f)
            lineTo(17.5f, 9f)
            moveTo(7.5f, 14.5f)
            arcToRelative(2.5f, 2.5f, 0f, true, true, 0f, 5f)
            arcToRelative(2.5f, 2.5f, 0f, true, true, 0f, -5f)
        }
    }

    val GraphicEq: ImageVector by lazy {
        strokeVector("EspressoGraphicEq", 1.95f) {
            moveTo(4.5f, 10f)
            lineTo(4.5f, 14f)
            moveTo(8.2f, 6.5f)
            lineTo(8.2f, 17.5f)
            moveTo(12f, 4f)
            lineTo(12f, 20f)
            moveTo(15.8f, 7.5f)
            lineTo(15.8f, 16.5f)
            moveTo(19.5f, 9.5f)
            lineTo(19.5f, 14.5f)
        }
    }

    val Speed: ImageVector by lazy {
        strokeVector("EspressoSpeed", 1.85f) {
            moveTo(4.5f, 16.5f)
            arcToRelative(8.5f, 8.5f, 0f, true, true, 15f, 0f)
            moveTo(12f, 13.5f)
            lineTo(16.2f, 9.2f)
        }
    }

    val Timer: ImageVector by lazy {
        strokeVector("EspressoTimer", 1.85f) {
            moveTo(19.2f, 14.2f)
            arcToRelative(7.6f, 7.6f, 0f, true, true, -9.4f, -9.4f)
            arcToRelative(6.2f, 6.2f, 0f, false, false, 9.4f, 9.4f)
            close()
        }
    }

    val AspectRatio: ImageVector by lazy {
        strokeVector("EspressoAspectRatio", 1.85f) {
            moveTo(4.5f, 5.5f)
            lineTo(19.5f, 5.5f)
            quadTo(21f, 5.5f, 21f, 7f)
            lineTo(21f, 17f)
            quadTo(21f, 18.5f, 19.5f, 18.5f)
            lineTo(4.5f, 18.5f)
            quadTo(3f, 18.5f, 3f, 17f)
            lineTo(3f, 7f)
            quadTo(3f, 5.5f, 4.5f, 5.5f)
            close()
            moveTo(7f, 11f)
            lineTo(7f, 8.5f)
            lineTo(9.5f, 8.5f)
            moveTo(17f, 13f)
            lineTo(17f, 15.5f)
            lineTo(14.5f, 15.5f)
        }
    }

    val Fullscreen: ImageVector by lazy {
        strokeVector("EspressoFullscreen", 1.9f) {
            moveTo(4.5f, 9f)
            lineTo(4.5f, 4.5f)
            lineTo(9f, 4.5f)
            moveTo(15f, 4.5f)
            lineTo(19.5f, 4.5f)
            lineTo(19.5f, 9f)
            moveTo(19.5f, 15f)
            lineTo(19.5f, 19.5f)
            lineTo(15f, 19.5f)
            moveTo(9f, 19.5f)
            lineTo(4.5f, 19.5f)
            lineTo(4.5f, 15f)
        }
    }

    val FullscreenExit: ImageVector by lazy {
        strokeVector("EspressoFullscreenExit", 1.9f) {
            moveTo(9f, 4.5f)
            lineTo(9f, 9f)
            lineTo(4.5f, 9f)
            moveTo(19.5f, 9f)
            lineTo(15f, 9f)
            lineTo(15f, 4.5f)
            moveTo(15f, 19.5f)
            lineTo(15f, 15f)
            lineTo(19.5f, 15f)
            moveTo(4.5f, 15f)
            lineTo(9f, 15f)
            lineTo(9f, 19.5f)
        }
    }

    val Replay10: ImageVector by lazy {
        strokeVector("EspressoReplay10", 1.85f) {
            moveTo(12f, 5.5f)
            arcToRelative(6.8f, 6.8f, 0f, true, true, -6.5f, 8.7f)
            moveTo(12f, 5.5f)
            lineTo(8.5f, 5.5f)
            moveTo(10.5f, 3.2f)
            lineTo(8f, 5.5f)
            lineTo(10.5f, 7.8f)
        }
    }

    val Forward10: ImageVector by lazy {
        strokeVector("EspressoForward10", 1.85f) {
            moveTo(12f, 5.5f)
            arcToRelative(6.8f, 6.8f, 0f, true, false, 6.5f, 8.7f)
            moveTo(12f, 5.5f)
            lineTo(15.5f, 5.5f)
            moveTo(13.5f, 3.2f)
            lineTo(16f, 5.5f)
            lineTo(13.5f, 7.8f)
        }
    }

    val DarkMode: ImageVector by lazy {
        strokeVector("EspressoDarkMode", 1.85f) {
            moveTo(19.5f, 14.5f)
            arcToRelative(7.8f, 7.8f, 0f, true, true, -10f, -10f)
            arcToRelative(6.2f, 6.2f, 0f, false, false, 10f, 10f)
            close()
        }
    }

    val OledContrast: ImageVector by lazy {
        ImageVector.Builder(
            name = "EspressoOledContrast",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.85f
            ) {
                moveTo(12f, 3.5f)
                arcToRelative(8.5f, 8.5f, 0f, true, true, 0f, 17f)
                arcToRelative(8.5f, 8.5f, 0f, true, true, 0f, -17f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 3.5f)
                arcToRelative(8.5f, 8.5f, 0f, false, true, 0f, 17f)
                close()
            }
        }.build()
    }

    val Folder: ImageVector by lazy {
        strokeVector("EspressoFolder", 1.85f) {
            moveTo(3.5f, 7f)
            quadTo(3.5f, 5.5f, 5f, 5.5f)
            lineTo(9.5f, 5.5f)
            lineTo(11.5f, 7.8f)
            lineTo(19f, 7.8f)
            quadTo(20.5f, 7.8f, 20.5f, 9.3f)
            lineTo(20.5f, 17f)
            quadTo(20.5f, 18.5f, 19f, 18.5f)
            lineTo(5f, 18.5f)
            quadTo(3.5f, 18.5f, 3.5f, 17f)
            close()
        }
    }

    val History: ImageVector by lazy {
        strokeVector("EspressoHistory", 1.85f) {
            moveTo(4.5f, 12f)
            arcToRelative(7.5f, 7.5f, 0f, true, true, 2.2f, 5.3f)
            moveTo(4.5f, 7.5f)
            lineTo(4.5f, 12f)
            lineTo(8.5f, 12f)
            moveTo(12f, 8f)
            lineTo(12f, 12.2f)
            lineTo(15f, 14f)
        }
    }

    val Trash: ImageVector by lazy {
        strokeVector("EspressoTrash", 1.85f) {
            moveTo(4.5f, 6.5f)
            lineTo(19.5f, 6.5f)
            moveTo(9.5f, 6.5f)
            lineTo(9.5f, 4.5f)
            lineTo(14.5f, 4.5f)
            lineTo(14.5f, 6.5f)
            moveTo(6.5f, 6.5f)
            lineTo(7.5f, 19f)
            lineTo(16.5f, 19f)
            lineTo(17.5f, 6.5f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeVector("EspressoChevronRight", 1.9f) {
            moveTo(9.5f, 6f)
            lineTo(15.5f, 12f)
            lineTo(9.5f, 18f)
        }
    }

    val Download: ImageVector by lazy {
        strokeVector("EspressoDownload", 1.85f) {
            moveTo(12f, 4f)
            lineTo(12f, 15.2f)
            moveTo(7.8f, 11.4f)
            lineTo(12f, 15.6f)
            lineTo(16.2f, 11.4f)
            moveTo(5f, 19f)
            lineTo(19f, 19f)
        }
    }

    val DownloadDone: ImageVector by lazy {
        strokeVector("EspressoDownloadDone", 1.9f) {
            moveTo(6.5f, 11.5f)
            lineTo(10.5f, 15.2f)
            lineTo(17.8f, 7.5f)
            moveTo(5f, 19f)
            lineTo(19f, 19f)
        }
    }

    val Connectors: ImageVector by lazy {
        strokeVector("EspressoConnectors", 1.85f) {
            moveTo(12f, 3.8f)
            lineTo(20f, 8f)
            lineTo(12f, 12.2f)
            lineTo(4f, 8f)
            close()
            moveTo(4f, 12.2f)
            lineTo(12f, 16.4f)
            lineTo(20f, 12.2f)
            moveTo(4f, 16.2f)
            lineTo(12f, 20.4f)
            lineTo(20f, 16.2f)
        }
    }
}

data class CompactNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val activeIcon: ImageVector = icon,
    val testTag: String
)

@Composable
fun SlimBottomNavBar(
    tabs: List<CompactNavTab>,
    selectedRoute: String?,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNocturneColors.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(
                        Color.Transparent,
                        colors.canvas.copy(alpha = 0.72f),
                        colors.canvas.copy(alpha = 0.94f)
                    )
                )
            )
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val selected = selectedRoute == tab.route
                val iconTint by animateColorAsState(
                    targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.46f),
                    animationSpec = tween(180),
                    label = "navIconTint"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(60.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectTab(tab.route) }
                        )
                        .testTag(tab.testTag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 30.dp)
                            .clip(g2Squircle(15.dp))
                            .then(
                                if (selected) {
                                    Modifier.background(
                                        androidx.compose.ui.graphics.Brush.radialGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.26f),
                                                Color.White.copy(alpha = 0.08f)
                                            )
                                        )
                                    )
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.activeIcon else tab.icon,
                            contentDescription = tab.label,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.46f)
                    )
                }
            }
        }
    }
}
