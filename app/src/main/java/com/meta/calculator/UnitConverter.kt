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
        ),
        "Давление" to listOf(
            unit("Па", "1"), unit("кПа", "1000"), unit("МПа", "1000000"),
            unit("бар", "100000"), unit("атм", "101325"), unit("psi", "6894.757293168"),
            unit("мм рт. ст.", "133.322387415")
        ),
        "Энергия" to listOf(
            unit("Дж", "1"), unit("кДж", "1000"), unit("кал", "4.184"),
            unit("ккал", "4184"), unit("Вт·ч", "3600"), unit("кВт·ч", "3600000")
        ),
        "Мощность" to listOf(
            unit("Вт", "1"), unit("кВт", "1000"), unit("МВт", "1000000"),
            unit("л.с.", "745.69987158227022")
        ),
        "Частота" to listOf(
            unit("Гц", "1"), unit("кГц", "1000"), unit("МГц", "1000000"),
            unit("ГГц", "1000000000"), unit("об/мин", "0.01666666666666666666666666666666667")
        ),
        "Угол" to listOf(
            unit("рад", "1"), unit("°", "0.0174532925199432957692369076848861"),
            unit("град", "0.0157079632679489661923132169163986"),
            unit("оборот", "6.283185307179586476925286766559005")
        )
    )

    val categories: List<String> get() = definitions.keys.toList()

    fun units(category: String): List<String> =
        definitions[category]?.map { it.symbol } ?: throw IllegalArgumentException("Неизвестная категория")

    fun convert(value: String, category: String, from: String, to: String): String {
        require(value.length <= 64) { "Слишком длинное значение" }
        val normalized = value.trim().replace(',', '.')
        require(normalized.isNotEmpty()) { "Введите значение" }
        require(normalized.matches(Regex("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)"))) {
            "Введите обычное десятичное число без экспоненты"
        }
        val amount = normalized.toBigDecimal()
        require(amount.precision() <= 64 && kotlin.math.abs(amount.scale()) <= 64) {
            "Слишком большая точность значения"
        }
        val categoryUnits = definitions[category] ?: throw IllegalArgumentException("Неизвестная категория")
        val source = categoryUnits.firstOrNull { it.symbol == from }
            ?: throw IllegalArgumentException("Неизвестная исходная единица")
        val target = categoryUnits.firstOrNull { it.symbol == to }
            ?: throw IllegalArgumentException("Неизвестная целевая единица")
        if (from == to) return format(amount)

        val result = if (category == "Частота" && from == "об/мин") {
            amount.divide(bd("60"), mc).multiply(bd("1"))
                .divide(target.factorToBase, mc)
        } else if (category == "Частота" && to == "об/мин") {
            amount.multiply(source.factorToBase, mc).multiply(bd("60"), mc)
        } else if (category == "Угол") {
            val radians = amount.multiply(source.factorToBase, mc)
            radians.divide(target.factorToBase, mc)
        } else if (category == "Температура") {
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
        return format(result)
    }

    private fun format(value: BigDecimal): String {
        val stripped = value.stripTrailingZeros()
        val output = if (stripped.scale() < 0) stripped.setScale(0).toPlainString()
            else stripped.toPlainString()
        require(output.length <= 256) { "Результат слишком велик для отображения" }
        return output
    }
}
