# Лабораторна робота №3 — нескінченні потоки, Optional та Stream Gatherers

**Тема:** опрацювання нескінченних послідовностей даних за допомогою ледачих (lazy) операцій
Java Stream API, безпечне керування наявністю значень через `Optional` та створення
кастомних проміжних операцій за допомогою Stream Gatherers.

**Мета:** опанувати нескінченні потоки (`Stream.generate`, `Stream.iterate`), контролювати виконання
методами короткого замикання (`findFirst`, `takeWhile`, `limit`) та реалізувати власну stateful
проміжну операцію через `java.util.stream.Gatherer`.

## Розрахунок варіанта

```
V = N mod 3 = 5 mod 3 = 2
```

де `N = 5` — порядковий номер студента у списку групи.

**Варіант 2 — обробка безпекових подій (`SecurityLogAnalyzer`).**

## Опис проєкту

Усі класи знаходяться в пакеті `ua.kpi.comsys.streams`.

### Модель даних

```java
public record SecurityLog(String ipAddress, String severityLevel,
                          String eventDescription, LocalDateTime timestamp) {}
```

### `SecurityLogAnalyzer`

| Метод | Реалізація | Поведінка на нескінченному стрімі |
|---|---|---|
| `Optional<SecurityLog> findFirstCriticalEvent(Stream<SecurityLog>)` | `filter` + `findFirst` | зупиняється на першій події з рівнем `CRITICAL` (без урахування регістру); на скінченному стрімі без такої події повертає `Optional.empty()` |
| `List<SecurityLog> getLogsBeforeDeadline(Stream<SecurityLog>, LocalDateTime)` | `takeWhile` | збирає події, доки `timestamp` < `deadline`; перша подія на дедлайні або після нього (чи без `timestamp`) зупиняє обробку |
| `List<String> detectIpBursts(Stream<SecurityLog>, int, int)` | власний `IpBurstGatherer` + `limit` | повертає IP-адреси, від яких надійшло `>= burstThreshold` подій поспіль; зупиняється після `maxIpsToReport` адрес |

Якщо `stream` або `deadline` дорівнюють `null`, а також якщо `burstThreshold <= 0` чи `maxIpsToReport <= 0`,
методи кидають `IllegalArgumentException`.

### Кастомний Gatherer `IpBurstGatherer`

Реалізує `Gatherer<SecurityLog, State, String>` (послідовний, без `combiner`).

Стан (`State`):
- `currentIp` — IP поточної неперервної серії;
- `runLength` — довжина поточної серії;
- `reported` — множина IP, які вже потрапили у звіт.

Алгоритм `integrator`:
1. Якщо IP події збігається з `currentIp`, `runLength` збільшується, інакше починається нова серія.
2. Коли `runLength` досягає `burstThreshold`, а IP ще не було у звіті, IP передається далі (`downstream.push`).
3. Коли у звіті вже `maxIpsToReport` адрес, інтегратор повертає `false`, і обробка
   нескінченного стріму зупиняється (short-circuit).
4. `null`-подія або подія без IP перериває поточну серію.

Приклад для `burstThreshold = 3`:

```
A A B A A A C C C C  ->  [A, C]
```

## Тести

`SecurityLogAnalyzerTest` (JUnit 5) перевіряє звичайні сценарії, граничні випадки та роботу
на **нескінченних стрімах** (`Stream.generate`, `Stream.iterate`). Тести з нескінченними джерелами
позначені `@Timeout(2)`, що підтверджує відсутність зависань.

## Запуск тестів

Потрібен JDK 25 або новіший (Stream Gatherers). З каталогу `lab3`:

```bash
./gradlew test
```

Windows:

```powershell
.\gradlew.bat test
```

Звіт про тести: `build/reports/tests/test/index.html`.
