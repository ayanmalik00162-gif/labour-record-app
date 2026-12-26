package com.madni.labourrecord.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.madni.labourrecord.R
import com.madni.labourrecord.domain.model.AppLanguage
import com.madni.labourrecord.domain.model.ThemeMode

// Official Labour Record Brand Palette — Dark Green & White with warm construction Gold accent
val BrandDarkGreen = Color(0xFF1B4332)
val BrandForestGreen = Color(0xFF2D6A4F)
val BrandEmerald = Color(0xFF40916C)
val BrandMint = Color(0xFFD8F3DC)
val BrandMintSoft = Color(0xFFE9F5EC)
val BrandGold = Color(0xFFF4A261)
val BrandGoldDark = Color(0xFFE07A2A)
val BrandSurfaceWhite = Color(0xFFF7FAF8)
val BrandPureWhite = Color(0xFFFFFFFF)
val BrandRed = Color(0xFFC62828)
val BrandRedSoft = Color(0xFFFDECEA)
val BrandAmber = Color(0xFFED8936)
val BrandBlue = Color(0xFF1D6FA5)
val BrandBlueSoft = Color(0xFFE6F2FA)

private val LightColors = lightColorScheme(
    primary = BrandDarkGreen,
    onPrimary = Color.White,
    primaryContainer = BrandMint,
    onPrimaryContainer = BrandDarkGreen,
    secondary = BrandForestGreen,
    onSecondary = Color.White,
    secondaryContainer = BrandMintSoft,
    onSecondaryContainer = BrandDarkGreen,
    tertiary = BrandGold,
    onTertiary = Color(0xFF2C1600),
    background = BrandSurfaceWhite,
    onBackground = Color(0xFF11221A),
    surface = BrandPureWhite,
    onSurface = Color(0xFF11221A),
    surfaceVariant = Color(0xFFEBF2ED),
    onSurfaceVariant = Color(0xFF41594D),
    outline = Color(0xFFCBD8D0),
    outlineVariant = Color(0xFFE2EBE5),
    error = BrandRed,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF74C69D),
    onPrimary = Color(0xFF0A2A1C),
    primaryContainer = BrandForestGreen,
    onPrimaryContainer = BrandMint,
    secondary = Color(0xFF52B788),
    onSecondary = Color(0xFF082216),
    secondaryContainer = Color(0xFF1E3F31),
    onSecondaryContainer = Color(0xFFD8F3DC),
    tertiary = BrandGold,
    onTertiary = Color(0xFF2B1600),
    background = Color(0xFF0D1712),
    onBackground = Color(0xFFE8F1EC),
    surface = Color(0xFF14231C),
    onSurface = Color(0xFFE8F1EC),
    surfaceVariant = Color(0xFF1D3127),
    onSurfaceVariant = Color(0xFFA9C2B5),
    outline = Color(0xFF335143),
    outlineVariant = Color(0xFF243B30),
    error = Color(0xFFEF9A9A),
    onError = Color(0xFF4B0A0A)
)

val UrduFontFamily = FontFamily(
    Font(R.font.urdu_regular, FontWeight.Normal),
    Font(R.font.urdu_regular, FontWeight.Medium),
    Font(R.font.urdu_bold, FontWeight.SemiBold),
    Font(R.font.urdu_bold, FontWeight.Bold)
)

private fun buildTypography(isUrdu: Boolean): Typography {
    val family = if (isUrdu) UrduFontFamily else FontFamily.SansSerif
    val lineBoost = if (isUrdu) 4 else 0
    return Typography(
        headlineLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = (26).sp,
            lineHeight = (34 + lineBoost).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = (30 + lineBoost).sp
        ),
        titleLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = 19.sp,
            lineHeight = (26 + lineBoost).sp
        ),
        titleMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = (22 + lineBoost).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = (22 + lineBoost).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = 13.5.sp,
            lineHeight = (19 + lineBoost).sp
        ),
        labelLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = (19 + lineBoost).sp
        ),
        labelMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = (16 + lineBoost).sp
        ),
        labelSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = (14 + lineBoost).sp
        )
    )
}

@Composable
fun LabourRecordTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    language: AppLanguage = AppLanguage.ENGLISH,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (darkTheme) DarkColors else LightColors
    val strings = stringsFor(language)
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides layoutDirection
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = buildTypography(language.isRtl),
            content = content
        )
    }
}
