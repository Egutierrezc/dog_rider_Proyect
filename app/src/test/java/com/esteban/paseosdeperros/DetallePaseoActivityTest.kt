package com.esteban.paseosdeperros

import org.junit.Assert.assertEquals
import org.junit.Test

class DetallePaseoActivityTest {

    // La prueba ahora se centra en el PriceCalculator.
    // Ya no duplicamos la lógica aquí.

    @Test
    fun `calculatePrice for 60 minutes walk`() {
        // Preparación
        val durationMinutes = 60

        // Actuación: Se llama al calculador central.
        val calculatedPrice = PriceCalculator.calculate(durationMinutes)

        // Aserción
        assertEquals(20000.0, calculatedPrice, 0.0)
    }

    @Test
    fun `calculatePrice for 90 minutes walk`() {
        // Preparación
        val durationMinutes = 90

        // Actuación
        val calculatedPrice = PriceCalculator.calculate(durationMinutes)

        // Aserción
        assertEquals(30000.0, calculatedPrice, 0.0)
    }

     @Test
    fun `calculatePrice for 30 minutes walk`() {
        // Preparación
        val durationMinutes = 30

        // Actuación
        val calculatedPrice = PriceCalculator.calculate(durationMinutes)

        // Aserción
        assertEquals(10000.0, calculatedPrice, 0.0)
    }

    @Test
    fun `calculatePrice for 0 minutes should be 0`() {
        // Preparación
        val durationMinutes = 0

        // Actuación
        val calculatedPrice = PriceCalculator.calculate(durationMinutes)

        // Aserción
        assertEquals(0.0, calculatedPrice, 0.0)
    }
}