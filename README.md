Лабораторна робота №1. Сучасні можливості Java та Data-Oriented Programming.

## Опис

Проєкт моделює статуси замовлення за підходом Data-Oriented Programming: дані та логіка розділені. Статуси описані незмінними records, які реалізують sealed interface `OrderStatus`, тому множина варіантів закрита й відома компілятору. Конструктори records перевіряють вхідні дані та кидають `IllegalArgumentException` при некоректних значеннях.

Уся бізнес-логіка винесена в клас `OrderProcessor`. Його метод `process` обробляє статус через switch expression з pattern matching без `default` і повертає опис у вигляді text block. Для `null` метод кидає `IllegalArgumentException`.

## Варіант

Номер у списку групи N = 9, V = 9 mod 3 = 0: система управління замовленнями.

- `OrderStatus` — sealed interface з records `Pending`, `Paid`, `Shipped`, `Cancelled`
- `OrderProcessor` — формує текстовий опис статусу через switch expression та text blocks

Усі класи знаходяться в пакеті `ua.kpi.comsys.dop`.

## Запуск тестів

Потрібен JDK 25.

```
./gradlew test
```
