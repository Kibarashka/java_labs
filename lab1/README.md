# Лабораторна робота №1 — Data-Oriented Programming у Java

**Тема:** сучасні можливості Java та підхід Data-Oriented Programming (DOP).

**Мета:** навчитися моделювати незмінні дані за допомогою `record` та `sealed`-типів,
розділяти дані й алгоритми, реалізовувати вичерпну бізнес-логіку через `switch`-вирази
з pattern matching, а також використовувати Text Blocks.

## Розрахунок варіанта

```
V = N mod 3 = 5 mod 3 = 2
```

де `N = 5` — порядковий номер студента у списку групи.

**Варіант 2 — система сповіщень (Notification).**

## Опис проєкту

Усі класи знаходяться в пакеті `ua.kpi.comsys.dop`.

### Ієрархія даних

```
Notification (sealed interface)
├── TextMsg(String sender, String text)
├── ImageMsg(String sender, String url, int sizeKb)
└── AudioMsg(String sender, int durationSeconds)
```

- Усі нащадки — незмінні `record`, перелічені в `permits`, тож ієрархія закрита.
- Компактні конструктори перевіряють вхідні дані та кидають `IllegalArgumentException`, якщо:
  - `sender`, `text` або `url` дорівнюють `null`, порожні або складаються лише з пробілів;
  - `sizeKb` або `durationSeconds` не більші за `0`.

### Обробник

`NotificationProcessor.process(Notification)` містить усю бізнес-логіку (дані відокремлені від алгоритмів):

- для `null` кидає `IllegalArgumentException("Notification cannot be null")`;
- використовує `switch`-вираз із record patterns, який покриває всі підтипи **без `default`**:
  компілятор сам перевіряє вичерпність завдяки `sealed`-інтерфейсу;
- формує результат за допомогою Text Blocks (`"""`).

Приклади результату:

```
Notification: TEXT
From: alice
Message: Hello, world!
```

```
Notification: IMAGE
From: bob
URL: https://cdn.example.com/cat.png (512 KB)
```

```
Notification: AUDIO
From: carol
Duration: 75 seconds
```

## Структура

```
lab1/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle/libs.versions.toml          # версії залежностей (JUnit 5)
└── src/
    ├── main/java/ua/kpi/comsys/dop/
    │   ├── Notification.java
    │   ├── TextMsg.java
    │   ├── ImageMsg.java
    │   ├── AudioMsg.java
    │   ├── Validation.java
    │   └── NotificationProcessor.java
    └── test/java/ua/kpi/comsys/dop/
        ├── NotificationValidationTest.java
        └── NotificationProcessorTest.java
```

## Вимоги

- JDK 25 або новіший (код компілюється з `--release 25`);
- Gradle не потрібно встановлювати: використовується Gradle Wrapper.

## Запуск тестів

З каталогу `lab1`:

```bash
./gradlew test
```

Windows:

```powershell
.\gradlew.bat test
```

Повна збірка з тестами:

```bash
./gradlew build
```

Звіт про тести: `build/reports/tests/test/index.html`.

### Що покрито тестами

- **`NotificationValidationTest`**: створення коректних records і всі випадки невалідних даних
  (`null`, порожні та пробільні рядки, `0` та від'ємні числа).
- **`NotificationProcessorTest`**: точний текст для кожної гілки `switch` (`TextMsg`, `ImageMsg`, `AudioMsg`),
  виняток із повідомленням для `null`, збереження спецсимволів (`%`, лапки) у вмісті.
