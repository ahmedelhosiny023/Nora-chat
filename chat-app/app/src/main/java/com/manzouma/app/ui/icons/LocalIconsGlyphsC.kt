package com.manzouma.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
/**
 * One group of the app's own icon glyphs, split out of [LocalIcons] so a single file does
 * not carry the whole set. The public names stay on [LocalIcons].
 */
internal object LocalIconsGlyphsC {
    val WorkspacePremium: ImageVector
    get() {
        if (_workspacePremium != null) {
            return _workspacePremium!!
        }
        _workspacePremium = ImageVector.Builder(
            name = "WorkspacePremium",
            defaultWidth = 24.0.dp,
            defaultHeight = 24.0.dp,
            viewportWidth = 24.0f,
            viewportHeight = 24.0f
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(10.92f, 12.75f)
                lineTo(12.0f, 11.93f)
                lineToRelative(1.07f, 0.81f)
                curveToRelative(0.39f, 0.29f, 0.92f, -0.08f, 0.78f, -0.55f)
                lineToRelative(-0.42f, -1.36f)
                lineToRelative(1.2f, -0.95f)
                curveTo(15.0f, 9.6f, 14.79f, 9.0f, 14.31f, 9.0f)
                horizontalLineToRelative(-1.4f)
                lineToRelative(-0.43f, -1.34f)
                curveToRelative(-0.15f, -0.46f, -0.8f, -0.46f, -0.95f, 0.0f)
                lineTo(11.09f, 9.0f)
                horizontalLineTo(9.68f)
                curveTo(9.21f, 9.0f, 9.0f, 9.6f, 9.37f, 9.89f)
                lineToRelative(1.19f, 0.95f)
                lineToRelative(-0.42f, 1.36f)
                curveTo(10.0f, 12.67f, 10.53f, 13.04f, 10.92f, 12.75f)
                close()
                moveTo(6.0f, 21.61f)
                curveToRelative(0.0f, 0.68f, 0.67f, 1.16f, 1.32f, 0.95f)
                lineTo(12.0f, 21.0f)
                lineToRelative(4.68f, 1.56f)
                curveTo(17.33f, 22.78f, 18.0f, 22.3f, 18.0f, 21.61f)
                verticalLineToRelative(-6.33f)
                curveToRelative(1.24f, -1.41f, 2.0f, -3.25f, 2.0f, -5.28f)
                curveToRelative(0.0f, -4.42f, -3.58f, -8.0f, -8.0f, -8.0f)
                reflectiveCurveToRelative(-8.0f, 3.58f, -8.0f, 8.0f)
                curveToRelative(0.0f, 2.03f, 0.76f, 3.87f, 2.0f, 5.28f)
                verticalLineTo(21.61f)
                close()
                moveTo(12.0f, 4.0f)
                curveToRelative(3.31f, 0.0f, 6.0f, 2.69f, 6.0f, 6.0f)
                reflectiveCurveToRelative(-2.69f, 6.0f, -6.0f, 6.0f)
                reflectiveCurveToRelative(-6.0f, -2.69f, -6.0f, -6.0f)
                reflectiveCurveTo(8.69f, 4.0f, 12.0f, 4.0f)
                close()
            }
        }.build()
        return _workspacePremium!!
    }

    private var _workspacePremium: ImageVector? = null
    val MenuBook: ImageVector
    get() {
        if (_menuBook != null) {
            return _menuBook!!
        }
        _menuBook = ImageVector.Builder(
            name = "MenuBook",
            defaultWidth = 24.0.dp,
            defaultHeight = 24.0.dp,
            viewportWidth = 24.0f,
            viewportHeight = 24.0f
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(17.5f, 4.5f)
                curveToRelative(-1.95f, 0.0f, -4.05f, 0.4f, -5.5f, 1.5f)
                curveToRelative(-1.45f, -1.1f, -3.55f, -1.5f, -5.5f, -1.5f)
                curveToRelative(-1.45f, 0.0f, -2.99f, 0.22f, -4.28f, 0.79f)
                curveTo(1.49f, 5.62f, 1.0f, 6.33f, 1.0f, 7.14f)
                lineToRelative(0.0f, 11.28f)
                curveToRelative(0.0f, 1.3f, 1.22f, 2.26f, 2.48f, 1.94f)
                curveTo(4.46f, 20.11f, 5.5f, 20.0f, 6.5f, 20.0f)
                curveToRelative(1.56f, 0.0f, 3.22f, 0.26f, 4.56f, 0.92f)
                curveToRelative(0.6f, 0.3f, 1.28f, 0.3f, 1.87f, 0.0f)
                curveToRelative(1.34f, -0.67f, 3.0f, -0.92f, 4.56f, -0.92f)
                curveToRelative(1.0f, 0.0f, 2.04f, 0.11f, 3.02f, 0.36f)
                curveToRelative(1.26f, 0.33f, 2.48f, -0.63f, 2.48f, -1.94f)
                lineToRelative(0.0f, -11.28f)
                curveToRelative(0.0f, -0.81f, -0.49f, -1.52f, -1.22f, -1.85f)
                curveTo(20.49f, 4.72f, 18.95f, 4.5f, 17.5f, 4.5f)
                close()
                moveTo(21.0f, 17.23f)
                curveToRelative(0.0f, 0.63f, -0.58f, 1.09f, -1.2f, 0.98f)
                curveToRelative(-0.75f, -0.14f, -1.53f, -0.2f, -2.3f, -0.2f)
                curveToRelative(-1.7f, 0.0f, -4.15f, 0.65f, -5.5f, 1.5f)
                verticalLineTo(8.0f)
                curveToRelative(1.35f, -0.85f, 3.8f, -1.5f, 5.5f, -1.5f)
                curveToRelative(0.92f, 0.0f, 1.83f, 0.09f, 2.7f, 0.28f)
                curveToRelative(0.46f, 0.1f, 0.8f, 0.51f, 0.8f, 0.98f)
                verticalLineTo(17.23f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(13.98f, 11.01f)
                curveToRelative(-0.32f, 0.0f, -0.61f, -0.2f, -0.71f, -0.52f)
                curveToRelative(-0.13f, -0.39f, 0.09f, -0.82f, 0.48f, -0.94f)
                curveToRelative(1.54f, -0.5f, 3.53f, -0.66f, 5.36f, -0.45f)
                curveToRelative(0.41f, 0.05f, 0.71f, 0.42f, 0.66f, 0.83f)
                curveToRelative(-0.05f, 0.41f, -0.42f, 0.71f, -0.83f, 0.66f)
                curveToRelative(-1.62f, -0.19f, -3.39f, -0.04f, -4.73f, 0.39f)
                curveTo(14.13f, 10.99f, 14.05f, 11.01f, 13.98f, 11.01f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(13.98f, 13.67f)
                curveToRelative(-0.32f, 0.0f, -0.61f, -0.2f, -0.71f, -0.52f)
                curveToRelative(-0.13f, -0.39f, 0.09f, -0.82f, 0.48f, -0.94f)
                curveToRelative(1.53f, -0.5f, 3.53f, -0.66f, 5.36f, -0.45f)
                curveToRelative(0.41f, 0.05f, 0.71f, 0.42f, 0.66f, 0.83f)
                curveToRelative(-0.05f, 0.41f, -0.42f, 0.71f, -0.83f, 0.66f)
                curveToRelative(-1.62f, -0.19f, -3.39f, -0.04f, -4.73f, 0.39f)
                curveTo(14.13f, 13.66f, 14.05f, 13.67f, 13.98f, 13.67f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(13.98f, 16.33f)
                curveToRelative(-0.32f, 0.0f, -0.61f, -0.2f, -0.71f, -0.52f)
                curveToRelative(-0.13f, -0.39f, 0.09f, -0.82f, 0.48f, -0.94f)
                curveToRelative(1.53f, -0.5f, 3.53f, -0.66f, 5.36f, -0.45f)
                curveToRelative(0.41f, 0.05f, 0.71f, 0.42f, 0.66f, 0.83f)
                curveToRelative(-0.05f, 0.41f, -0.42f, 0.7f, -0.83f, 0.66f)
                curveToRelative(-1.62f, -0.19f, -3.39f, -0.04f, -4.73f, 0.39f)
                curveTo(14.13f, 16.32f, 14.05f, 16.33f, 13.98f, 16.33f)
                close()
            }
        }.build()
        return _menuBook!!
    }

    private var _menuBook: ImageVector? = null

    val TrendingUp: ImageVector
    get() {
        if (_trendingUp != null) {
            return _trendingUp!!
        }
        _trendingUp = ImageVector.Builder(
            name = "TrendingUp",
            defaultWidth = 24.0.dp,
            defaultHeight = 24.0.dp,
            viewportWidth = 24.0f,
            viewportHeight = 24.0f
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(16.85f, 6.85f)
                lineToRelative(1.44f, 1.44f)
                lineToRelative(-4.88f, 4.88f)
                lineToRelative(-3.29f, -3.29f)
                curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                lineToRelative(-6.0f, 6.01f)
                curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                lineTo(9.41f, 12.0f)
                lineToRelative(3.29f, 3.29f)
                curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                lineToRelative(5.59f, -5.58f)
                lineToRelative(1.44f, 1.44f)
                curveToRelative(0.31f, 0.31f, 0.85f, 0.09f, 0.85f, -0.35f)
                verticalLineTo(6.5f)
                curveToRelative(0.01f, -0.28f, -0.21f, -0.5f, -0.49f, -0.5f)
                horizontalLineToRelative(-4.29f)
                curveToRelative(-0.45f, 0.0f, -0.67f, 0.54f, -0.36f, 0.85f)
                close()
            }
        }.build()
        return _trendingUp!!
    }

    private var _trendingUp: ImageVector? = null
    val Add: ImageVector by lazy {
        ImageVector.Builder(name = "Add", defaultWidth = 24.0.dp, defaultHeight = 24.0.dp, viewportWidth = 24.0f, viewportHeight = 24.0f)
            .apply {
                path(fill = SolidColor(Color.Black)) {
                moveTo(18.00f, 13.00f)
                horizontalLineTo(13.00f)
                verticalLineTo(18.00f)
                curveTo(13.00f, 18.55f, 12.55f, 19.00f, 12.00f, 19.00f)
                curveTo(11.45f, 19.00f, 11.00f, 18.55f, 11.00f, 18.00f)
                verticalLineTo(13.00f)
                horizontalLineTo(6.00f)
                curveTo(5.45f, 13.00f, 5.00f, 12.55f, 5.00f, 12.00f)
                curveTo(5.00f, 11.45f, 5.45f, 11.00f, 6.00f, 11.00f)
                horizontalLineTo(11.00f)
                verticalLineTo(6.00f)
                curveTo(11.00f, 5.45f, 11.45f, 5.00f, 12.00f, 5.00f)
                curveTo(12.55f, 5.00f, 13.00f, 5.45f, 13.00f, 6.00f)
                verticalLineTo(11.00f)
                horizontalLineTo(18.00f)
                curveTo(18.55f, 11.00f, 19.00f, 11.45f, 19.00f, 12.00f)
                curveTo(19.00f, 12.55f, 18.55f, 13.00f, 18.00f, 13.00f)
                close()
                }
            }
            .build()
    }

    val Build: ImageVector by lazy {
        ImageVector.Builder(name = "Build", defaultWidth = 24.0.dp, defaultHeight = 24.0.dp, viewportWidth = 24.0f, viewportHeight = 24.0f)
            .apply {
                path(fill = SolidColor(Color.Black)) {
                moveTo(12.09f, 2.91f)
                curveTo(10.08f, 0.90f, 7.07f, 0.49f, 4.65f, 1.67f)
                lineTo(8.28f, 5.30f)
                curveTo(8.67f, 5.69f, 8.67f, 6.32f, 8.28f, 6.71f)
                lineTo(6.69f, 8.30f)
                curveTo(6.30f, 8.70f, 5.67f, 8.70f, 5.28f, 8.30f)
                lineTo(1.65f, 4.67f)
                curveTo(0.48f, 7.10f, 0.89f, 10.09f, 2.90f, 12.10f)
                curveTo(4.76f, 13.96f, 7.48f, 14.45f, 9.79f, 13.58f)
                lineTo(17.75f, 21.54f)
                curveTo(18.78f, 22.57f, 20.44f, 22.57f, 21.46f, 21.54f)
                curveTo(22.49f, 20.51f, 22.49f, 18.85f, 21.46f, 17.83f)
                lineTo(13.54f, 9.90f)
                curveTo(14.46f, 7.56f, 13.98f, 4.80f, 12.09f, 2.91f)
                close()
                }
            }
            .build()
    }

    val CheckCircle: ImageVector by lazy {
        ImageVector.Builder(name = "CheckCircle", defaultWidth = 24.0.dp, defaultHeight = 24.0.dp, viewportWidth = 24.0f, viewportHeight = 24.0f)
            .apply {
                path(fill = SolidColor(Color.Black)) {
                moveTo(12.00f, 2.00f)
                curveTo(6.48f, 2.00f, 2.00f, 6.48f, 2.00f, 12.00f)
                curveTo(2.00f, 17.52f, 6.48f, 22.00f, 12.00f, 22.00f)
                curveTo(17.52f, 22.00f, 22.00f, 17.52f, 22.00f, 12.00f)
                curveTo(22.00f, 6.48f, 17.52f, 2.00f, 12.00f, 2.00f)
                close()
                moveTo(9.29f, 16.29f)
                lineTo(5.70f, 12.70f)
                curveTo(5.31f, 12.31f, 5.31f, 11.68f, 5.70f, 11.29f)
                curveTo(6.09f, 10.90f, 6.72f, 10.90f, 7.11f, 11.29f)
                lineTo(10.00f, 14.17f)
                lineTo(16.88f, 7.29f)
                curveTo(17.27f, 6.90f, 17.90f, 6.90f, 18.29f, 7.29f)
                curveTo(18.68f, 7.68f, 18.68f, 8.31f, 18.29f, 8.70f)
                lineTo(10.70f, 16.29f)
                curveTo(10.32f, 16.68f, 9.68f, 16.68f, 9.29f, 16.29f)
                close()
                }
            }
            .build()
    }

    val Close: ImageVector by lazy {
        ImageVector.Builder(name = "Close", defaultWidth = 24.0.dp, defaultHeight = 24.0.dp, viewportWidth = 24.0f, viewportHeight = 24.0f)
            .apply {
                path(fill = SolidColor(Color.Black)) {
                moveTo(18.30f, 5.71f)
                curveTo(17.91f, 5.32f, 17.28f, 5.32f, 16.89f, 5.71f)
                lineTo(12.00f, 10.59f)
                lineTo(7.11f, 5.70f)
                curveTo(6.72f, 5.31f, 6.09f, 5.31f, 5.70f, 5.70f)
                curveTo(5.31f, 6.09f, 5.31f, 6.72f, 5.70f, 7.11f)
                lineTo(10.59f, 12.00f)
                lineTo(5.70f, 16.89f)
                curveTo(5.31f, 17.28f, 5.31f, 17.91f, 5.70f, 18.30f)
                curveTo(6.09f, 18.69f, 6.72f, 18.69f, 7.11f, 18.30f)
                lineTo(12.00f, 13.41f)
                lineTo(16.89f, 18.30f)
                curveTo(17.28f, 18.69f, 17.91f, 18.69f, 18.30f, 18.30f)
                curveTo(18.69f, 17.91f, 18.69f, 17.28f, 18.30f, 16.89f)
                lineTo(13.41f, 12.00f)
                lineTo(18.30f, 7.11f)
                curveTo(18.68f, 6.73f, 18.68f, 6.09f, 18.30f, 5.71f)
                close()
                }
            }
            .build()
    }

    val KeyboardArrowDown: ImageVector by lazy {
        ImageVector.Builder(name = "KeyboardArrowDown", defaultWidth = 24.0.dp, defaultHeight = 24.0.dp, viewportWidth = 24.0f, viewportHeight = 24.0f)
            .apply {
                path(fill = SolidColor(Color.Black)) {
                moveTo(8.12f, 9.29f)
                lineTo(12.00f, 13.17f)
                lineTo(15.88f, 9.29f)
                curveTo(16.27f, 8.90f, 16.90f, 8.90f, 17.29f, 9.29f)
                curveTo(17.68f, 9.68f, 17.68f, 10.31f, 17.29f, 10.70f)
                lineTo(12.70f, 15.29f)
                curveTo(12.31f, 15.68f, 11.68f, 15.68f, 11.29f, 15.29f)
                lineTo(6.70f, 10.70f)
                curveTo(6.31f, 10.31f, 6.31f, 9.68f, 6.70f, 9.29f)
                curveTo(7.09f, 8.91f, 7.73f, 8.90f, 8.12f, 9.29f)
                close()
                }
            }
            .build()
    }

    val KeyboardArrowUp: ImageVector by lazy {
        ImageVector.Builder(name = "KeyboardArrowUp", defaultWidth = 24.0.dp, defaultHeight = 24.0.dp, viewportWidth = 24.0f, viewportHeight = 24.0f)
            .apply {
                path(fill = SolidColor(Color.Black)) {
                moveTo(8.12f, 14.71f)
                lineTo(12.00f, 10.83f)
                lineTo(15.88f, 14.71f)
                curveTo(16.27f, 15.10f, 16.90f, 15.10f, 17.29f, 14.71f)
                curveTo(17.68f, 14.32f, 17.68f, 13.69f, 17.29f, 13.30f)
                lineTo(12.70f, 8.71f)
                curveTo(12.31f, 8.32f, 11.68f, 8.32f, 11.29f, 8.71f)
                lineTo(6.70f, 13.30f)
                curveTo(6.31f, 13.69f, 6.31f, 14.32f, 6.70f, 14.71f)
                curveTo(7.09f, 15.09f, 7.73f, 15.10f, 8.12f, 14.71f)
                close()
                }
            }
            .build()
    }

    val Place: ImageVector by lazy {
        ImageVector.Builder(name = "Place", defaultWidth = 24.0.dp, defaultHeight = 24.0.dp, viewportWidth = 24.0f, viewportHeight = 24.0f)
            .apply {
                path(fill = SolidColor(Color.Black)) {
                moveTo(0.00f, 0.00f)
                horizontalLineTo(24.00f)
                verticalLineTo(24.00f)
                horizontalLineTo(0.00f)
                close()
                moveTo(12.00f, 12.00f)
                curveTo(13.10f, 12.00f, 14.00f, 11.10f, 14.00f, 10.00f)
                curveTo(14.00f, 8.90f, 13.10f, 8.00f, 12.00f, 8.00f)
                curveTo(10.90f, 8.00f, 10.00f, 8.90f, 10.00f, 10.00f)
                curveTo(10.00f, 11.10f, 10.90f, 12.00f, 12.00f, 12.00f)
                close()
                moveTo(12.00f, 2.00f)
                curveTo(16.20f, 2.00f, 20.00f, 5.22f, 20.00f, 10.20f)
                curveTo(20.00f, 13.38f, 17.55f, 17.12f, 12.66f, 21.43f)
                curveTo(12.28f, 21.76f, 11.71f, 21.76f, 11.33f, 21.43f)
                curveTo(6.45f, 17.12f, 4.00f, 13.38f, 4.00f, 10.20f)
                curveTo(4.00f, 5.22f, 7.80f, 2.00f, 12.00f, 2.00f)
                close()
                }
            }
            .build()
    }

    val Send: ImageVector by lazy {
        ImageVector.Builder(name = "Send", defaultWidth = 24.0.dp, defaultHeight = 24.0.dp, viewportWidth = 24.0f, viewportHeight = 24.0f)
            .apply {
                path(fill = SolidColor(Color.Black)) {
                moveTo(3.40f, 20.40f)
                lineTo(20.85f, 12.92f)
                curveTo(21.66f, 12.57f, 21.66f, 11.43f, 20.85f, 11.08f)
                lineTo(3.40f, 3.60f)
                curveTo(2.74f, 3.31f, 2.01f, 3.80f, 2.01f, 4.51f)
                lineTo(2.00f, 9.12f)
                curveTo(2.00f, 9.62f, 2.37f, 10.05f, 2.87f, 10.11f)
                lineTo(17.00f, 12.00f)
                lineTo(2.87f, 13.88f)
                curveTo(2.37f, 13.95f, 2.00f, 14.38f, 2.00f, 14.88f)
                lineTo(2.01f, 19.49f)
                curveTo(2.01f, 20.20f, 2.74f, 20.69f, 3.40f, 20.40f)
                close()
                }
            }
            .build()
    }

    val Settings: ImageVector by lazy {
        ImageVector.Builder(name = "Settings", defaultWidth = 24.0.dp, defaultHeight = 24.0.dp, viewportWidth = 24.0f, viewportHeight = 24.0f)
            .apply {
                path(fill = SolidColor(Color.Black)) {
                moveTo(19.43f, 12.98f)
                curveTo(19.47f, 12.66f, 19.50f, 12.34f, 19.50f, 12.00f)
                curveTo(19.50f, 11.66f, 19.47f, 11.34f, 19.43f, 11.02f)
                lineTo(21.54f, 9.37f)
                curveTo(21.73f, 9.22f, 21.78f, 8.95f, 21.66f, 8.73f)
                lineTo(19.66f, 5.27f)
                curveTo(19.54f, 5.05f, 19.27f, 4.97f, 19.05f, 5.05f)
                lineTo(16.56f, 6.05f)
                curveTo(16.04f, 5.65f, 15.48f, 5.32f, 14.87f, 5.07f)
                lineTo(14.49f, 2.42f)
                curveTo(14.46f, 2.18f, 14.25f, 2.00f, 14.00f, 2.00f)
                horizontalLineTo(10.00f)
                curveTo(9.75f, 2.00f, 9.54f, 2.18f, 9.51f, 2.42f)
                lineTo(9.13f, 5.07f)
                curveTo(8.52f, 5.32f, 7.96f, 5.66f, 7.44f, 6.05f)
                lineTo(4.95f, 5.05f)
                curveTo(4.72f, 4.96f, 4.46f, 5.05f, 4.34f, 5.27f)
                lineTo(2.34f, 8.73f)
                curveTo(2.21f, 8.95f, 2.27f, 9.22f, 2.46f, 9.37f)
                lineTo(4.57f, 11.02f)
                curveTo(4.53f, 11.34f, 4.50f, 11.67f, 4.50f, 12.00f)
                curveTo(4.50f, 12.33f, 4.53f, 12.66f, 4.57f, 12.98f)
                lineTo(2.46f, 14.63f)
                curveTo(2.27f, 14.78f, 2.22f, 15.05f, 2.34f, 15.27f)
                lineTo(4.34f, 18.73f)
                curveTo(4.46f, 18.95f, 4.73f, 19.03f, 4.95f, 18.95f)
                lineTo(7.44f, 17.95f)
                curveTo(7.96f, 18.35f, 8.52f, 18.68f, 9.13f, 18.93f)
                lineTo(9.51f, 21.58f)
                curveTo(9.54f, 21.82f, 9.75f, 22.00f, 10.00f, 22.00f)
                horizontalLineTo(14.00f)
                curveTo(14.25f, 22.00f, 14.46f, 21.82f, 14.49f, 21.58f)
                lineTo(14.87f, 18.93f)
                curveTo(15.48f, 18.68f, 16.04f, 18.34f, 16.56f, 17.95f)
                lineTo(19.05f, 18.95f)
                curveTo(19.28f, 19.04f, 19.54f, 18.95f, 19.66f, 18.73f)
                lineTo(21.66f, 15.27f)
                curveTo(21.78f, 15.05f, 21.73f, 14.78f, 21.54f, 14.63f)
                lineTo(19.43f, 12.98f)
                close()
                moveTo(12.00f, 15.50f)
                curveTo(10.07f, 15.50f, 8.50f, 13.93f, 8.50f, 12.00f)
                curveTo(8.50f, 10.07f, 10.07f, 8.50f, 12.00f, 8.50f)
                curveTo(13.93f, 8.50f, 15.50f, 10.07f, 15.50f, 12.00f)
                curveTo(15.50f, 13.93f, 13.93f, 15.50f, 12.00f, 15.50f)
                close()
                }
            }
            .build()
    }

    val Notifications: ImageVector by lazy {
        ImageVector.Builder(name = "Notifications", defaultWidth = 24.0.dp, defaultHeight = 24.0.dp, viewportWidth = 24.0f, viewportHeight = 24.0f)
            .apply {
                path(fill = SolidColor(Color.Black)) {
                moveTo(12.00f, 22.00f)
                curveTo(13.10f, 22.00f, 14.00f, 21.10f, 14.00f, 20.00f)
                horizontalLineTo(10.00f)
                curveTo(10.00f, 21.10f, 10.89f, 22.00f, 12.00f, 22.00f)
                close()
                moveTo(18.00f, 16.00f)
                verticalLineTo(11.00f)
                curveTo(18.00f, 7.93f, 16.36f, 5.36f, 13.50f, 4.68f)
                verticalLineTo(4.00f)
                curveTo(13.50f, 3.17f, 12.83f, 2.50f, 12.00f, 2.50f)
                curveTo(11.17f, 2.50f, 10.50f, 3.17f, 10.50f, 4.00f)
                verticalLineTo(4.68f)
                curveTo(7.63f, 5.36f, 6.00f, 7.92f, 6.00f, 11.00f)
                verticalLineTo(16.00f)
                lineTo(4.71f, 17.29f)
                curveTo(4.08f, 17.92f, 4.52f, 19.00f, 5.41f, 19.00f)
                horizontalLineTo(18.58f)
                curveTo(19.47f, 19.00f, 19.92f, 17.92f, 19.29f, 17.29f)
                lineTo(18.00f, 16.00f)
                close()
                }
            }
            .build()
    }
}
