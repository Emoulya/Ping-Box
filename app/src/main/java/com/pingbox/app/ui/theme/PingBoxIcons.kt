package com.pingbox.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Satu set ikon garis seragam (stroke 1.5dp, grid 24x24) tanpa emoji di seluruh antarmuka.
 */
object PingBoxIcons {

    private fun strokeIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 20.dp,
        defaultHeight = 20.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private fun ImageVector.Builder.linePath(
        fill: Boolean = false,
        builder: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
    ) {
        path(
            fill = if (fill) SolidColor(Color.Black) else null,
            fillAlpha = 1f,
            stroke = SolidColor(Color.Black),
            strokeAlpha = 1f,
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            strokeLineMiter = 4f,
            pathFillType = PathFillType.NonZero,
            pathBuilder = builder
        )
    }

    val Archive: ImageVector by lazy {
        strokeIcon("Archive") {
            linePath {
                moveTo(3f, 5f)
                lineTo(21f, 5f)
                lineTo(21f, 9f)
                lineTo(3f, 9f)
                close()
            }
            linePath {
                moveTo(5f, 9f)
                lineTo(5f, 19f)
                arcTo(2f, 2f, 0f, false, false, 7f, 21f)
                lineTo(17f, 21f)
                arcTo(2f, 2f, 0f, false, false, 19f, 19f)
                lineTo(19f, 9f)
            }
            linePath {
                moveTo(10f, 13f)
                lineTo(14f, 13f)
            }
        }
    }

    val Apps: ImageVector by lazy {
        strokeIcon("Apps") {
            linePath {
                moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
                moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f); lineTo(14f, 10f); close()
                moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
                moveTo(14f, 14f); lineTo(20f, 14f); lineTo(20f, 20f); lineTo(14f, 20f); close()
            }
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("Settings") {
            linePath {
                moveTo(4f, 7f); lineTo(20f, 7f)
                moveTo(4f, 12f); lineTo(20f, 12f)
                moveTo(4f, 17f); lineTo(20f, 17f)
            }
            linePath {
                moveTo(9f, 5f); lineTo(9f, 9f)
                moveTo(15f, 10f); lineTo(15f, 14f)
                moveTo(10f, 15f); lineTo(10f, 19f)
            }
        }
    }

    val Search: ImageVector by lazy {
        strokeIcon("Search") {
            linePath {
                moveTo(11f, 11f)
                moveTo(18f, 11f)
                arcTo(7f, 7f, 0f, true, true, 4f, 11f)
                arcTo(7f, 7f, 0f, true, true, 18f, 11f)
                moveTo(20f, 20f)
                lineTo(16.2f, 16.2f)
            }
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            linePath {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    val ArrowLeft: ImageVector by lazy {
        strokeIcon("ArrowLeft") {
            linePath {
                moveTo(19f, 12f); lineTo(5f, 12f)
                moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("ChevronRight") {
            linePath {
                moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
            }
        }
    }

    val Pin: ImageVector by lazy {
        strokeIcon("Pin") {
            linePath {
                moveTo(12f, 17f); lineTo(12f, 22f)
                moveTo(5f, 17f); lineTo(19f, 17f)
                moveTo(17f, 17f); lineTo(15.5f, 10f); lineTo(17f, 4f)
                lineTo(7f, 4f); lineTo(8.5f, 10f); lineTo(7f, 17f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash") {
            linePath {
                moveTo(4f, 6f); lineTo(20f, 6f)
                moveTo(9f, 6f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 6f)
                moveTo(6f, 6f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 6f)
                moveTo(10f, 10f); lineTo(10f, 16f)
                moveTo(14f, 10f); lineTo(14f, 16f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            linePath {
                moveTo(9f, 9f); lineTo(20f, 9f); lineTo(20f, 20f); lineTo(9f, 20f); close()
                moveTo(5f, 15f); lineTo(4f, 15f); lineTo(4f, 4f); lineTo(15f, 4f); lineTo(15f, 5f)
            }
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            linePath {
                moveTo(5f, 12f); lineTo(10f, 17f); lineTo(19f, 7f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        strokeIcon("Lock") {
            linePath {
                moveTo(5f, 11f); lineTo(19f, 11f); lineTo(19f, 20f); lineTo(5f, 20f); close()
                moveTo(8f, 11f); lineTo(8f, 7f)
                arcTo(4f, 4f, 0f, false, true, 16f, 7f)
                lineTo(16f, 11f)
            }
        }
    }

    val ShieldCheck: ImageVector by lazy {
        strokeIcon("ShieldCheck") {
            linePath {
                moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 12f)
                curveTo(19f, 16.5f, 15.8f, 19.8f, 12f, 21f)
                curveTo(8.2f, 19.8f, 5f, 16.5f, 5f, 12f)
                lineTo(5f, 6f); close()
                moveTo(9f, 12f); lineTo(11f, 14f); lineTo(15f, 10f)
            }
        }
    }

    val ShieldAlert: ImageVector by lazy {
        strokeIcon("ShieldAlert") {
            linePath {
                moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 12f)
                curveTo(19f, 16.5f, 15.8f, 19.8f, 12f, 21f)
                curveTo(8.2f, 19.8f, 5f, 16.5f, 5f, 12f)
                lineTo(5f, 6f); close()
                moveTo(12f, 9f); lineTo(12f, 13f)
                moveTo(12f, 16.2f); lineTo(12f, 16.6f)
            }
        }
    }

    val Calendar: ImageVector by lazy {
        strokeIcon("Calendar") {
            linePath {
                moveTo(4f, 6f); lineTo(20f, 6f); lineTo(20f, 20f); lineTo(4f, 20f); close()
                moveTo(8f, 3f); lineTo(8f, 7f)
                moveTo(16f, 3f); lineTo(16f, 7f)
                moveTo(4f, 10f); lineTo(20f, 10f)
            }
        }
    }

    val Filter: ImageVector by lazy {
        strokeIcon("Filter") {
            linePath {
                moveTo(3f, 5f); lineTo(21f, 5f); lineTo(14f, 13f)
                lineTo(14f, 19f); lineTo(10f, 21f); lineTo(10f, 13f); close()
            }
        }
    }

    val ExternalLink: ImageVector by lazy {
        strokeIcon("ExternalLink") {
            linePath {
                moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f)
                moveTo(10f, 14f); lineTo(20f, 4f)
                moveTo(18f, 13f); lineTo(18f, 19f); lineTo(5f, 19f); lineTo(5f, 6f); lineTo(11f, 6f)
            }
        }
    }

    val MessageSquare: ImageVector by lazy {
        strokeIcon("MessageSquare") {
            linePath {
                moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 16f); lineTo(9f, 16f)
                lineTo(4f, 20f); close()
            }
        }
    }
}
