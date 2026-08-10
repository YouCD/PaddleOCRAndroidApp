package com.example.paddleocrapp.ui.screen

import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** 设置页深色配色方案（iOS 风格） */
internal object Sc {
    val background = Color(0xFF0A0A0C)
    val card = Color(0xFF1C1C1E)
    val input = Color(0xFF2C2C2E)
    val textPrimary = Color(0xFFFFFFFF)
    val textSecondary = Color(0xFF8E8E93)
    val brandBlue = Color(0xFF0A84FF)
    val successGreen = Color(0xFF30D158)
    val warningYellow = Color(0xFFFF9F0A)
    val errorRed = Color(0xFFFF453A)
    val highlightBg = Color(0x260A84FF)
    val divider = Color(0xFF38383A)
}

/** 深色输入框配色 */
@Composable
internal fun darkTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Sc.input,
    unfocusedContainerColor = Sc.input,
    focusedTextColor = Sc.textPrimary,
    unfocusedTextColor = Sc.textPrimary,
    cursorColor = Sc.brandBlue,
    focusedBorderColor = Sc.brandBlue,
    unfocusedBorderColor = Sc.divider,
    focusedLabelColor = Sc.textSecondary,
    unfocusedLabelColor = Sc.textSecondary,
    focusedPlaceholderColor = Sc.textSecondary.copy(alpha = 0.6f),
    unfocusedPlaceholderColor = Sc.textSecondary.copy(alpha = 0.6f)
)
