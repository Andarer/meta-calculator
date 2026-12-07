# Архитектура

## Принципы
Offline-first; Android 5.0/API 21+; модульность; тестируемая математика; расширяемость.

## Слои
1. Presentation — экраны, Compose UI, состояние и навигация.
2. Domain — выражения, вычисления, формулы и правила.
3. Data — история, настройки, архивы и локальный кэш.
4. Integrations — курсы валют, GitHub Releases, импорт и локальное распознавание.

## Домены
calculator, scientific, solver, converter, history, themes, settings, updater, scan, export.

Структура вводится постепенно. Не создавать пустые модули только ради структуры.
