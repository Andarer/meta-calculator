# Технический аудит MetaCalculator

Дата: 2026-12-07  
Рабочая ветка: `development`  
Основная ветка: `main` (не изменялась)  
Последний проверенный commit: `fe1ece119e082253f2e0f8f774a68f7340c499af`

## Реализовано в development

- Базовый калькулятор с локальными вычислениями.
- DecimalEngine: точные десятичные сложение/вычитание/умножение, деление DECIMAL128.
- UnitConverter: 12 групп величин с автономной конвертацией.
- Вычислительный парсер вынесен в отдельный `MathEngine.kt`, не зависящий от Android и Compose.
- Поддерживаются приоритет операций, скобки, унарные знаки, степени, неявное умножение, константы pi/e и научные функции.
- Переключение DEG/RAD; выбор сохраняется между запусками.
- Обратные тригонометрические функции возвращают значение в выбранной угловой мере.
- Контекстный процент для простых сложений/вычитаний.
- JVM-тесты для операций, функций, процентов, ограничений выражения и режимов углов.
- История до 500 расчётов: закрепление, архив, поиск, повтор, удаление, подтверждаемая очистка, JSON-экспорт/импорт и миграция старого формата.
- Светлая, тёмная и системная темы.
- Встроенный updater GitHub Releases: разделение каналов, package ID/versionCode, schema, release tag URL, ограничение размера, ручная проверка каждого HTTPS redirect, SHA-256 и передача системному Android Installer.
- Исправлены динамические строки package URI и FileProvider authority: теперь используются реальные значения packageName, а не буквальные шаблоны.
- Android Manifest: закрытый FileProvider, запрет cleartext, Auto Backup отключён, минимальные необходимые permissions.
- Gradle Wrapper 8.2.1 с официальной SHA-256 дистрибутива.
- Dependabot и CodeQL для Kotlin и GitHub Actions.
- Actions закреплены по commit SHA; build jobs read-only, право contents:write выделено publish jobs.
- Добавлена лицензия MIT.

## Подтверждённые проверки последней пачки

Commit: `fe1ece119e082253f2e0f8f774a68f7340c499af`

### Debug CI run #48

- Unit tests — success.
- Android Lint — success.
- Debug APK build — success.
- SHA-256 generation — success.
- Actions artifact upload — success.
- Artifact: `debug-release-files`, размер около 8.2 MB.
- Постоянный Debug keystore отсутствует: манифест обновления и публикация Debug prerelease пропущены.

Run: https://github.com/Andarer/meta-calculator/actions/runs/47848319098

### CodeQL run #9

- GitHub Actions analysis — success.
- Kotlin build for CodeQL — success.
- CodeQL analysis — success.

Run: https://github.com/Andarer/meta-calculator/actions/runs/47848319049

Успешное выполнение CodeQL подтверждает, что анализ завершился, но не означает автоматически нулевое число findings. Их нужно отдельно просматривать в GitHub Security → Code scanning.

## Открытые риски и действия владельца

### Подписи и публикация

- Debug keystore не добавлен в GitHub Actions Secrets; APK пока выдаётся как Actions artifact, а не как update prerelease.
- Release keystore и секреты Release нужно добавить до первого стабильного выпуска.
- Потеря или замена ключа подписи блокирует обычное обновление поверх уже установленного приложения.
- SHA-256 из того же релиза не является независимой подписью издателя; Android проверяет сертификат APK.
- Старые Debug Releases без update.json updater пропускает.

### GitHub

- Branch protection отсутствует для `main` и `development`.
- `development` опережает `main` на 60 коммитов и не отстаёт; `main` не изменялась в этой работе.
- 2FA, recovery codes, GitHub Secrets и сторонние GitHub App permissions нельзя подтвердить по публичному дереву.

### Android и продукт

- Android 5.0/API 21 runtime install/update ещё не проверены на эмуляторе или устройстве.
- Release workflow ещё не проверен реальным тегом и постоянным Release keystore.
- Updater запускается вручную; фоновой периодической проверки пока нет.
- REQUEST_INSTALL_PACKAGES требует учёта политики Google Play.
- Базовая арифметика переведена на DecimalEngine; научные функции и степени остаются на Double. Финансовый режим с настраиваемой валютной точностью ещё не реализован.
- Не реализованы валютный кэш, уравнения, OCR, импорт документов и 12 календарных тем. Переносимый backup истории реализован через JSON.

## Перед слиянием в main

1. Настроить постоянные Debug/Release keystore и проверить обновление каждого канала.
2. Включить branch protection на main и development.
3. Проверить Android 5.0/API 21 и актуальную версию Android.
4. Просмотреть CodeQL findings и GitHub Security alerts.
5. Проверить Release workflow реальным тегом.
6. Подготовить Pull Request; main не менять напрямую.
