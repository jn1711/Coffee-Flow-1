# Демонстрация: 4-практика

Командаларды Coffee-Flow түбірінде орындаңыз. Java 21 және Maven wrapper қажет; mock үшін Python 3 жеткілікті. Қорды қайта толтыру үшін қолданбаны қайта іске қосыңыз.

## 1. Қызметтерді іске қосу
Бірінші терминал:
```bash
python3 scripts/mock_supplier.py
```
Екінші терминал:
```bash
./mvnw spring-boot:run
```

## 2. Swagger және контракттар
Браузерде http://localhost:8080/swagger-ui.html ашыңыз. Екі топты кезекпен таңдаңыз.
```bash
curl -i http://localhost:8080/swagger-ui.html
curl -I http://localhost:8080/swagger-ui/index.html
curl -fsS http://localhost:8080/v3/api-docs
```

## 3–7. Тапсырыс және көшу
Үшінші терминалда нақты response ID-сын қолданыңыз:
```bash
BASE=http://localhost:8080
ID=$(curl -fsS -X POST "$BASE/api/v1/orders" -H 'Content-Type: application/json' -d '{"customerId":"C1","drink":"LATTE"}')
printf '%s\n' "$ID"
curl -i "$BASE/api/v1/orders/$ID"
curl -i "$BASE/api/v2/orders/$ID"
curl -i -X POST "$BASE/api/v2/orders" -H 'Content-Type: application/json' -d '{"customerId":"C2","drink":"ESPRESSO"}'
```
v1 GET мәтіндік READY, v2 JSON қайтарады. v1 response-та Deprecation, Sunset, нақты ID-мен Link бар; v2-де жоқ.

## 8–9. ProblemDetail
```bash
curl -i "$BASE/api/v2/orders/missing"
curl -i -X POST "$BASE/api/v2/orders" -H 'Content-Type: application/json' -d '{}'
curl -i -X POST "$BASE/api/v2/orders" -H 'Content-Type: application/json' -d '{"customerId":"C1","drink":"UNKNOWN"}'
curl -i -X POST "$BASE/api/v1/orders" -H 'Content-Type: application/json' -d '{'
```
404 ORDER_NOT_FOUND, 400 VALIDATION_FAILED және INVALID_DRINK; application/problem+json.

## 10. Supplier сәтті жауап және белгісіз өріс
```bash
curl -i http://localhost:8091/ingredients/beans
curl -i "$BASE/api/v2/suppliers/ingredients/beans"
curl -i "$BASE/api/v2/suppliers/ingredients/missing"
```
Mock-тың newField өрісі ішкі жауапқа таралмайды; missing 404, retry жоқ.

## 11–13. Retry, OPEN және 503
Алдымен есептегішті нөлдеп, бірінші әрекет қате, екіншісі сәтті болатын режим:
```bash
curl -fsS -X POST http://localhost:8091/__admin/mode -H 'Content-Type: application/json' -d '{"mode":"recover"}'
curl -i "$BASE/api/v2/suppliers/ingredients/beans"
curl -fsS http://localhost:8091/__admin/stats
```
`calls:2` — нақты retry. Енді істен шығару:
```bash
curl -fsS -X POST http://localhost:8091/__admin/mode -H 'Content-Type: application/json' -d '{"mode":"down"}'
for i in $(seq 1 15); do
  curl -sS -o /tmp/coffee-problem.json -w '%{http_code}\n' "$BASE/api/v2/suppliers/ingredients/beans"
done
cat /tmp/coffee-problem.json
curl -fsS http://localhost:8091/__admin/stats
curl -i "$BASE/api/v2/suppliers/ingredients/beans"
curl -fsS http://localhost:8091/__admin/stats
```
Есептегіш өсуін тоқтатса OPEN күйі сыртқы HTTP-ді тоқтатты. 503 ProblemDetail жалған дерек бермейді. Нақты сан алдыңғы window тарихына байланысты.

Қалпына келу: normal режимге ауыстырып, 30 секунд күтіңіз; HALF_OPEN үшін үш сәтті сұрау:
```bash
curl -fsS -X POST http://localhost:8091/__admin/mode -H 'Content-Type: application/json' -d '{"mode":"normal"}'
sleep 31
for i in 1 2 3; do curl -i "$BASE/api/v2/suppliers/ingredients/beans"; done
```
Timeout: клиент шамамен 6.6 секундта үш оқу timeout-ынан кейін 503 береді (DNS/ОЖ үстемесі болуы мүмкін).
```bash
curl -i --max-time 15 "$BASE/api/v2/suppliers/ingredients/timeout"
```

## 14. Жеткізуші құласа да кофе жұмыс істейді
```bash
curl -fsS -X POST http://localhost:8091/__admin/mode -H 'Content-Type: application/json' -d '{"mode":"down"}'
curl -i "$BASE/api/v2/suppliers/ingredients/beans"
ID2=$(curl -fsS -X POST "$BASE/orders" -H 'Content-Type: application/json' -d '{"customerId":"offline","drink":"ESPRESSO"}')
curl -i "$BASE/orders/$ID2"
```
Қор болса READY; қор таусылса қалыпты бизнес нәтижесі REJECTED, Supplier қатесіне тәуелді емес.

## 15. Тесттер және экспорт
```bash
./mvnw clean test
./mvnw clean verify
curl -fsS "$BASE/v3/api-docs/v1" -o docs/openapi-v1.json
curl -fsS "$BASE/v3/api-docs/v2" -o docs/openapi-v2.json
python3 -m json.tool docs/openapi-v1.json > /dev/null
python3 -m json.tool docs/openapi-v2.json > /dev/null
```
Экспорт тесті осы HTTP-ден алынған файлдарды оқиды. Нәтижелер target/surefire-reports және VERIFICATION_REPORT.md ішінде.

## 16. Архитектураны қорғау
ADR-003.md ішіндегі төрт баламаны, INTEGRATION_AND_COMPATIBILITY.md ішіндегі интеграциялар кестесін және AOP ordering негіздемесін көрсетіңіз. Соңында нақты тест/HTTP дәлелдерін VERIFICATION_REPORT.md арқылы көрсетіңіз.
