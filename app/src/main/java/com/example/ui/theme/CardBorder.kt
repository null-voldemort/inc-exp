package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/** Soft perimeter used by raised clay-style cards across every color theme. */
@Composable
fun cardBorder(): BorderStroke = BorderStroke(
    0.75.dp,
    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f),
)
