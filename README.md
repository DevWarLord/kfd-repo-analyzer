# Инженерный контур

Kotlin-проект с рабочим Gradle Wrapper и CI. Это база, от которой делаются домашние задания курса.

- Gradle Wrapper 9.5.1 (`gradlew`, `gradlew.bat`, `gradle/wrapper/`), версия и контрольная сумма дистрибутива зафиксированы.
- Внешние зависимости и плагины — только через каталог версий `gradle/libs.versions.toml`.
- CI (`.github/workflows/ci.yml`) на каждый push собирает проект и запускает тесты на Ubuntu и Windows (JDK 25).

## Сборка

Нужен JDK 25.

```bash
./gradlew build          # Linux/macOS
.\gradlew.bat build      # Windows
```

## Домашние задания

| Ветка | Отчёт |
|---|---|
| `hw/repo-analyzer` | [docs/repo-analyzer/README.md](https://github.com/DevWarLord/kfd-repo-analyzer/blob/hw/repo-analyzer/docs/repo-analyzer/README.md) |
