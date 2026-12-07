# MetaCalculator

**Разработчик:** Andarer  
**Платформа:** Android 5.0 (API 21) и выше — целевая совместимость проекта  
**Статус:** активная разработка

MetaCalculator — автономный калькулятор Android. Базовые вычисления работают локально, без обязательного интернета и облачного ИИ.

## Уже есть в development

- Базовый арифметический калькулятор.
- Математический парсер со скобками, приоритетом операций, степенями и научными функциями.
- Инженерная панель с переключением DEG/RAD и сохранением выбора.
- История до 500 расчётов: поиск, закрепление, архив, повтор и JSON-резервная копия.
- Светлая, тёмная и системная темы.
- Автономный конвертер 12 групп величин: длина, масса, площадь, объём, скорость, время, данные, температура, давление, энергия, мощность, частота и угол.
- Ручная проверка обновлений из GitHub Releases и передача APK системному установщику.

Каждый push в `development` запускает unit tests, Android Lint и Debug APK build; CodeQL отдельно анализирует Kotlin и GitHub Actions. Реальная установка и обновление на Android 5.0 пока не подтверждены.

## Лицензия

Проект распространяется по лицензии MIT. См. [LICENSE](LICENSE).

## Каналы

- Release: `com.meta.calculator`
- Debug: `com.meta.calculator.debug`

Обе редакции могут быть установлены параллельно. Обновлять их можно только APK с соответствующим package ID и совместимой подписью.

## Сборка

В репозитории есть Gradle Wrapper 8.2.1. Используй `./gradlew` на Linux/macOS/Termux или `gradlew.bat` на Windows. Команды сборки приведены в [руководстве](docs/INSTALLATION.md).

## Обновления

Источник обновлений — [GitHub Releases](https://github.com/Andarer/meta-calculator/releases), а не папка APK в исходниках и не каждый коммит. Debug prereleases публикуются только при наличии постоянного Debug keystore. Стабильные релизы требуют постоянного Release keystore.

## Документация

- [Функции](docs/FEATURES.md) · [Архитектура](docs/ARCHITECTURE.md) · [Математическое ядро](docs/MATH_ENGINE.md) · [DecimalEngine](docs/DECIMAL_ENGINE.md) · [Конвертер единиц](docs/UNIT_CONVERTER.md) · [Совместимость](docs/COMPATIBILITY.md)
- [Установка и сборка](docs/INSTALLATION.md) · [Обновления](docs/UPDATES.md) · [Подписи](docs/SIGNING.md)
- [Безопасность](docs/SECURITY.md) · [Аудит](docs/AUDIT.md) · [Дорожная карта](docs/ROADMAP.md)
- [Конфиденциальность](docs/PRIVACY.md) · [Темы](docs/THEMES.md) · [Иконки](docs/ICONS.md)
- [История изменений](CHANGELOG.md) · [Участие](CONTRIBUTING.md)

## Ссылки

- [Репозиторий](https://github.com/Andarer/meta-calculator)
- [Все релизы](https://github.com/Andarer/meta-calculator/releases)
- [GitHub Actions](https://github.com/Andarer/meta-calculator/actions)

**Разработчик: Andarer**
