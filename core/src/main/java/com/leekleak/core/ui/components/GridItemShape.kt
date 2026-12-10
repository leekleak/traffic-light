package com.leekleak.core.ui.components

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape

@Composable
fun gridItemShape(
    index: Int,
    count: Int,
    columns: Int,
    small: CornerBasedShape = MaterialTheme.shapes.small,
    large: CornerBasedShape = MaterialTheme.shapes.large,
    hasNeighborAbove: Boolean = false,
): Shape {
    val column = index % columns
    val hasStart = column > 0
    val hasEnd = column < columns - 1 && index + 1 < count
    val hasAbove = hasNeighborAbove || index >= columns
    val hasBelow = index + columns < count

    return small.copy(
        topStart = if (!hasAbove && !hasStart) large.topStart else small.topStart,
        topEnd = if (!hasAbove && !hasEnd) large.topEnd else small.topEnd,
        bottomEnd = if (!hasBelow && !hasEnd) large.bottomEnd else small.bottomEnd,
        bottomStart = if (!hasBelow && !hasStart) large.bottomStart else small.bottomStart,
    )
}
