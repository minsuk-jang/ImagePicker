package com.jms.imagePicker.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Layout of the picker's grid.
 *
 * @param columns Cells per row. Must be at least 1.
 * @param spacing Space between cells, both across and down.
 * @param dateUnit How media are grouped under date headers, when the screen draws them.
 * @param stickyDateHeader Whether the current date header stays pinned at the top while scrolling.
 */
@Immutable
data class GridConfig(
    val columns: Int = 3,
    val spacing: Dp = 3.dp,
    val dateUnit: DateUnit = DateUnit.Day,
    val stickyDateHeader: Boolean = true,
) {
    init {
        require(columns >= 1) { "columns must be at least 1" }
    }
}
