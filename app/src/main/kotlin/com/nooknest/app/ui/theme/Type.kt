package com.nooknest.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nooknest.app.R

val GoogleSans = FontFamily(
  Font(R.font.google_sans_regular, FontWeight.Normal),
  Font(R.font.google_sans_medium, FontWeight.Medium),
  Font(R.font.google_sans_semibold, FontWeight.SemiBold),
  Font(R.font.google_sans_bold, FontWeight.Bold),
)

val NooknestTypography = Typography(
  displayLarge = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.Bold,
    fontSize = 48.sp,
    lineHeight = 54.sp,
    letterSpacing = (-1.2).sp,
  ),
  displayMedium = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.Bold,
    fontSize = 40.sp,
    lineHeight = 46.sp,
    letterSpacing = (-1.0).sp,
  ),
  displaySmall = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.Bold,
    fontSize = 34.sp,
    lineHeight = 40.sp,
    letterSpacing = (-0.9).sp,
  ),
  headlineLarge = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.Bold,
    fontSize = 30.sp,
    lineHeight = 36.sp,
    letterSpacing = (-0.7).sp,
  ),
  headlineMedium = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.Bold,
    fontSize = 26.sp,
    lineHeight = 32.sp,
    letterSpacing = (-0.5).sp,
  ),
  headlineSmall = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 22.sp,
    lineHeight = 28.sp,
    letterSpacing = (-0.3).sp,
  ),
  titleLarge = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 19.sp,
    lineHeight = 25.sp,
    letterSpacing = (-0.2).sp,
  ),
  titleMedium = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 16.sp,
    lineHeight = 22.sp,
    letterSpacing = (-0.1).sp,
  ),
  titleSmall = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.sp,
  ),
  bodyLarge = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.Normal,
    fontSize = 15.5.sp,
    lineHeight = 22.sp,
  ),
  bodyMedium = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 20.sp,
  ),
  bodySmall = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.Normal,
    fontSize = 12.5.sp,
    lineHeight = 17.sp,
  ),
  labelLarge = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    lineHeight = 18.sp,
    letterSpacing = 0.sp,
    fontFeatureSettings = "tnum",
  ),
  labelMedium = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.1.sp,
    fontFeatureSettings = "tnum",
  ),
  labelSmall = TextStyle(
    fontFamily = GoogleSans,
    fontWeight = FontWeight.Medium,
    fontSize = 11.5.sp,
    lineHeight = 15.sp,
    letterSpacing = 0.1.sp,
    fontFeatureSettings = "tnum",
  ),
)
