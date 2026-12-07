# Лабораторна робота №4 — Virtual Threads та бенчмаркінг продуктивності

**Тема:** високопродуктивні сервіси на віртуальних потоках (Virtual Threads & Performance Benchmarking).

**Мета:** навчитися проєктувати I/O-bound сервіси на Java 25, вимірювати та аналізувати
пропускну здатність, затримки (latency), споживання heap і кількість потоків ОС
при масштабуванні до десятків тисяч одночасних запитів.

## Розрахунок варіанта

```
V = N mod 3 = 5 mod 3 = 2
```

де `N = 5` — порядковий номер студента у списку групи.

**Варіант 2 — фінансовий скоринг позичальників (`FinancialScoringEngine`).**

## Опис проєкту

Усі класи знаходяться в пакеті `ua.kpi.comsys.vthreads`.

### Модель даних

```java
public record CreditRequest(String taxId, BigDecimal requestedAmount, int termMonths) {}
public record RiskScore(String agencyName, int score, boolean isBlacklisted) {}
public record ScoringVerdict(String traceId, CreditRequest request, int finalScore,
                             boolean approved, long processingTimeMs) {}

public interface FinancialScoringEngine {
    ScoringVerdict evaluateRequest(CreditRequest request);
}
```

### Потік обробки

1. **Валідація** (`CreditRequestValidator`): у разі порушення кидається `IllegalArgumentException`.

   | Поле | Правило |
   |---|---|
   | `taxId` | рівно 10 цифр (`\d{10}`) |
   | `requestedAmount` | `[1000.00, 1000000.00]` |
   | `termMonths` | `[1, 120]` |

2. **Паралельне опитування трьох бюро** (`SimulatedCreditAgency`): `BureauCreditHistory`,
   `BankInternalScoring`, `BlacklistRegistry`. Кожне блокує потік через `Thread.sleep` на 300–700 мс
   і повертає `RiskScore` зі `score` у діапазоні 300–850.
3. **Обчислення вердикту** (`AbstractScoringEngine`):
   - `finalScore = (score1 + score2 + score3) / 3`;
   - якщо хоча б одне бюро повернуло `isBlacklisted == true`, то `finalScore = 0`, `approved = false`;
   - інакше `approved = finalScore >= 650`.
4. **Формування вердикту:** `traceId = "TRACE-FIN-" + UUID`, `processingTimeMs` — виміряний час.

Якщо бюро недоступне (виняток або переривання потоку), двигун кидає `AgencyUnavailableException`.

### Три реалізації

| Клас | Модель виконання |
|---|---|
| `ThreadPoolScoringEngine` | `ThreadPoolExecutor` з фіксованою кількістю платформних потоків, `invokeAll` |
| `CompletableFutureScoringEngine` | `CompletableFuture.supplyAsync` на фіксованому пулі + `CompletableFuture.allOf` |
| `VirtualThreadScoringEngine` | `Executors.newVirtualThreadPerTaskExecutor()` у `try-with-resources` на кожен запит |

Усі три успадковують `AbstractScoringEngine`, тож валідація й бізнес-логіка однакові,
а відрізняється лише спосіб паралельного виконання. Двигуни з пулами реалізують `AutoCloseable`
і коректно закривають executor.

## Бенчмарк

`PerformanceBenchmarkMain` для кожного з трьох підходів:

1. **Warm-up:** 1 000 запитів (прогрів JIT).
2. **Вимірювання:** 10 000 паралельних запитів. Навантаження генерують клієнтські віртуальні потоки
   (однаково для всіх підходів), тому всі 10 000 запитів надходять одночасно.
3. **Метрики:**
   - загальний час і throughput (ops/sec);
   - latency p50 / p95 / p99 (мс);
   - пікова кількість платформних потоків ОС: `ManagementFactory.getThreadMXBean().getPeakThreadCount()`
     (лічильник скидається перед фазою вимірювання);
   - heap: `(totalMemory() - freeMemory()) / (1024 * 1024)` наприкінці фази, а також пікове значення,
     зняте кожні 20 мс.

Розмір пулу платформних потоків для ThreadPoolExecutor і CompletableFuture за замовчуванням дорівнює **200**
і передається аргументом. З пулом на 10 потоків 30 000 викликів по ~0,5 с займуть приблизно 25 хвилин на кожен підхід.

### Результати

Середовище: Java 26.0.1 (байткод `--release 25`), 16 ядер CPU, max heap 4024 MB, пул платформних потоків = 200.

| Підхід | Загальний час, с | Throughput, ops/s | p50, мс | p95, мс | p99, мс | Пік потоків ОС | Heap, MB |
|---|---:|---:|---:|---:|---:|---:|---:|
| ThreadPoolExecutor | 76.19 | 131.3 | 38 306 | 71 601 | 74 697 | 225 | 36 |
| CompletableFuture | 75.74 | 132.0 | 37 943 | 71 740 | 74 705 | 225 | 41 |
| **Virtual Threads** | **0.77** | **12 949.0** | **621** | **696** | **700** | **26** | 72 |

### Аналіз

- **Пропускна здатність.** Кожен запит — це 3 блокуючі виклики по 300–700 мс, тобто 30 000 викликів
  за фазу. Пул на 200 потоків одночасно обслуговує лише 200 викликів, тому загальний час
  ≈ 30 000 × 0,5 с / 200 ≈ 75 с, а throughput обмежений ~130 ops/s. Віртуальні потоки запускають усі 30 000 викликів
  одночасно, тож фаза триває приблизно стільки, скільки найповільніший виклик (~0,7 с). Це приблизно в 100 разів швидше.
- **Latency.** У пулах запити чекають у черзі `LinkedBlockingQueue`, тому p50 ≈ 38 с, а p99 ≈ 75 с.
  У віртуальних потоках черги немає: p50 = 621 мс, p99 = 700 мс, що відповідає максимуму штучної затримки бюро.
- **Потоки ОС.** ThreadPoolExecutor і CompletableFuture потребують 200 платформних потоків
  (пік 225 разом зі службовими потоками JVM). Віртуальні потоки виконуються на кількох carrier-потоках
  ForkJoinPool, тож пік становить лише 26 потоків ОС, хоча одночасно існують ~40 000 віртуальних потоків
  (10 000 клієнтських і 30 000 викликів бюро).
- **Heap.** У віртуальних потоків heap трохи більший (72 MB проти 36–41 MB), бо їхні стеки зберігаються
  в купі як об'єкти, і в піку їх десятки тисяч. Це все одно на порядки менше, ніж 1 MB стеку на кожен потік ОС.
- **CompletableFuture проти ThreadPoolExecutor.** Результати майже однакові: асинхронні ланцюжки не прибирають
  блокування всередині `Thread.sleep`, вони лише переносять його на той самий обмежений пул.
- **Висновок.** Для I/O-bound навантаження з блокуючими викликами віртуальні потоки дають на два порядки вищий
  throughput і нижчу latency без пулів, черг і реактивного коду. Код при цьому залишається простим
  і синхронним, а `try-with-resources` гарантує, що всі підзадачі завершаться разом із запитом.

## Запуск

Потрібен JDK 25 або новіший. З каталогу `lab4`:

```bash
./gradlew test                      # юніт-тести
./gradlew run                       # бенчмарк, пул платформних потоків = 200
./gradlew run --args="10"           # бенчмарк із пулом на 10 потоків (довго)
```

Windows:

```powershell
.\gradlew.bat test
.\gradlew.bat run
```

Звіт про тести: `build/reports/tests/test/index.html`.
