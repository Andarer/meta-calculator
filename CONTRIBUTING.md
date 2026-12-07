# Участие в разработке MetaCalculator

## Рабочий процесс

- Основная рабочая ветка — `development`.
- `main` предназначена для стабильных релизов; не отправляйте изменения напрямую.
- Изменения оформляются отдельными коммитами и Pull Request.
- Не добавляйте keystore, пароли, токены, локальные SDK paths или приватные данные в репозиторий.

## Проверки перед Pull Request

```bash
./gradlew --no-daemon :app:testDebugUnitTest
./gradlew --no-daemon :app:lintDebug
./gradlew --no-daemon :app:assembleDebug
```

Для Release дополнительно проверяйте `testReleaseUnitTest`, `lintRelease` и `assembleRelease` с постоянным Release keystore.

## Требования к изменениям

- Математическую и конверсионную логику по возможности держите в независимых от Android Kotlin-файлах.
- Для новой логики добавляйте JVM unit tests.
- Не заявляйте поддержку Android API, пока она не проверена.
- Сохраняйте офлайн-функциональность базовых вычислений.
- Не меняйте signing key после публикации установленного канала без осознанной миграции.

## Лицензия

Вклад в проект распространяется на условиях MIT License.
