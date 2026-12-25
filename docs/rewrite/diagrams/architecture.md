# Архитектурные схемы

## C4 L1. Контекст

```mermaid
flowchart LR
 U[Сотрудник] --> E[ERP / WMS]
 A[Администратор] --> E
 E --> P[Web Push]
 E --> L[Разрешённый сервер моделей]
 E --> F[Обмен файлами с пользователем]
```

## C4 L2 и развёртывание

```mermaid
flowchart TB
 subgraph Client
 W[React в браузере]
 end
 subgraph Edge
 R[Прокси TLS и статика]
 end
 subgraph Private
 A[API и WebSocket]
 J[Воркер]
 D[(PostgreSQL)]
 S[(Объекты)]
 M[Телеметрия]
 end
 W -->|HTTPS WSS| R --> A
 A --> D
 J --> D
 J --> S
 A --> S
 A --> M
 J --> M
 D -->|WAL и копии| B[Отдельная зона резервирования]
 S --> B
```

## C4 L3. Компоненты API на примере выдачи

```mermaid
flowchart LR
 H[HTTP адаптер] --> C[Сценарий выдачи]
 C --> I[IAM]
 C --> W[Правила WMS]
 C --> T[Транзакция]
 T --> Q[Репозиторий остатков]
 T --> O[Аудит и outbox]
 Q --> D[(PostgreSQL)]
 O --> D
```

## Проведение

```mermaid
sequenceDiagram
 participant U as Кладовщик
 participant A as API
 participant D as БД
 participant W as Воркер
 U->>A: Документ, версия, ключ
 A->>D: Проверка доступа и ключа
 alt Тот же запрос уже выполнен
 D-->>A: Сохранённый результат
 else Первое проведение
 A->>D: Блокировка строк и сверка количества
 alt Недостаточно
 A->>D: Откат
 A-->>U: 409 и актуальная версия
 else Доступно
 A->>D: Документ, движения, outbox, commit
 W->>D: Получить событие
 W-->>U: Обновление через канал API
 end
 end
 opt Успех или повтор
 A-->>U: Итог документа
 end
```

## Загрузка версии

```mermaid
sequenceDiagram
 participant U as Автор
 participant A as API
 participant S as Хранилище
 participant D as БД
 U->>A: Файл и родитель
 A->>D: Проверить право изменения
 A->>S: Карантин, проверка размера и хеша
 alt Проверка успешна
 A->>D: Перепроверить версию и записать ссылку
 A-->>U: ID версии
 else Отказ
 A->>S: Удалить временный объект
 A-->>U: Причина отказа
 end
```
