# 4-практика: Интеграция және үйлесімділік

## 1. Жұмыстың атауы
Coffee-Flow — REST API интеграциясы және үйлесімділік.

## 2. Мақсаты
Бұрынғы клиент контрактын сақтап, жаңа JSON API ұсыну; жеткізушінің форматы мен қолжетімділік мәселелерін адаптерде оқшаулау және орындалуын автоматты тексеру.

## 3. Жоба сипаттамасы
Java 21 target, Spring Boot 3.4.4, Maven. Қоймада бастапқыда 90 г дән және 400 мл сүт бар. LATTE 18 г/200 мл, CAPPUCCINO 18 г/120 мл, ESPRESSO 18 г/0 мл жұмсайды. Деректер тек жадта сақталады; қолданба қайта іске қосылса жоғалады.

## 4. Бастапқы архитектура
REST контроллер OrderPlaced жариялайды. StockListener synchronized резервтеу арқылы қор жеткілікті болса IngredientsReserved, жетпесе OrderRejected шығарады; жартылай шегеру жоқ. BaristaListener DrinkPrepared жариялайды; статус, loyalty және notification тыңдаушылары оқиғаларды өңдейді. Әр бесінші дайын сусынға сыйлық бар. LowStockDetected қор шегінен алғаш өткенде жарияланады. Spring EventListener синхронды, асинхронды деп көрсетілмейді.

## 5. Жаңартылған архитектура
Legacy және нұсқаланған контроллерлер бір OrderService қолданады. ConcurrentHashMap клиент пен сусынды сақтайды, OrderStatusStore оқиғалардан күйді алады. OrderMapper ішкі snapshot-ты сыртқы DTO-ға аударады. UUID correlationId барлық оқиғаларда сақталады. Қосымша дерекқор, брокер немесе frontend енгізілген жоқ.

```mermaid
flowchart LR
 Client[POS / mobile / frontend] -->|HTTP| Coffee[Coffee-Flow]
 Coffee -->|HTTP GET| Supplier[Supplier mock API]
 Future[Хабарлама провайдері: жоспар] -. Болашақ интеграция .-> Coffee
```

```mermaid
flowchart LR
 Legacy[OrderController /orders] --> Service[OrderService]
 V1[VersionedOrdersController /api/v1] --> Service
 V2[VersionedOrdersController /api/v2] --> Service
 Service --> Events[Spring events: Stock / Barista / Status / Loyalty]
 Events --> Store[InventoryStore және OrderStatusStore]
 Service --> Mapper[OrderMapper: мәтін / JSON DTO]
```

## 6. Интеграциялар кестесі

| Сыртқы жүйе | Байланыс бағыты | Интеграция стилі | Синхронды/асинхронды | Таңдау негіздемесі | Өзгеріс тәуекелі |
|---|---|---|---|---|---|
| POS, веб немесе мобильді клиент (API іске асырылған; нақты UI берілмеген) | Бізді шақырады | REST, HTTP/JSON және v1 мәтін | Синхронды HTTP | ID және тапсырыс күйі бірден керек | Response түрін өзгерту клиентті бұзады; v1 қатар сақталады |
| Supplier API (жергілікті mock іске асырылған) | Біз шақырамыз | REST/JSON | Синхронды | Қор қолжетімділігін бір сұраумен тексеру | Өріс жойылуы, 5xx, timeout; ACL, validation, retry және breaker қорғайды |
| Хабарлама провайдері (тек жоспар) | Біз шақырамыз | Хабарлама кезегі | Асинхронды | Хабарлама кешігуі кофе дайындауды блоктамауы тиіс | Қайталану, формат өзгерісі; болашақта идемпотенттілік қажет |

Ішкі NotificationListener тек лог жазады, сыртқы SMS сервисі емес. POS қолжетімсіз болса жаңа тапсырыс келмейді; Supplier құласа тек оны тексеру endpoint-і 503 береді. Болашақ хабарлама провайдері істемесе хабарлама жеткізу кешігеді.

## 7. Стильдерді таңдау
HTTP REST жеткізуші мен клиент үшін қарапайым, дебаг және curl арқылы тексеру оңай. gRPC үшін қажетті жоғары жүктеме не көп қызметтік орта жоқ. Хабарлама жіберудің кейін орындалуы орынды, бірақ практикада сыртқы queue қосылмайды. Supplier GET идемпотентті; retry сатып алу операциясын қайталамайды.

## 8. OpenAPI контракттары
Swagger: `/swagger-ui.html` (redirect) және `/swagger-ui/index.html`. Жалпы контракт `/v3/api-docs`; GroupedOpenApi арқылы `/v3/api-docs/v1` және `/v3/api-docs/v2`. Бекітілген көшірмелер: [v1](openapi-v1.json), [v2](openapi-v2.json). Экспорт тек іске қосылған қолданбадан HTTP арқылы жасалады. Контрактта Info, DTO schema, мысалдар, HTTP статустары, ApiProblem schema және v1 ескіру тақырыптары бар. Springdoc 2.8.9 Boot 3.4.4-пен нақты тест арқылы тексеріледі.

