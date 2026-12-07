package com.meta.calculator

import org.junit.Assert.assertEquals
import org.junit.Test

class UnitConverterTest {
    @Test fun convertsMetricLength() {
        assertEquals("1000", UnitConverter.convert("1", "Длина", "км", "м"))
        assertEquals("2.5", UnitConverter.convert("250", "Длина", "см", "м"))
    }

    @Test fun convertsMassAndArea() {
        assertEquals("1000", UnitConverter.convert("1", "Масса", "кг", "г"))
        assertEquals("10000", UnitConverter.convert("1", "Площадь", "га", "м²"))
    }

    @Test fun convertsVolumeAndSpeed() {
        assertEquals("1000", UnitConverter.convert("1", "Объём", "м³", "л"))
        assertEquals("36", UnitConverter.convert("10", "Скорость", "м/с", "км/ч"))
    }

    @Test fun convertsDigitalUnitsWithDecimalAndBinaryPrefixes() {
        assertEquals("1000", UnitConverter.convert("1", "Данные", "кБ", "Б"))
        assertEquals("1024", UnitConverter.convert("1", "Данные", "КиБ", "Б"))
    }

    @Test fun convertsTemperatureInBothDirections() {
        assertEquals("0", UnitConverter.convert("32", "Температура", "°F", "°C"))
        assertEquals("212", UnitConverter.convert("100", "Температура", "°C", "°F"))
        assertEquals("273.15", UnitConverter.convert("0", "Температура", "°C", "K"))
    }

    @Test fun convertsPressureEnergyPowerAndFrequency() {
        assertEquals("100000", UnitConverter.convert("1", "Давление", "бар", "Па"))
        assertEquals("3600000", UnitConverter.convert("1", "Энергия", "кВт·ч", "Дж"))
        assertEquals("1000", UnitConverter.convert("1", "Мощность", "кВт", "Вт"))
        assertEquals("60", UnitConverter.convert("3600", "Частота", "об/мин", "Гц"))
        assertEquals("60", UnitConverter.convert("1", "Частота", "Гц", "об/мин"))
        assertEquals("60000", UnitConverter.convert("1", "Частота", "кГц", "об/мин"))
    }

    @Test fun convertsAngles() {
        assertEquals("3.141592653589793238462643383279498", UnitConverter.convert("180", "Угол", "°", "рад"))
    }

    @Test fun acceptsCommaDecimalSeparator() {
        assertEquals("1.5", UnitConverter.convert("150", "Длина", "см", "м"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsScientificNotationToPreventHugeExpandedValues() {
        UnitConverter.convert("1e999999999", "Длина", "м", "км")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownUnit() {
        UnitConverter.convert("1", "Длина", "метр неизвестный", "м")
    }
}
