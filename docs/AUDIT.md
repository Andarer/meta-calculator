# Технический аудит MetaCalculator

Дата: 2026-12-07  
Рабочая ветка: `development`  
Основная ветка: `main` (не изменялась)  
Проверенный исходный commit для CI/CodeQL: `a96c0a65a6c95d3ce03f0ddbefad3dd01f131255`

## Состояние проекта

- Базовый калькулятор с локальными вычислениями.
- DecimalEngine: точные десятичные сложение/вычитание/умножение, деление DECIMAL128.
- UnitConverter: 13 групп величин с автономной конвертацией.
- MathEngine отделён от Android/Compose; поддерживаются приоритет операций, скобки, унарные знаки, степени, неявное умножение, pi/e и научные функции.
- Переключение DEG/RAD; выбор сохраняется между запусками.
- История до 500 расчётов: закрепление, архив, поиск, повтор, удаление, JSON-экспорт/импорт и миграция старого формата.
- Светлая, тёмная и системная темы.
- Updater GitHub Releases: разделение каналов, проверка package ID/versionCode/schema, HTTPS redirect allowlist, ограничение размеров, SHA-256 и передача APK системному Android Installer.
- Launcher icon добавлена отдельной пачкой после CI-проверки базового исходного commit: векторный fallback API 21+, adaptive icon API 26+, monochrome layer.
- Manifest: закрытый FileProvider, запрет cleartext, Auto Backup отключён, минимальные permissions.
- Gradle Wrapper 8.2.1 с SHA-256 дистрибутива; Dependabot и CodeQL для Kotlin и GitHub Actions.
- GitHub Actions actions закреплены по commit SHA; build jobs read-only, право `contents:write` выделено publish jobs.

## Проверки GitHub Actions

### Debug CI run #62

Commit: `a96c0a65a6c95d3ce03f0ddbefad3dd01f131255`

- Unit tests — success.
- Android Lint — success.
- Debug APK build — success.
- SHA-256 generation — success.
- Actions artifact upload — success.
- Artifact `debug-release-files`: 8,239,722 bytes.
- Постоянный Debug keystore не настроен: шаг update manifest пропущен, publish job skipped. Это ожидаемое поведение текущей конфигурации, не сбой сборки.

Run: https://github.com/Andarer/meta-calculator/actions/runs/47857728084

### CodeQL run #23

- Kotlin build и CodeQL analysis — success.
- GitHub Actions CodeQL analysis — success.

Run: https://github.com/Andarer/meta-calculator/actions/runs/47857728245

Успешный workflow означает, что анализ завершился. Он не равен подтверждению нулевого количества findings: результаты и Dependabot alerts нужно отдельно просматривать в GitHub Security.

## Аудит CI/CD и найденные недочёты

Исправлено в текущей пачке:
- В AndroidManifest подключена иконка приложения. Ранее в Manifest не было `android:icon`, поэтому launcher resources не отображались как иконка приложения.
- Устранена устаревшая документация аудита: предыдущий commit, номер CI, количество коммитов и перечень функций не соответствовали последней проверке.
- Исправлен CHANGELOG: несколько одинаковых заголовков Unreleased объединены; буквальная последовательность `\\n` удалена.

Проверено:
- Debug и Release checkout уже используют `persist-credentials: false`; сохранённый checkout token не передаётся в последующие Gradle build steps.
- Debug и Release build jobs имеют read-only permissions; publish jobs отдельно получают `contents:write`.
- CodeQL: Kotlin/Java и GitHub Actions анализируются отдельными jobs.
- Gradle Wrapper фиксирует версию и SHA-256 дистрибутива.
- Зависимости отслеживаются Dependabot.
- Debug workflow выполняет unit tests, Android Lint, APK build, checksum и upload artifact.
- Для последнего commit с иконкой запущены новые Debug CI и CodeQL; результаты ещё ожидаются.

## Открытые риски и действия владельца

### GitHub и подписи
- Сравнение `main...development` показывает, что development опережает main и не отстаёт. `main` в этой работе не изменялась; все изменения выполняются только в development.
- Branch protection / rulesets не подтверждены как включённые. Нужно настроить запрет force-push/удаления и обязательные CI checks; для main — обязательный Pull Request.
- Debug keystore не добавлен в GitHub Actions Secrets: Debug APK доступен как Actions artifact, но не публикуется как постоянный Debug prerelease.
- Release keystore и секреты Release нужно добавить до первого стабильного выпуска.
- Потеря/замена signing key блокирует обычное обновление поверх установленной версии.
- SHA-256 из того же релиза не является независимой подписью издателя.
- 2FA, recovery codes, содержимое GitHub Secrets и сторонние GitHub App permissions нельзя подтвердить по публичному дереву.
- CodeQL workflow завершился успешно для исходного commit, но отдельная проверка списка findings и Dependabot alerts остаётся обязательной.

### Android и продукт
- Android 5.0/API 21 runtime install/update ещё не проверены на реальном устройстве или эмуляторе.
- Release workflow не проверен реальным тегом и постоянным Release keystore.
- Updater запускается вручную; фоновой периодической проверки пока нет.
- `REQUEST_INSTALL_PACKAGES` требует учёта политики Google Play.
- Научные функции и степени используют Double; финансовый режим с настраиваемой валютной точностью ещё не реализован.
- Не реализованы валютный кэш, решение уравнений, OCR/MetaScan и календарные темы. История уже поддерживает JSON backup/restore.

## Следующие контрольные шаги

1. Дождаться CI для commit с новой иконкой и изменениями workflow.
2. Проверить adaptive/legacy icon сборкой и Android API 21/26+.
3. Настроить постоянные Debug/Release keystore и проверить оба канала обновлений.
4. Включить branch protection/rulesets на main и development.
5. Просмотреть CodeQL findings и Dependabot alerts.
6. Проверить Release workflow реальным тегом.
7. Провести runtime-тест API 21 и актуального Android.
8. Перед слиянием подготовить PR; main напрямую не менять.