## 9. Бірыңғай қате форматы
Жаңа API-ларда Spring ProblemDetail, application/problem+json және RFC 9457 қолданылады. ApiExceptionHandler қателерді орталықтандырады; instance сұрау жолымен Spring арқылы толады. Bean Validation `@Valid`, `@NotBlank`, `@Size`, `@NotNull` пайдаланады.

```json
{"type":"urn:coffee-flow:error:order_not_found","title":"Not Found","status":404,"detail":"Order not found","instance":"/api/v2/orders/missing","code":"ORDER_NOT_FOUND"}
```

## 10. Қате кодтары

| Код | HTTP | Мағынасы | Клиент әрекеті |
|---|---:|---|---|
| ORDER_NOT_FOUND | 404 | Тапсырыс жоқ | Идентификаторды тексеру |
| VALIDATION_FAILED | 400 | Request body немесе міндетті өріс жарамсыз | Сұранысты түзету |
| INVALID_DRINK | 400 | Enum-да жоқ сусын | LATTE, CAPPUCCINO не ESPRESSO жіберу |
| SUPPLIER_UNAVAILABLE | 503 | Желі, timeout, сыртқы қате, жарамсыз контракт немесе ашық breaker | Біраз уақыттан кейін қайталау |
| SUPPLIER_INGREDIENT_NOT_FOUND | 404 | Жеткізушіде ингредиент жоқ | Ингредиент кодын тексеру; автоматты retry жоқ |

Қор жеткіліксіз болса бұрынғы OrderRejected оқиғасы және REJECTED күйі сақталады; HTTP 409 енгізілген жоқ.

## 11. API v1/v2 салыстыру

| Операция | v1 | v2 |
|---|---|---|
| POST orders | 202, мәтіндік UUID | 202, orderId/customerId/drink/status JSON |
| GET orders/{id} | 200, READY немесе REJECTED мәтіні | 200, нақты деректері бар JSON |
| Қате | ProblemDetail | ProblemDetail |
| Ескіру тақырыптары | Бар | Жоқ |

## 12. Breaking change және backward compatibility
Мәтіндік күйді JSON объектісіне ауыстыру — breaking change. Бұрынғы `/orders` success контракт және бос 404 сақталады: бұл legacy compatibility ерекшелігі. Жаңа міндетті емес response өрісі, белгісіз өрісті елемейтін клиент үшін, үйлесімді; міндетті request өрісін қосу, enum мәнін жою немесе типін өзгерту — үйлесімсіз.

## 13. Deprecation саясаты

| Нұсқа | Күйі | Ескіру күні | Өшіру күні | Көшу нұсқаулығы |
|---|---|---|---|---|
| v1 | Ескірген, жұмыс істейді | 2026-12-07 | 2027-06-07 | v2 URL және JSON өңдеу |
| v2 | Ағымдағы | — | — | Жаңа клиенттер осы нұсқаны қолданады |

Бұл оқу сценарийінің күндері; v1 автоматты өшірілмейді. DeprecationFilter барлық `/api/v1/**`, соның ішінде қате жауаптарға, `Deprecation: @1796601600` (RFC 9745), `Sunset: Mon, 07 Jun 2027 00:00:00 GMT` (RFC 8594), нақты сәйкес v2 жолына `Link: <...>; rel="successor-version"` қосады. Уақыт UTC, көшу кезеңі алты күнтізбелік ай.

## 14. Клиент көшуі
1. POST URL-ін `/api/v2/orders` деп ауыстырып, мәтіндік ID орнына JSON.orderId оқу.
2. GET URL-ін `/api/v2/orders/{orderId}` деп ауыстырып, бүкіл мәтін орнына JSON.status оқу.
3. Қате мәтініне емес, тұрақты code өрісіне сүйену.
4. Бір тапсырысты екі нұсқадан оқып салыстыру; содан кейін v1 қолдануды тоқтату.

## 15. Supplier API
`GET /api/v2/suppliers/ingredients/{ingredient}` SupplierService → SupplierGateway арқылы SupplierAdapter шақырады. Mock `python3 scripts/mock_supplier.py` арқылы 127.0.0.1:8091-де іске қосылады. Ол 200, 404, 500/503, бес секунд кідіріс және белгісіз JSON өрісін қайтарады; admin режимдері тек жергілікті демонстрацияға арналған.

## 16. Anti-Corruption Layer
Сыртқы SupplierIngredientDto адаптерде ғана бар; `@JsonIgnoreProperties(ignoreUnknown=true)` қосымша өрісті елемейді. `toDomain` міндетті өріс, теріс сан және сұралған ингредиентке сәйкестікті тексереді. Сервис пен контроллер сыртқы DTO-ға тәуелді емес; ішкі IngredientAvailability контроллерде жеке AvailabilityResponse DTO-ға ауысады.

