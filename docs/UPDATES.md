# Обновления приложения

## Источник

Приложение проверяет GitHub Releases репозитория Andarer/meta-calculator, а не каждый коммит.

- Release: `/releases/latest`, package ID `com.meta.calculator`.
- Debug: последний prerelease с тегом `debug-build-*` и обязательным активом `update.json`, package ID `com.meta.calculator.debug`.

Старые и неполные Debug-релизы без `update.json` пропускаются.

## Публикация

Push в `development` запускает тесты, lint и Debug APK build. Без постоянного Debug keystore APK остаётся Actions artifact. При наличии стабильного ключа отдельный publish job создаёт Debug prerelease.

Push тега `vX.Y.Z` запускает Release tests, lint и сборку. Release keystore обязателен; publish job создаёт стабильный GitHub Release.

Каждый опубликованный релиз должен содержать `update.json`, APK и SHA-256.

## Проверка и установка

Updater сверяет канал, package ID, versionCode, URL и SHA-256, ограничивает размер скачивания, проверяет HTTPS redirect host и передаёт APK Android Package Installer. Системный установщик проверяет сертификат подписи и требует подтверждение.

SHA-256 не заменяет подпись издателя. Смена signing key не позволяет обычное обновление поверх старого приложения.

## Почему не папка APK в Git

APK в папке репозитория раздувает Git-историю. GitHub Releases хранят бинарные активы отдельно и дают версионные ссылки; Actions artifacts предназначены для временных результатов CI.
