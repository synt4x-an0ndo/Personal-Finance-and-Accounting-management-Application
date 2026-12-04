package com.myhisab.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myhisab.app.domain.engine.ChartSlice
import com.myhisab.app.domain.engine.MoneyAndDate
import com.myhisab.app.domain.engine.MonthlyBarPoint
import com.myhisab.app.ui.theme.DebtAmber
import com.myhisab.app.ui.theme.EmeraldDeep
import com.myhisab.app.ui.theme.EmeraldPrimary
import com.myhisab.app.ui.theme.ExpenseRed
import com.myhisab.app.ui.theme.TransferBlue

private val ChartPalette = listOf(
    EmeraldDeep,
    Color(0xFF2E8B57),
    TransferBlue,
    DebtAmber,
    Color(0xFF6D28D9),
    Color(0xFF0F766E),
    ExpenseRed,
    Color(0xFF546E7A)
)

@Composable
fun MonthlyIncomeExpenseChartCard(
    title: String,
    points: List<MonthlyBarPoint>,
    incomeLabel: String,
    expenseLabel: String
) {
    ChartCardShell(title = title) {
        val maxVal = (points.maxOfOrNull { maxOf(it.incomePoisha, it.expensePoisha) } ?: 0L).coerceAtLeast(100L)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendDot(EmeraldPrimary, incomeLabel)
            LegendDot(ExpenseRed, expenseLabel)
        }
        Spacer(Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val count = points.size.coerceAtLeast(1)
            val groupW = size.width / count
            val barW = (groupW * 0.28f).coerceAtLeast(8f)
            val chartH = size.height - 8f
            points.forEachIndexed { idx, pt ->
                val centerX = idx * groupW + groupW / 2f
                val incH = (pt.incomePoisha.toFloat() / maxVal.toFloat()) * chartH
                val expH = (pt.expensePoisha.toFloat() / maxVal.toFloat()) * chartH
                drawRoundRect(
                    color = EmeraldPrimary,
                    topLeft = Offset(centerX - barW - 2f, chartH - incH),
                    size = Size(barW, incH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = ExpenseRed,
                    topLeft = Offset(centerX + 2f, chartH - expH),
                    size = Size(barW, expH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            points.forEach {
                Text(it.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun SimpleBarChartCard(
    title: String,
    slices: List<ChartSlice>,
    barColor: Color = EmeraldPrimary,
    isBn: Boolean = false
) {
    ChartCardShell(title = title) {
        if (slices.isEmpty() || slices.all { it.valuePoisha == 0L }) {
            Text(
                if (isBn) "এই চার্টের জন্য এখনো কোনো ডাটা নেই।" else "No data for this chart yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val maxVal = slices.maxOf { it.valuePoisha }.coerceAtLeast(100L)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
            ) {
                val groupW = size.width / slices.size
                val barW = (groupW * 0.48f).coerceAtLeast(12f)
                val chartH = size.height - 8f
                slices.forEachIndexed { idx, s ->
                    val h = (s.valuePoisha.toFloat() / maxVal.toFloat()) * chartH
                    val x = idx * groupW + (groupW - barW) / 2f
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, chartH - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                slices.forEach { s ->
                    Text(s.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun DonutBreakdownChartCard(
    title: String,
    slices: List<ChartSlice>,
    isBn: Boolean = false
) {
    ChartCardShell(title = title) {
        if (slices.isEmpty() || slices.sumOf { it.valuePoisha } <= 0L) {
            Text(
                if (isBn) "বিভাগ অনুযায়ী এখনো কোনো ডাটা নেই।" else "No breakdown data available yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val total = slices.sumOf { it.valuePoisha }.toFloat()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Canvas(modifier = Modifier.size(110.dp)) {
                    var startAngle = -90f
                    slices.forEachIndexed { idx, s ->
                        val sweep = (s.valuePoisha.toFloat() / total) * 360f
                        drawArc(
                            color = ChartPalette[idx % ChartPalette.size],
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = true
                        )
                        startAngle += sweep
                    }
                    drawCircle(
                        color = Color.White,
                        radius = size.minDimension * 0.27f
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    slices.take(6).forEachIndexed { idx, s ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(ChartPalette[idx % ChartPalette.size], CircleShape)
                                )
                                Text(
                                    s.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                MoneyAndDate.formatPoisha(s.valuePoisha),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartCardShell(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(9.dp).background(color, CircleShape))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
