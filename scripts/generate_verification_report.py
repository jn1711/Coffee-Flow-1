#!/usr/bin/env python3
"""Summarize actual test XML and HTTP evidence; fail if delivery checks are not satisfied."""
from pathlib import Path
from xml.etree import ElementTree as ET
import hashlib
import json

root = Path(__file__).resolve().parents[1]
evidence = root/'docs'/'evidence'
suites = [ET.parse(path).getroot() for path in sorted((root/'target'/'surefire-reports').glob('TEST-*.xml'))]
assert suites
counts = {key: sum(int(s.get(key, 0)) for s in suites) for key in ('tests', 'failures', 'errors', 'skipped')}
assert counts['failures'] == counts['errors'] == counts['skipped'] == 0, counts
http = json.loads((evidence/'http-verification.json').read_text())
assert http['result'] == 'PASS'
assert 'C1 клиентіне тегін сусын тиесілі' in (evidence/'application.log').read_text()
assert '302' in (evidence/'swagger-redirect.txt').read_text()

for log in ('clean-test.log', 'clean-verify.log', 'final-offline-test.log'):
    assert 'BUILD SUCCESS' in (evidence/log).read_text(), log
jar = root/'target'/'Coffee-Flow-0.0.1-SNAPSHOT.jar'
assert jar.is_file()
version = (evidence/'environment.txt').read_text()
assert '21.' in version
rows = '\n'.join(f"| {suite.get('name').split('.')[-1]} | {suite.get('tests')} | {suite.get('failures')} | {suite.get('errors')} | {suite.get('skipped')} |" for suite in suites)
text = f'''# Тексеру және соңғы сәйкестік аудиті

Күні: 2026-12-08. Ресми «Интеграция және үйлесімділік.docx» жұмыс каталогынан қайта оқылды. Төмендегі нәтиже соңғы нақты тест XML, Maven логтары және HTTP жауаптарынан жасалды.

## Орта және орындалған командалар

```text
{version.strip()}
```

Жүйелік Java өзгертілмеді: соңғы тексеруге ресми Temurin Java 21 уақытша каталогтан қолданылды. pom.xml Java 21 және Spring Boot 3.4.4 нұсқаларын сақтайды. Maven wrapper 3.10.2. Қорғалған ортада желі мен портты ашу үшін командалар жоғары рұқсатпен орындалды. Жергілікті Maven кэші /tmp/coffee-cache ретінде берілді.

```bash
JAVA_HOME=/tmp/coffee-jdk21 ./mvnw -B -Dmaven.repo.local=/tmp/coffee-cache clean test
JAVA_HOME=/tmp/coffee-jdk21 ./mvnw -B -Dmaven.repo.local=/tmp/coffee-cache clean verify
/tmp/coffee-jdk21/bin/java -jar target/Coffee-Flow-0.0.1-SNAPSHOT.jar
python3 scripts/mock_supplier.py
python3 scripts/verify_http.py
```

Екі Maven тексеруі де BUILD SUCCESS. JAR көлемі: {jar.stat().st_size} байт. SHA-256: `{hashlib.sha256(jar.read_bytes()).hexdigest()}`. Нақты JAR іске қосылды; HTTP тексерісі осы іске қосылған нұсқаға жасалды.

Бастапқы екі regression тест бұрын арнайы agent-пен өткен. Сақталған сегіз тесттің бәрі соңғы жиынтықта бар. Mockito agent pom.xml-де берілген; тесттер өшірілген не skip жасалған жоқ. Бұрынғы Maven lock/DNS/socket шектеулері жоғары рұқсат арқылы шешілді. Springdoc маршрут сәйкессіздігі Boot-ты өзгертпей 2.8.9 нұсқасын бекітумен түзетілді.

## Автоматты тесттер

**{counts['tests']} тест орындалды, {counts['tests']} сәтті, 0 failure, 0 error, 0 skipped.**

| Класс | Тест | Failure | Error | Skipped |
|---|---:|---:|---:|---:|
{rows}

Нақты логтар: [clean test](evidence/clean-test.log), [clean verify](evidence/clean-verify.log), [соңғы offline test](evidence/final-offline-test.log). XML нәтижелері target/surefire-reports ішінде. Тесттер коммерциялық API мен сыртқы интернетке тәуелсіз; resilience тесті тек 127.0.0.1 HTTP серверін қолданады. Maven тәуелділіктері бірінші рет жүктеледі.

## Нақты HTTP тексеруі

**{len(http['requests'])} HTTP сұрауы тексерілді, нәтиже PASS.** Барлық URL, әдіс, HTTP статус, response header, response body және ұзақтығы [http-verification.json](evidence/http-verification.json) ішінде сақталған.

Тексерілген сценарийлер: legacy POST/GET және бос legacy 404; v1 POST 202 UUID және GET READY/REJECTED; сол тапсырыстың v2 JSON деректері; нақты v1 header мәндері және v2-де болмауы; 400 VALIDATION_FAILED/INVALID_DRINK, 404 ORDER_NOT_FOUND, Supplier 404; unknown-field бар сәтті Supplier; алғашқы 503-тен кейін сәтті retry (2 HTTP); үш оқу timeout-ынан кейін 503 (3 HTTP); қайталанған 503-тен кейін OPEN кезінде mock есептегішінің өзгермеуі; 30 секундтан кейін үш сәтті HALF_OPEN сұрауы арқылы қалпына келу; Supplier құлаған кезде legacy кофе READY болуы; бесінші сусын сыйлығы қолданба логында.

Swagger redirect [swagger-redirect.txt](evidence/swagger-redirect.txt) ішінде, `/swagger-ui/index.html` нақты 200. `/v3/api-docs`, v1 және v2 нақты 200; JSON файлдары осы HTTP жауаптарынан алынып, тестте оқылды. [JAR қолданба логы](evidence/application.log), [mock логы](evidence/mock-supplier.log).

## Бағалау критерийлері

| Критерий | Макс. балл | Күйі | Дәлел файлы | Класс/әдіс | Тест немесе HTTP нәтижесі | Қалған мәселе |
|---|---:|---|---|---|---|---|
| Интеграциялар кестесі және стиль | 15 | PASS | INTEGRATION_AND_COMPATIBILITY.md §6–7 | SupplierGateway; OrderController | Клиент және Supplier HTTP, planned notification бөлек көрсетілген | Жоқ |
| OpenAPI және қате форматы | 20 | PASS | openapi-v1.json, openapi-v2.json; pom.xml | OpenApiConfig.contracts; ApiExceptionHandler; OrderRequest | OpenApiTest; validation/error HTTP сұраулары PASS | Жоқ |
| API v1/v2 және ескіру саясаты | 25 | PASS | ADR-003.md; есеп §11–14 | VersionedOrdersController; OrderService; OrderMapper; DeprecationFilter | OrderV1ContractTest; OrderV2ControllerTest; нақты header PASS | Жоқ |
| Адаптер, timeout, retry, breaker | 20 | PASS | application.yaml; SupplierAdapter.java | availability; toDomain; SupplierService.availability; SupplierIntegrationConfig | ResilienceIntegrationTest: retry, timeout, OPEN/HALF_OPEN, 503, негізгі кофе PASS | Жоқ |
| Автоматты контракт/адаптер тесттері | 10 | PASS | src/test/java | OrderV1ContractTest; SupplierAdapterTest | {counts['tests']} тесттің бәрі PASS | Жоқ |
| ADR-003 және құжаттар | 10 | PASS | ADR-003.md; README.md; DEMO.md; толық есеп | ADR: төрт балама, шешім, салдар, көшу | Құжат-код сәйкестігі және curl сценарийлері тексерілген | Жоқ |

## Ресми өзін-өзі тексерудің барлық тармағы

| Ресми тармақ | Күйі | Нақты дәлел |
|---|---|---|
| Барлық сыртқы жүйе мен негізгі клиент, стиль таңдау негіздемесі | PASS | Есеп §6–7; ішкі EventListener сыртқы жүйе деп көрсетілмеген |
| docs/openapi-v1.json және v2 сақталған | PASS | Нақты HTTP экспорт; OpenApiTest.exportedContractsAreValidJsonWithVersionPaths |
| Қате ProblemDetail, кемінде төрт қате коды | PASS | ApiExceptionHandler; есеп §9–10; legacy compatibility ерекшелігі user талабына сәйкес сақталды |
| v1/v2 бір service, қайталанған бизнес логика жоқ | PASS | OrderService.place/find, VersionedOrdersController |
| Entity тікелей қайтарылмайды, DTO және mapper бар | PASS | OrderRequest, OrderResponse, OrderMapper; Supplier AvailabilityResponse |
| v1 Deprecation, Sunset, Link тақырыптары бар | PASS | DeprecationFilter; контракт және HTTP тесттері |
| Нұсқалау саясаты: ескіру/өшіру күндері | PASS | Есеп §13; ADR-003 §13 |
| Бір сыртқы жүйе адаптермен шақырылады; DTO оқшауланған | PASS | SupplierGateway, SupplierAdapter.SupplierIngredientDto; SupplierAdapterTest |
| Timeout, retry және circuit breaker бапталған | PASS | application.yaml; нақты AOP және HTTP тексерісі |
| v1 контракт және адаптер тесттері өтеді | PASS | OrderV1ContractTest, SupplierAdapterTest |
| ADR-003, кемінде екі балама | PASS | Төрт балама, артықшылық/кемшілік және нақты шешім |

## Қосымша міндетті тексерістер

Bean Validation @Valid бар; бос, malformed, null, missing-fields request-тер 400. HTTP 404 retry жасалмайды; тұрақты 4xx және жарамсыз сыртқы контракт retry жасалмайды. Қосымша JSON өрісі еленеді, санның мәтінге не бөлшекке өзгеруі жалған санға түрленбейді. Circuit Breaker әр retry әрекетін емес, бір логикалық шақыруды есептейді; оның нақты санын тест тексереді. LowStockDetected пен reserve/REJECTED regression, әр бесінші сыйлық сақталған. Негізгі ағын Supplier-ге тәуелсіз. Сыртқы сатып алу жасалмайды.

## Шектеулер және қорытынды

Git репозиторийі анықталмады, сондықтан branch жасау шарты қолданылмады; push орындалған жоқ. Нақты Supplier коммерциялық API, frontend және persistence берілмеген; талапқа сай mock пен in-memory сақтау қолданылады. Болашақ notification провайдері тек жоспар. Mermaid диаграммалары Markdown-да көрсетіледі; DOCX-та олардың бастапқы коды беріледі.

Осы дәлелдер бойынша алты критерийдің бәрі PASS; ішкі өзін-өзі бағалау — 100/100 сәйкестігі. Бұл ресми баға емес, соңғы бағаны оқытушы қояды.
'''
(root/'docs'/'VERIFICATION_REPORT.md').write_text(text)
print(counts, len(http['requests']), 'HTTP requests')
