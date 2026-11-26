# Анализатор репозитория — отчёт

Утилита на Kotlin получает путь к каталогу и печатает два отчёта:

1. **Файлы по расширениям** — для каждого встретившегося расширения (`.kt`, `.kts`, `.md`) число файлов и суммарное число строк, расширения по алфавиту.
2. **Самые длинные файлы** — три файла с наибольшим числом строк (при равенстве — по относительному пути по алфавиту).

Обходятся вложенные каталоги; каталоги `.git`, `.gradle`, `build` и символические ссылки (на каталоги и на файлы) пропускаются. Пустой файл — 0 строк, последняя строка без перевода строки тоже считается.

## Коммиты и CI

| | Коммит | Что в нём | CI на этом коммите |
|---|---|---|---|
| **Монолит** | [`b3c715f` Монолит](https://github.com/DevWarLord/kfd-repo-analyzer/commit/b3c715ff661a5cb7d3098739f334e2d17c27183c) | Оба отчёта в одном модуле `:app`, тесты проходят | [✅ ci #45786626653](https://github.com/DevWarLord/kfd-repo-analyzer/actions/runs/45786626653) |
| **Модули** | [`79ce208` Модули](https://github.com/DevWarLord/kfd-repo-analyzer/commit/79ce2083ddfe9d95deaf651f939d10cafa1827c6) | Код разделён на `:core` и `:cli`, те же тесты, тот же вывод | [✅ ci #45788137485](https://github.com/DevWarLord/kfd-repo-analyzer/actions/runs/45788137485) |

Успешный прогон CI для ветки `hw/repo-analyzer`: [✅ ci #45788466104](https://github.com/DevWarLord/kfd-repo-analyzer/actions/runs/45788466104) (Ubuntu + Windows, сборка, все тесты, запуск на примере).

Ветка создана от коммита [`f87af97`](https://github.com/DevWarLord/kfd-repo-analyzer/commit/f87af97) на `main` («Инженерный контур»: Gradle Wrapper 9.5.1, каталог версий, CI). После «Модулей» в ветке ещё два коммита: правка для эксперимента и workflow, который его воспроизводит.

Все прогоны ветки: [Actions → hw/repo-analyzer](https://github.com/DevWarLord/kfd-repo-analyzer/actions?query=branch%3Ahw%2Frepo-analyzer)

## Запуск

Нужен JDK 25. Из корня репозитория:

```bash
./gradlew :cli:run --args="samples/four-files"
```

Windows:

```powershell
.\gradlew.bat :cli:run --args="samples/four-files"
```

Или через собранный дистрибутив:

```bash
./gradlew :cli:installDist
./cli/build/install/repo-analyzer/bin/repo-analyzer samples/four-files
```

Пример из условия лежит в [`samples/four-files`](../../samples/four-files): `src/A.kt` (`package sample\nclass A`), `src/B.kt` (`package sample\nclass B\n`), пустой `README.md` и `notes.txt` (`ignored`). Вывод:

```text
Files by extension:
  kt: 2 files, 4 lines
  md: 1 file, 0 lines

Longest files:
  1. src/A.kt (2)
  2. src/B.kt (2)
  3. README.md (0)
```

`notes.txt` не учитывается — у него неподходящее расширение. В пустом каталоге оба отчёта печатают `(none)`.

Ошибки входного пути — сообщение в stderr и ненулевой код:

| Случай | Сообщение | Код |
|---|---|---|
| Путь не существует | `Error: path does not exist: <path>` | 1 |
| Путь ведёт к файлу | `Error: not a directory: <path>` | 1 |
| Нет аргумента или их больше одного | `Usage: repo-analyzer <directory>` | 2 |

## Устройство модулей

```
settings.gradle.kts      include("core", "cli")
core/   analyzer.core.RepoAnalyzer — обход, подсчёт строк, сортировка (+ RepoAnalyzerTest)
cli/    analyzer.cli.Main          — аргументы, вывод, код завершения  (+ MainTest)
        dependencies { implementation(project(":core")) }
```

**Почему `:cli` зависит от `:core`, а не наоборот.** `:cli` вызывает `RepoAnalyzer.analyze` и форматирует `AnalysisReport`, то есть пользуется расчётами. `:core` ничего не знает о командной строке, `System.out` и кодах завершения, поэтому его можно тестировать и переиспользовать без CLI. Обратная зависимость сделала бы ядро зависимым от способа запуска, а взаимная — невозможна (Gradle не допускает циклов между проектами).

Тесты расчётов (`RepoAnalyzerTest`) лежат в `:core` и запускаются командой `./gradlew :core:test` — CLI при этом не компилируется. Внешние зависимости (Kotlin, JUnit) берутся из существующего каталога версий `gradle/libs.versions.toml`.

## Как проверено, что перенос сохранил результат

- Тесты не переписывались: в коммите «Модули» файлы `RepoAnalyzerTest.kt`, `MainTest.kt`, `RepoAnalyzer.kt` и `Main.kt` только перемещены (`git show -M --stat` показывает переименование без изменений строк — `0` в столбце правок).
- `MainTest` сравнивает **весь** вывод CLI на `samples/four-files` с эталоном — до переноса он проходил в `:app`, после — в `:cli`.
- `RepoAnalyzerTest` проверяет оба отчёта на тех же четырёх файлах, пустой каталог, ошибку входного пути, пропуск `.git/.gradle/build`, символические ссылки, порядок при равенстве строк.
- CI на обоих коммитах (Ubuntu и Windows) выполняет `build` со всеми тестами и запускает анализатор на примере.

## Эксперимент со сборкой

**Правка.** В `:core`, в `RepoAnalyzer.countByExtension`, цикл `for` с двумя `sortedMapOf` заменён на `groupBy { it.extension }.toSortedMap().map { ... sumOf { it.lines } }`. Сигнатура функции и результат не изменились (тесты те же, вывод тот же). Коммит: [`c89fd52`](https://github.com/DevWarLord/kfd-repo-analyzer/commit/c89fd52740bb6a93c1ff94e3f6c7e0c0c2d08a8c).

**Прогноз до правки.**

- `:core:compileKotlin` — выполнится (без пометки `UP-TO-DATE`): изменился исходный файл модуля.
- `:cli:compileKotlin` — `UP-TO-DATE`. Байткод `:core` изменится, но публичный ABI (классы, сигнатуры, inline-функции) — нет. Kotlin Gradle Plugin подаёт на вход задачи не сам jar `:core`, а его снимок (classpath snapshot) с хешами ABI, поэтому вход `:cli:compileKotlin` не поменяется. При этом `:core:jar`, `:core:test` и `:cli:test` должны выполниться заново, потому что они зависят от реального байткода.

**Команда.** Дважды `./gradlew build --console=plain` в одном каталоге, без `clean`: сначала на коммите «Модули», затем после правки. Эксперимент воспроизводится в CI workflow [`build-experiment`](../../.github/workflows/build-experiment.yml); прогон: [✅ build-experiment #45788466188](https://github.com/DevWarLord/kfd-repo-analyzer/actions/runs/45788466188). Сборки шли на Ubuntu, JDK 25, Gradle 9.5.1, Kotlin 2.4.10.

**Лог** (выдержка из прогона по ссылке выше; полные логи обеих сборок есть в артефакте `build-experiment-logs`).

```text
--- сборка 1: коммит «Модули» (79ce208), первая сборка
> Task :core:compileKotlin
> Task :core:jar
> Task :cli:compileKotlin
> Task :cli:jar
> Task :core:test
> Task :cli:test
BUILD SUCCESSFUL in 56s
11 actionable tasks: 11 executed

--- сборка 2: после правки в core/src/main (c89fd52), без clean
> Task :core:compileKotlin
> Task :core:jar
> Task :cli:compileKotlin UP-TO-DATE
> Task :cli:jar UP-TO-DATE
> Task :cli:startScripts
> Task :cli:compileTestKotlin UP-TO-DATE
> Task :cli:test
> Task :core:compileTestKotlin UP-TO-DATE
> Task :core:test
BUILD SUCCESSFUL in 4s
11 actionable tasks: 7 executed, 4 up-to-date

--- та же правка с --info (почему)
Task ':core:compileKotlin' is not up-to-date because:
  Input property 'sources' file .../core/src/main/kotlin/analyzer/core/RepoAnalyzer.kt has changed.
Task ':core:jar' is not up-to-date because:
  Input property 'rootSpec$1' file .../core/build/classes/kotlin/main/analyzer/core/RepoAnalyzer.class has changed.
> Task :cli:compileKotlin UP-TO-DATE
Skipping task ':cli:compileKotlin' as it is up-to-date.
```

**Прогноз совпал с логом.** `:core:compileKotlin` выполнился, потому что изменился его вход `sources`. Изменились и `.class`-файлы, поэтому `:core:jar` пересобрал jar. `:cli:compileKotlin` остался `UP-TO-DATE`: Kotlin Gradle Plugin сравнивает не байты jar-файла `:core`, а снимок его ABI (публичные классы, сигнатуры, inline-функции). Тело `countByExtension` в ABI не входит, поэтому для компилятора `:cli` вход не изменился и перекомпилировать нечего (compile avoidance). При этом всё, что зависит от реального байткода `:core`, выполнилось заново: `:core:test`, `:cli:test` (тесты CLI запускаются с новым `core.jar` в runtime classpath) и сборка дистрибутива `:cli:startScripts/distTar/distZip`. Сами классы `:cli` (`:cli:jar`) не пересобирались.
