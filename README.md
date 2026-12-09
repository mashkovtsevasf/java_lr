Лабораторна робота №5. Двосторонній інтероп Java 25 та Kotlin.

## Опис

Проєкт — двошаровий мультимовний модуль для агрегації конвертацій валют.

Java-шар (`ua.kpi.comsys.polyglot.java`):

- `ConversionRequest` та `RateFeePolicy` — незмінні `record`, `ConversionRequest` перевіряє вхідні дані в компактному конструкторі;
- `JavaRateRepository` — блокуючий репозиторій курсів. Метод `findExchangeRate` імітує I/O (150–250 мс) і повертає `null` для невідомої пари;
- контракт Null-Safety задано стандартом JSpecify: пакет позначено `@NullMarked`, результат `findExchangeRate` — `@Nullable`.

Kotlin-шар (`ua.kpi.comsys.polyglot.kotlin`):

- `CurrencyRiskProcessor.processBatchConversions` обробляє список запитів паралельно через `coroutineScope` та `async` на диспатчері поверх віртуальних потоків (`Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()`). Відсутній курс (`null`) замінюється на `fallbackRate` оператором Елвіса. Якщо прибрати обробку `null`, Kotlin-код не компілюється;
- `convertBatchAsync` — фасад для Java, що повертає `CompletableFuture`. Параметри за замовчуванням доступні як перевантаження (`@JvmOverloads`), виняток оголошено через `@Throws`, `Companion` не потрібен;
- `formattedHeader` — extension-функція для `JavaRateRepository`, з Java викликається як статичний метод `RateRepositoryExtensionsKt.formattedHeader(repo)`.

Java-клієнт `ua.kpi.comsys.java.HybridApp` демонструє весь цей інтероп. Версії залежностей винесені в Version Catalog `gradle/libs.versions.toml`.

## Варіант

Номер у списку групи N = 9, V = 9 mod 3 = 0: мультивалютний банківський агрегатор та оцінка ризиків.

Класи знаходяться в пакеті `ua.kpi.comsys.polyglot`.

## Запуск тестів

Потрібен JDK 25.

```
./gradlew test
```

## Запуск додатка

```
./gradlew run
```

## Перевірка версії байткоду

```
./gradlew build
javap -v build/classes/kotlin/main/ua/kpi/comsys/polyglot/kotlin/*.class | grep "major version"
```

Очікується `major version: 69` (байткод Java 25). Для Java-класів перевірка така сама, шлях `build/classes/java/main`.
