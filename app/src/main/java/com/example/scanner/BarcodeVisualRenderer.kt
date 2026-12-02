package com.example.scanner

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily

/**
 * Renders a crisp high-contrast warehouse barcode label card for visual verification.
 */
@Composable
fun BarcodeLabelCard(
    barcode: String,
    productName: String,
    modifier: Modifier = Modifier
) {
    val barWeights = remember(barcode) { generateDeterministicBars(barcode) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = productName,
            style = MaterialTheme.typography.labelLarge,
            color = Color(0xFF0F172A),
            maxLines = 1,
            textAlign = TextAlign.Center
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 8.dp)
                .height(54.dp)
        ) {
            val totalUnits = barWeights.sum().toFloat().coerceAtLeast(1f)
            val unitWidth = size.width / totalUnits
            var currentX = 0f
            barWeights.forEachIndexed { index, widthUnits ->
                val w = widthUnits * unitWidth
                if (index % 2 == 0) {
                    drawRect(
                        color = Color(0xFF0F172A),
                        topLeft = Offset(currentX, 0f),
                        size = Size(w, size.height)
                    )
                }
                currentX += w
            }
        }

        Text(
            text = barcode,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            letterSpacing = 2.sp,
            color = Color(0xFF0F172A),
            textAlign = TextAlign.Center
        )
    }
}

private fun generateDeterministicBars(code: String): List<Int> {
    val bars = mutableListOf(2, 1, 1, 2, 1, 2) // Start guard
    val safeCode = code.ifBlank { "000000" }
    safeCode.forEach { ch ->
        val v = ch.code
        bars += ((v % 3) + 1)
        bars += (((v / 3) % 2) + 1)
        bars += (((v / 7) % 3) + 1)
        bars += (((v / 11) % 2) + 1)
    }
    bars += listOf(2, 1, 1, 1, 2, 2) // Stop guard
    return bars
}