```mermaid
flowchart LR
 API[SupplierController] --> Service[SupplierService]
 Service --> Gateway[SupplierGateway]
 Gateway --> Adapter[SupplierAdapter: retry + breaker]
 Adapter -->|RestClient HTTP GET| External[Supplier mock HTTP API]
 External --> DTO[Сыртқы DTO]
 DTO --> Mapper[toDomain]
 Mapper --> Domain[IngredientAvailability]
```

## 17. Timeout
SupplierIntegrationConfig SimpleClientHttpRequestFactory арқылы connect=1s, read=2s орнатады. application.yaml-дан өзгертіледі. Үш әрекет үшін сақтық есебі: `3 × (1 + 2) + 0.2 + 0.4 = 9.6 секунд`. Қосылу бірден орындалып, әр оқу timeout болса шамамен 6.6 секунд. Бұл DNS, жоспарлаушы және операциялық жүйе үстеме уақытын қамтымайтын бюджет; абсолютті wall-clock deadline емес.

## 18. Retry
Resilience4j 2.3.0, max-attempts=3 (алғашқы әрекет қоса), wait-duration=200ms, exponential-backoff=true, multiplier=2. Тек TransientSupplierException: желілік ResourceAccessException, timeout және 500/502/503/504. 404, тұрақты 4xx және жарамсыз JSON/міндетті өріс қайта сұралмайды. Жалған fallback деректері жоқ.

## 19. Circuit Breaker
COUNT_BASED window=20, failure-rate=50%, minimum-number-of-calls=10, open wait=30s, half-open permits=3. Он сұрау кездейсоқ бір сәтсіздіктен ашылмау үшін, үш сынақ қалпына келуді бағалау үшін таңдалды. CLOSED шақыруларды жібереді; OPEN HTTP-ді тоқтатады; 30 секундтан кейін жаңа сұрауда HALF_OPEN сынақтары орындалады. HALF_OPEN нәтижесі қайта жабады не ашады.

AOP order: circuit-breaker-aspect-order=1, retry-aspect-order=2. Сыртқы breaker ішкі retry-дың қорытындысын бір логикалық шақыру ретінде санайды. OPEN қатесі retry тізіміне кірмейді; SupplierService оны SupplierUnavailableException-ға аударады. 404 breaker статистикасында еленбейді.

## 20. Істен шығу сценарийі
Тапсырыс оқиғалары Supplier API-ды шақырмайды, сондықтан оның істен шығуы резервтеуді, баристаны және loyalty-ді тоқтатпайды. Автоматты сатып алу жоқ.

```mermaid
sequenceDiagram
 participant Client
 participant API as SupplierController/Service
 participant CB as CircuitBreaker
 participant Retry
 participant Supplier
 Client->>API: GET supplier availability
 API->>CB: availability
 CB->>Retry: CLOSED
 loop max 3 attempts
 Retry->>Supplier: GET ingredient
 Supplier-->>Retry: 503 / timeout
 end
 Retry-->>CB: TransientSupplierException
 CB-->>API: failed logical call
 API-->>Client: 503 ProblemDetail
 Note over CB: Failure threshold reached → OPEN
 Client->>API: next request
 API->>CB: availability
 CB-->>API: CallNotPermittedException (no HTTP)
 API-->>Client: 503 ProblemDetail
```

## 21. Автоматты тесттер
Бұрынғы сегіз тест сақталған. OrderV1ContractTest мәтіндік UUID/READY және header мәндерін, OrderV2ControllerTest POST JSON, ортақ REJECTED, validation және LowStockDetected-ті тексереді. SupplierAdapterTest қалыпты/қосымша өрісті/міндетті өріссіз/қате JSON/404 және ішкі модель тәуелсіздігін тексереді. ResilienceIntegrationTest Spring AOP және нақты жергілікті HttpServer арқылы retry, timeout, OPEN, HTTP тоқтауын, HALF_OPEN recovery және кофе ағынының тәуелсіздігін дәлелдейді. OpenApiTest топтар мен экспорттардың жарамдылығын тексереді. Соңғы сан және нақты нәтижелер [VERIFICATION_REPORT](VERIFICATION_REPORT.md) ішінде.

## 22. ADR
[ADR-003: URL арқылы API нұсқалау және v1 ескіру саясаты](ADR-003.md).

## 23. Сәйкестік аудиті
Бағалау критерийлері мен ресми өзін-өзі тексерудің әр тармағына арналған файл/әдіс/тест дәлелдері [VERIFICATION_REPORT](VERIFICATION_REPORT.md) ішінде берілген.

## 24. Қорытынды
Іске асыру legacy контрактты, оқиғалар байланысын және жадтағы архитектураны сақтайды. Тапсыру мәртебесі тек соңғы тест және HTTP тексеру нәтижелеріне сүйенеді. Бұл оқу жобасы: жад деректері тұрақты емес, нақты жеткізуші мен UI берілмеген. Соңғы бағаны оқытушы қояды.

Дереккөздер: [Springdoc](https://springdoc.org/), [Resilience4j](https://resilience4j.readme.io/docs/getting-started-3), [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457), [RFC 9745](https://www.rfc-editor.org/rfc/rfc9745), [RFC 8594](https://www.rfc-editor.org/rfc/rfc8594).
