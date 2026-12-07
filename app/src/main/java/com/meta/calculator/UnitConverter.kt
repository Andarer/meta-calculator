package com.meta.calculator

import java.math.BigDecimal
import java.math.MathContext

data class UnitDefinition(
    val symbol: String,
    val factorToBase: BigDecimal,
    val offsetToBase: BigDecimal = BigDecimal.ZERO
)

object UnitConverter {
    private val mc = MathContext.DECIMAL128
    private fun bd(value: String) = BigDecimal(value)
    private fun unit(symbol: String, factor: String, offset: String = "0") =
        UnitDefinition(symbol, bd(factor), bd(offset))

    private val definitions: Map<String, List<UnitDefinition>> = linkedMapOf(
        "Длина" to listOf(
            unit("м", "1"), unit("км", "1000"), unit("см", "0.01"), unit("мм", "0.001"),
            unit("мили", "1609.344"), unit("ярды", "0.9144"), unit("футы", "0.3048"), unit("дюймы", "0.0254")
        ),
        "Масса" to listOf(
            unit("кг", "1"), unit("г", "0.001"), unit("мг", "0.000001"), unit("т", "1000"),
            unit("фунты", "0.45359237"), unit("унции", "0.028349523125")
        ),
        "Площадь" to listOf(
            unit("м²", "1"), unit("км²", "1000000"), unit("см²", "0.0001"),
            unit("га", "10000"), unit("акры", "4046.8564224"), unit("фут²", "0.09290304")
        ),
        "Объём" to listOf(
            unit("л", "1"), unit("мл", "0.001"), unit("м³", "1000"), unit("галлон US", "3.785411784")
        ),
        "Скорость" to listOf(
            unit("м/с", "1"), unit("км/ч", "0.2777777777777777777777777777777778"),
            unit("миль/ч", "0.44704"), unit("узлы", "0.5144444444444444444444444444444444")
        ),
        "Время" to listOf(
            unit("с", "1"), unit("мин", "60"), unit("ч", "3600"), unit("сутки", "86400")
        ),
        "Данные" to listOf(
            unit("Б", "1"), unit("кБ", "1000"), unit("МБ", "1000000"), unit("ГБ", "1000000000"),
            unit("КиБ", "1024"), unit("МиБ", "1048576"), unit("ГиБ", "1073741824")
        ),
        "Температура" to listOf(
            unit("°C", "1"), unit("°F", "1"), unit("K", "1")
        )
    )

    val categories: List<String> get() = definitions.keys.toList()

    fun units(category: String): List<String> =
        definitions[category]?.map { it.symbol } ?: throw IllegalArgumentException("Неизвестная категория")

    fun convert(value: String, category: String, from: String, to: String): String {
        require(value.length <= 64) { "Слишком длинное значение" }
        val normalized = value.trim().replace(',', '.')
        require(normalized.isNotEmpty()) { "Введите значение" }
        val amount = normalized.toBigDecimal()
        val categoryUnits = definitions[category] ?: throw IllegalArgumentException("Неизвестная категория")
        val source = categoryUnits.firstOrNull { it.symbol == from }
            ?: throw IllegalArgumentException("Неизвестная исходная единица")
        val target = categoryUnits.firstOrNull { it.symbol == to }
            ?: throw IllegalArgumentException("Неизвестная целевая единица")

        val result = if (category == "Температура") {
            val celsius = when (from) {
                "°C" -> amount
                "°F" -> amount.subtract(bd("32")).multiply(bd("5"), mc).divide(bd("9"), mc)
                "K" -> amount.subtract(bd("273.15"))
                else -> throw IllegalArgumentException("Неизвестная шкала температуры")
            }
            when (to) {
                "°C" -> celsius
                "°F" -> celsius.multiply(bd("9"), mc).divide(bd("5"), mc).add(bd("32"))
                "K" -> celsius.add(bd("273.15"))
                else -> throw IllegalArgumentException("Неизвестная шкала температуры")
            }
        } else {
            val base = amount.multiply(source.factorToBase, mc).add(source.offsetToBase, mc)
            base.subtract(target.offsetToBase, mc).divide(target.factorToBase, mc)
        }
        val stripped = result.stripTrailingZeros()
        return if (stripped.scale() < 0) stripped.setScale(0).toPlainString()
            else stripped.toPlainString()
    }
}
