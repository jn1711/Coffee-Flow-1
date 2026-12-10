# Coffee Flow — тапсырма 2

## Оқиғалар каталогы

| Оқиға | Жариялаушы | Тыңдаушылар | Негізгі өрістер |
|---|---|---|---|
| `OrderPlaced` | `OrderController` | `StockListener`, `OrderStatusListener` | `customerId`, `drink` |
| `IngredientsReserved` | `StockListener` | `BaristaListener`, `OrderStatusListener` | `customerId`, `drink` |
| `OrderRejected` | `StockListener` | `OrderStatusListener`, `NotificationListener` | `reason` |
| `LowStockDetected` | `StockListener` | `NotificationListener` | `ingredient`, `remaining` |
| `DrinkPrepared` | `BaristaListener` | `OrderStatusListener`, `LoyaltyListener`, `NotificationListener` | `customerId`, `drink` |
| `LoyaltyRewardEarned` | `LoyaltyListener` | `NotificationListener` | `customerId` |

Барлық оқиғада `eventId`, `correlationId` және `timestamp` бар. Бір тапсырыстың барлық оқиғаларында `correlationId` өзгеріссіз қалады.

## Оқиғалар ағыны

```text
OrderController
    └─ OrderPlaced ──> StockListener ──> IngredientsReserved ──> BaristaListener
                          │                                      └─ DrinkPrepared
                          │                                           ├─ OrderStatusListener (READY)
                          │                                           ├─ NotificationListener
                          │                                           └─ LoyaltyListener
                          │                                                └─ (әр 5-ші) LoyaltyRewardEarned
                          │
                          ├─ OrderStatusListener (NEW → PREPARING)
                          └─ LowStockDetected ──> NotificationListener

КОМПЕНСАЦИЯ: StockListener ингредиент жетпегенін анықтайды,
             қойма қалдығын өзгертпейді және OrderRejected жариялайды
             ├─ OrderStatusListener (REJECTED)
             └─ NotificationListener
```

## Тексеру сценарийі

Қалдық: дән 90 г, сүт 400 мл. Төмен деңгей: дән ≤30 г, сүт ≤150 мл. Төмендегі UUID-лер үлгі ретінде берілген; іске қосқанда әр тапсырысқа жаңа `correlationId` жасалады.

| № | Сусын | correlationId (үлгі) | Нәтиже | Қалдық: дән / сүт |
|---:|---|---|---|---|
| 1 | `LATTE` | `10000000-0000-0000-0000-000000000001` | `READY` | 72 г / 200 мл |
| 2 | `CAPPUCCINO` | `10000000-0000-0000-0000-000000000002` | `READY`, `LowStockDetected(milk, 80)` | 54 г / 80 мл |
| 3 | `LATTE` | `10000000-0000-0000-0000-000000000003` | `REJECTED: Not enough milk`; дән шегерілмеді | 54 г / 80 мл |
| 4 | `ESPRESSO` | `10000000-0000-0000-0000-000000000004` | `READY` | 36 г / 80 мл |
| 5 | `ESPRESSO` | `10000000-0000-0000-0000-000000000005` | `READY`, `LowStockDetected(beans, 18)` | 18 г / 80 мл |

Сұрау үлгісі:

```bash
curl -X POST localhost:8080/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId":"C1","drink":"LATTE"}'
```

Жауап — `202 Accepted` және `correlationId`. Күйін `GET /orders/{correlationId}` арқылы қарауға болады. Администратор/жеткізуші ескертулері және клиент хабарламалары қолданба логына жазылады.

## Жазбаша сұрақтар

**1. `DrinkPrepared` оқиғасын сатылым аналитикасына бариста мен қойманы өзгертпей қалай қосуға болады?** Жаңа `AnalyticsListener` жасап, `@EventListener` арқылы `DrinkPrepared` оқиғасына жазылдырамын. Тыңдаушы сусын түрі бойынша есептегішті жаңартып, `GET /stats` үшін нәтижені бөлек store-де сақтайды.

**2. `NotificationListener` exception шығарса, тапсырысқа не болады және оны қалай түзетуге болады?** Қазір Spring-нің синхронды оқиға шинасында тыңдаушы қатесі жариялаушы ағынына тарауы мүмкін, сондықтан HTTP сұрауы қате аяқталуы ықтимал, ал бұған дейін жаңартылған күй мен қойма қалдығы кері қайтпайды. Хабарламаны `@Async` және `@EnableAsync` көмегімен бөлек орындап, қате өңдеу мен қайталап жіберуді қосу керек.

**3. Кофехананың екі данасын іске қоссақ, не бұзылады және неліктен ортақ дерекқор мен брокер қажет?** Әр дананың жадтағы қоймасы мен адалдық санауышы бөлек болады, сондықтан қорды артық жұмсау немесе бесінші сусынды өткізіп алу мүмкін. Ортақ транзакциялық дерекқор қойма мен есептегішті үйлестіреді, ал брокер оқиғаларды даналар арасында сенімді жеткізіп, қайта оқуға мүмкіндік береді.

## 4-практика: интеграция және үйлесімділік

Алдыңғы практиканың материалы жоғарыда сақталған. Жаңа есеп: [INTEGRATION_AND_COMPATIBILITY](docs/INTEGRATION_AND_COMPATIBILITY.md), шешім: [ADR-003](docs/ADR-003.md), тексеру: [VERIFICATION_REPORT](docs/VERIFICATION_REPORT.md).
