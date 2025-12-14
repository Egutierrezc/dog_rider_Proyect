package com.esteban.paseosdeperros

// Un objeto simple que encapsula toda la lógica para calcular el precio de un paseo.
// Al tenerla aquí, nos aseguramos de que el precio se calcule siempre de la misma forma en toda la app
// y facilitamos futuras actualizaciones de tarifas en un único lugar.
object PriceCalculator {

    // La tarifa base sobre la que se realizan todos los cálculos.
    private const val PRICE_PER_30_MIN = 10000.0

    /**
     * Calcula el precio de un paseo basado en su duración en minutos.
     * La fórmula determina cuántos bloques de 30 minutos caben en la duración total
     * y los multiplica por la tarifa base.
     *
     * @param durationMinutes La duración total del paseo en minutos.
     * @return El precio calculado como un Double. Devuelve 0.0 si la duración es 0 o negativa.
     */
    fun calculate(durationMinutes: Int): Double {
        if (durationMinutes <= 0) return 0.0
        // Se divide por 30.0 para asegurar una división con decimales, permitiendo cálculos para duraciones no exactas (ej: 45 min).
        return (durationMinutes / 30.0) * PRICE_PER_30_MIN
    }
}