package com.vanya.player.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vanya.player.R
import com.vanya.player.data.Library

/** Три темы оформления. */
enum class LookId(val title: String, val tagline: String) {
    IVORY("Слоновая кость", "Тихая, книжная, с засечками"),
    GLASS("Стекло", "Прозрачные панели поверх обложки"),
    EXPRESSIVE("Экспрессив", "Крупные формы и живое движение"),
}

object LookState {
    val current = mutableStateOf(LookId.EXPRESSIVE)

    fun load() {
        current.value = try {
            LookId.valueOf(Library.getString("look", LookId.EXPRESSIVE.name))
        } catch (_: Exception) {
            LookId.EXPRESSIVE
        }
    }

    fun set(id: LookId) {
        current.value = id
        Library.putString("look", id.name)
    }
}

val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
    Font(R.font.manrope_extrabold, FontWeight.ExtraBold),
)

val Playfair = FontFamily(
    Font(R.font.playfair_regular, FontWeight.Normal),
    Font(R.font.playfair_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.playfair_semibold, FontWeight.SemiBold),
)

val Unbounded = FontFamily(
    Font(R.font.unbounded_medium, FontWeight.Medium),
    Font(R.font.unbounded_bold, FontWeight.Bold),
)

/** Размеры и повадки темы — то, что отличает темы помимо цвета. */
class Look(
    val id: LookId,
    /** Карточки и панели. */
    val cardCorner: Dp,
    /** Обложка в строке списка. */
    val artCorner: Dp,
    /** Большая обложка в плеере и на экране книги. */
    val heroCorner: Dp,
    val chipCorner: Dp,
    val buttonCorner: Dp,
    /** Прозрачные панели и размытая обложка на фоне. */
    val glass: Boolean,
    /** Волнистый прогресс при воспроизведении. */
    val wavy: Boolean,
    /** Кнопка Play в форме «печенья», которая меняет форму. */
    val cookiePlay: Boolean,
    /** Тонкие линии между строками и цветной градиент не нужен. */
    val editorial: Boolean,
) {
    val cardShape: Shape get() = RoundedCornerShape(cardCorner)
    val artShape: Shape get() = RoundedCornerShape(artCorner)
    val heroShape: Shape get() = RoundedCornerShape(heroCorner)
    val chipShape: Shape get() = RoundedCornerShape(chipCorner)
    val buttonShape: Shape get() = RoundedCornerShape(buttonCorner)

    companion object {
        fun of(id: LookId): Look = when (id) {
            LookId.IVORY -> Look(
                id, cardCorner = 14.dp, artCorner = 6.dp, heroCorner = 12.dp, chipCorner = 10.dp,
                buttonCorner = 14.dp, glass = false, wavy = false, cookiePlay = false, editorial = true,
            )
            LookId.GLASS -> Look(
                id, cardCorner = 28.dp, artCorner = 16.dp, heroCorner = 30.dp, chipCorner = 999.dp,
                buttonCorner = 999.dp, glass = true, wavy = false, cookiePlay = false, editorial = false,
            )
            LookId.EXPRESSIVE -> Look(
                id, cardCorner = 32.dp, artCorner = 20.dp, heroCorner = 44.dp, chipCorner = 16.dp,
                buttonCorner = 26.dp, glass = false, wavy = true, cookiePlay = true, editorial = false,
            )
        }
    }
}

val LocalLook = compositionLocalOf { Look.of(LookId.EXPRESSIVE) }

val GlassWhite = Color.White

/** Цвет панели: у «Стекла» — полупрозрачный, у остальных — тональный. */
@Composable
fun Look.panelColor(): Color =
    if (glass) GlassWhite.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surfaceContainer

@Composable
fun Look.panelBorder(): BorderStroke? = when {
    glass -> BorderStroke(1.dp, GlassWhite.copy(alpha = 0.16f))
    editorial -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    else -> null
}
