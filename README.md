# Coffee-Flow

Spring Boot 3.4.4, Java 21 және Maven қолданатын оқиғалық кофехана REST қызметі. Тапсырыс, қор резервтеу, бариста, хабарлама және әр бесінші сусынға сыйлық ағыны сақталған. Деректер жадта сақталады.

## Іске қосу
Java 21 JDK, Python 3 және Maven wrapper пайдаланыңыз. Wrapper Maven нұсқасын `.mvn/wrapper/maven-wrapper.properties` анықтайды; бөлек Maven орнату міндетті емес.

```bash
python3 scripts/mock_supplier.py
# бөлек терминалда:
./mvnw spring-boot:run
```
Supplier URL `SUPPLIER_BASE_URL` арқылы өзгертіледі; connect/read timeout пен resilience параметрлері application.yaml ішінде.

```bash
./mvnw clean test
./mvnw clean verify
java -jar target/Coffee-Flow-0.0.1-SNAPSHOT.jar
```
Mockito agent pom.xml ішінде бапталған; тесттер интернеттегі коммерциялық API-ды шақырмайды. Maven тәуелділіктері алғашқы жинақта интернеттен алынады; кэш толғаннан кейін `./mvnw -o test` қолданылады.

## API
- Legacy: POST `/orders`, GET `/orders/{id}` — мәтіндік контракт.
- v1: POST `/api/v1/orders`, GET `/api/v1/orders/{id}` — мәтіндік контракт және ескіру тақырыптары.
- v2: POST `/api/v2/orders`, GET `/api/v2/orders/{id}` — құрылымдалған JSON.
- Supplier: GET `/api/v2/suppliers/ingredients/{ingredient}`.
- Swagger: http://localhost:8080/swagger-ui.html немесе http://localhost:8080/swagger-ui/index.html.
- OpenAPI: `/v3/api-docs`, `/v3/api-docs/v1`, `/v3/api-docs/v2`.

```bash
curl -i -X POST localhost:8080/api/v2/orders -H 'Content-Type: application/json' -d '{"customerId":"C1","drink":"LATTE"}'
curl -i localhost:8080/api/v2/orders/missing
curl -i localhost:8080/api/v2/suppliers/ingredients/unavailable
```
Соңғы сұрау жеткізушіден 503 алып, үш әрекеттен кейін SUPPLIER_UNAVAILABLE қайтарады. Жаңа API қателері RFC 9457 форматына сәйкес:
```json
{"type":"urn:coffee-flow:error:order_not_found","title":"Not Found","status":404,"detail":"Order not found","instance":"/api/v2/orders/missing","code":"ORDER_NOT_FOUND"}
```

## Контракт экспорты
Жұмыс істеп тұрған қолданбадан:
```bash
curl -fsS localhost:8080/v3/api-docs/v1 -o docs/openapi-v1.json
curl -fsS localhost:8080/v3/api-docs/v2 -o docs/openapi-v2.json
```

[Толық есеп](docs/INTEGRATION_AND_COMPATIBILITY.md), [ADR-003](docs/ADR-003.md), [демонстрация](docs/DEMO.md), [тексеру және бағалау аудиті](docs/VERIFICATION_REPORT.md). Алдыңғы практиканың материалдары REPORT.md және DELIVERY.md ішінде сақталған.

[Word есебі](docs/Practice_4_Coffee_Flow.docx). Толық HTTP тексерісін таза іске қосылған қызметтермен `python3 scripts/verify_http.py` арқылы қайталауға болады; сценарий қойма қорын жұмсайды.
