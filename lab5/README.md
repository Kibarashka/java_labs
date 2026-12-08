# Лабораторна робота №5 — інтероп Java 25 та Kotlin

**Тема:** двосторонній бінарний та синтаксичний інтероп між мовами Java 25 LTS та Kotlin.

**Мета:** спроєктувати бінарно сумісний ABI між Java 25 і Kotlin; моделювати дані через Java `record`;
керувати null-safety на межі мов за допомогою JSpecify (`@NullMarked`, `@Nullable`);
запускати паралельні корутини поверх віртуальних потоків Java
(`Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()`); використовувати
`@JvmStatic`, `@JvmOverloads`, `@Throws`; налаштувати мультимовну збірку в Gradle.

## Розрахунок варіанта

```
V = N mod 3 = 5 mod 3 = 2
```

де `N = 5` — порядковий номер студента у списку групи.

**Варіант 2 — оптимізатор динамічного каталогу та цінових стратегій (`ProductCatalogOptimizer`).**

## Структура

```
src/main/java/ua/kpi/comsys/polyglot/java/      # низькорівневий Java-шар
├── package-info.java                           # @NullMarked (JSpecify)
├── ProductBatchQuery.java                      # record + компактний конструктор
├── PricingSummary.java                         # record
└── JavaProductRepository.java                  # @Nullable findBasePrice(long)

src/main/kotlin/ua/kpi/comsys/polyglot/kotlin/  # високорівневий Kotlin-сервіс
├── ProductRepositoryExtensions.kt              # fun JavaProductRepository.storeHeader()
└── ProductCatalogOptimizer.kt                  # корутини на LoomDispatcher + CompletableFuture-фасад

src/main/java/ua/kpi/comsys/java/
└── HybridApp.java                              # Java-клієнт (mainClass)
```

## Ключові рішення

### Null-safety на межі мов

- Пакет `ua.kpi.comsys.polyglot.java` позначено `@NullMarked`, тому всі типи за замовчуванням non-null.
- `JavaProductRepository.findBasePrice(long)` повертає `@Nullable BigDecimal`, якщо товар невідомий.
- Kotlin компілюється з `-Xjspecify-annotations=strict`, тож бачить тип як `BigDecimal?` і змушує
  обробити `null` оператором Елвіса:

  ```kotlin
  private fun priceOf(productId: Long, defaultPrice: BigDecimal): BigDecimal =
      repository.findBasePrice(productId) ?: defaultPrice
  ```

  Якщо прибрати `?: defaultPrice`, збірка падає на етапі компіляції Kotlin:

  ```
  e: ProductCatalogOptimizer.kt:34:9 Return type mismatch: expected 'BigDecimal', actual 'BigDecimal?'.
  ```

### Корутини на віртуальних потоках

```kotlin
private val LoomDispatcher = Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()

suspend fun calculateBatchValue(query: ProductBatchQuery, defaultPrice: BigDecimal): PricingSummary =
    coroutineScope {
        val prices: List<BigDecimal> = query.productIds()
            .map { id -> async(LoomDispatcher) { priceOf(id, defaultPrice) } }
            .awaitAll()
        ...
    }
```

Кожен виклик репозиторію (блокування 150–250 мс) виконується у власній корутині на віртуальному потоці,
тож 50 запитів обробляються приблизно за той самий час, що й один.

### Java-friendly ABI

| Kotlin | Що бачить Java |
|---|---|
| `@JvmOverloads fun calculateBatchValueAsync(productIds, defaultPrice = BigDecimal.TEN)` | два перевантаження: `(List)` і `(List, BigDecimal)` |
| `@Throws(IllegalArgumentException::class)` | `throws IllegalArgumentException` у сигнатурі |
| `companion object { @JvmStatic fun create(repo) }` | `ProductCatalogOptimizer.create(repo)` без `.Companion` |
| `companion object { const val DEFAULT_CATEGORY }` | статичне поле `ProductCatalogOptimizer.DEFAULT_CATEGORY` |
| `fun JavaProductRepository.storeHeader()` у `ProductRepositoryExtensions.kt` | статичний метод `ProductRepositoryExtensionsKt.storeHeader(repo)` |

Фасад повертає `CompletableFuture` через `CoroutineScope(SupervisorJob() + LoomDispatcher).future { ... }`.
`ProductCatalogOptimizer` реалізує `AutoCloseable`: `close()` скасовує scope і закриває диспетчер.

### HybridApp

```
=== Java 25 - Kotlin Polyglot Interop Application ===
Extension Result: << STORE: KPI-COMSYS-MAIN >>
Processed result; PricingSummary[processedCount=6, totalCatalogValue=4264.14, categories=[ALL]]
```

Для невідомого товару `999` використано ціну за замовчуванням `BigDecimal.TEN`.

## Gradle

- Плагіни: `java`, `application`, `kotlin("jvm")` (через Version Catalog: `alias(libs.plugins.kotlin.jvm)`).
- `gradle/libs.versions.toml`: Kotlin, `kotlinx-coroutines-core`, `kotlinx-coroutines-jdk8`, JSpecify, JUnit 5.
- Байткод Java 25: `options.release = 25` для Java, `jvmTarget = JVM_25` і `-Xjdk-release=25` для Kotlin.
- `application.mainClass = "ua.kpi.comsys.java.HybridApp"`.

## Запуск

Потрібен JDK 25 або новіший. З каталогу `lab5`:

```bash
./gradlew build     # збірка + тести
./gradlew test      # тільки тести
./gradlew run       # запуск HybridApp
```

Windows:

```powershell
.\gradlew.bat build
.\gradlew.bat run
```

### Перевірка версії байткоду

```bash
javap -v build/classes/kotlin/main/ua/kpi/comsys/polyglot/kotlin/*.class | grep "major version"
```

Результат для всіх класів: `major version: 69` (Java 25).

## Тести

- `ProductCatalogOptimizerTest` (Kotlin): сума цін, fallback для невідомих товарів, порожній батч,
  паралельність (50 запитів < 1 с), виконання на віртуальних потоках, параметри за замовчуванням,
  `IllegalArgumentException`, передача помилки репозиторію через `CompletableFuture`.
- `JavaInteropTest` (Java): виклик extension як статичного методу, `@JvmStatic` фабрика, обидва
  перевантаження `@JvmOverloads`, винятки, records через межу мов.
- `JavaProductRepositoryTest` (Java): затримка, `null` для невідомого товару, валідація `ProductBatchQuery`.

Звіт про тести: `build/reports/tests/test/index.html`.
