# Лабораторна робота №2 — Gradle та Java Collections Framework

**Тема:** збірка проєкту за допомогою Gradle та робота з Java Collections Framework.

**Мета:** навчитися конфігурувати систему збірки Gradle (із використанням Version Catalogs),
застосовувати стандартні колекції Java та обробляти граничні випадки.

## Розрахунок варіанта

```
V = N mod 3 = 5 mod 3 = 2
```

де `N = 5` — порядковий номер студента у списку групи.

**Варіант 2 — частотний аналізатор тексту (`WordCounter`).**

## Опис проєкту

Клас `ua.kpi.comsys.collections.WordCounter`:

```java
public Map<String, Integer> countWords(List<String> textLines)
public Set<String> getUniqueWords(List<String> textLines)
```

### Правила обробки тексту

- Слово — це послідовність буквено-цифрових символів латиниці (`[A-Za-z0-9]+`).
  Усі інші символи (пробіли, розділові знаки, кирилиця тощо) вважаються роздільниками.
- Усі слова приводяться до нижнього регістру.
- Порожні слова після розбиття ігноруються.
- Рядки зі значенням `null` у списку пропускаються.

### Методи

- `countWords` повертає `Map` «слово → кількість входжень» (`HashMap`, підрахунок через `Map.merge`).
- `getUniqueWords` повертає `Set` усіх унікальних слів (`HashSet`).
- Якщо `textLines == null`, обидва методи кидають `IllegalArgumentException`.

Приклад:

```
["Hello, world!", "hello WORLD again"]
countWords      -> {hello=2, world=2, again=1}
getUniqueWords  -> [hello, world, again]
```

Використовуються лише стандартні колекції `java.util.*`, без сторонніх бібліотек.

## Збірка

- `build.gradle.kts` — конфігурація збірки (Kotlin DSL);
- `gradle/libs.versions.toml` — Version Catalog, через який підключено JUnit 5;
- Gradle Wrapper (`gradlew`, `gradlew.bat`) — Gradle не потрібно встановлювати окремо.

Потрібен JDK 25 або новіший.

## Запуск тестів

З каталогу `lab2`:

```bash
./gradlew build
./gradlew test
```

Windows:

```powershell
.\gradlew.bat test
```

Звіт про тести: `build/reports/tests/test/index.html`.
