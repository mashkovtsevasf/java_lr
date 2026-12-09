Лабораторна робота №3. Нескінченні потоки Stream API, Optional та власний Gatherer.

## Опис

Проєкт містить клас `TransactionStreamAnalyzer`, який аналізує потік транзакцій `Transaction`. Усі методи працюють ліниво, тому коректно обробляють і нескінченні стріми (`Stream.generate`, `Stream.iterate`).

- `findFirstHighValueTransaction` повертає `Optional` з першою транзакцією, сума якої перевищує ліміт, або `Optional.empty()`.
- `takeTransactionsUntilBudgetExceeded` збирає транзакції, поки накопичена сума не перевищує бюджет. Сума рахується через `Gatherers.scan`, а зупинка відбувається через `takeWhile`.
- `processBatches` групує елементи в пакети по `batchSize` власним Gatherer (`Gatherer.ofSequential`) і зупиняє джерело після `maxBatches` пакетів. Неповний останній пакет скінченного стріма зберігається.
- Для `null` та `batchSize <= 0`, `maxBatches <= 0` методи кидають `IllegalArgumentException`.

У тестах нескінченні стріми перевіряються з `@Timeout(2)`, щоб підтвердити відсутність зависань. Версії залежностей (JUnit 5) винесені в Version Catalog `gradle/libs.versions.toml`.

## Варіант

Номер у списку групи N = 9, V = 9 mod 3 = 0: електронна комерція та стрім транзакцій.

Класи знаходяться в пакеті `ua.kpi.comsys.streams`.

## Запуск тестів

Потрібен JDK 25 (`Gatherer` доступний починаючи з JDK 24).

```
./gradlew test
```
