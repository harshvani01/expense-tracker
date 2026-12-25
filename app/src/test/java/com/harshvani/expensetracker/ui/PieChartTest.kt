package com.harshvani.expensetracker.ui

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PieChartTest {

    /** Half of the circle on the right, then two quarters going up on the left. */
    private val slices = slicesOf(listOf(50_00, 25_00, 25_00))

    @Test
    fun `slices go clockwise from the top`() {
        assertEquals(listOf(Slice(0f, 180f), Slice(180f, 90f), Slice(270f, 90f)), slices)
    }

    @Test
    fun `a tap finds the slice under it`() {
        assertEquals(0, slices.indexAt(Offset(1f, -50f), radius = 100f))
        assertEquals(0, slices.indexAt(Offset(50f, 0f), radius = 100f))
        assertEquals(1, slices.indexAt(Offset(-50f, 50f), radius = 100f))
        assertEquals(2, slices.indexAt(Offset(-50f, -50f), radius = 100f))
        assertEquals(2, slices.indexAt(Offset(-1f, -50f), radius = 100f))
    }

    @Test
    fun `a tap next to the circle finds nothing`() {
        assertNull(slices.indexAt(Offset(-90f, -90f), radius = 100f))
    }

    @Test
    fun `narrow slices are turned to the right`() {
        val slices = slicesOf(listOf(90_00, 5_00, 5_00))
        assertEquals(1, slices.indexAt(Offset(50f, -5f), radius = 100f))
        assertEquals(2, slices.indexAt(Offset(50f, 5f), radius = 100f))
        assertEquals(0, slices.indexAt(Offset(50f, -50f), radius = 100f))
        assertEquals(0, slices.indexAt(Offset(50f, 50f), radius = 100f))
    }

    @Test
    fun `only emojis that are too close are moved apart`() {
        assertEquals(listOf(-4.5f, 5.5f, 50f), spread(listOf(0f, 1f, 50f), gap = 10f))
    }
}
