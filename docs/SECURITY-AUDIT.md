# Практика 1 бойынша аудит

2026-12-10, JDK 21.0.13.1, Maven Wrapper 3.10.2, Spring Boot 3.4.4. Төмендегі Java файлдарының түбірі `src/main/java/com/example/coffee/`, тесттердің түбірі `src/test/java/com/example/coffee/`.

| Талап | Код күйі және тексерілетін мінез-құлық | Java файлы, класс және әдіс | Тест класы және әдісі | Осы ортадағы нәтиже |
|---|---|---|---|---|
| SR-1 | Енгізілді. BCrypt, жадтағы үш пайдаланушы, атомарлық тіркеу, 201/409, рөл USER | security/Accounts.java, Accounts.create және loadUserByUsername. security/AuthController.java, AuthController.register | SecurityTest.seededCredentialsAreBCrypt, registrationCannotAssignAdminAndDuplicateConflicts | Spring контексті іске қосылмады |
| SR-2 | Енгізілді. Ашық жолдар және қалған сұраныстарды қорғау | security/SecurityConfig.java, SecurityConfig.security | SecurityTest.anonymousAndBasicDenied, SecurityHttpTest.swaggerAndBearerContractOverHttp | HTTP нәтижесі расталмаған |
| SR-3 | Енгізілді. ADMIN жеткізуші қорын сұрайды, USER 403 алады | api/SupplierController.java, SupplierController.availability. security/SecurityConfig.java, SecurityConfig.security | SecurityTest.adminCanCheckSupplierStock, registrationCannotAssignAdminAndDuplicateConflicts | Орындалмады |
| SR-4 | Енгізілді. Principal арқылы иені бекіту, барлық нұсқада жеке оқу, v2 тізімін сүзу және өзгерістерді шектеу | service/OrderService.java, place және visible. security/OwnershipService.java, permits. api/VersionedOrdersController.java, getV1, getV2, update, delete. api/OrderController.java, status | SecurityTest.ownershipAcrossVersions (3 маршрут), listFiltersByOwner | Орындалмады |
| SR-5 | Енгізілді. 401/403 шағын JSON, қауіпсіз DTO және ProblemDetail | security/SecurityErrors.java, commence және handle. api/ApiExceptionHandler.java, validation. api/JsonErrorController.java, error | SecurityTest.wrongCredentialsIndistinguishable, ownershipAcrossVersions, registrationCannotAssignAdminAndDuplicateConflicts | HTTP нәтижесі расталмаған |
| SR-6 | Енгізілді. Бос мән, ең аз ұзындық және BCrypt 72 байт шегі | security/Credentials.java, isPasswordLengthValid. security/AuthController.java, register және login. api/OrderRequest.java, жазба компоненттері | security/CredentialsTest.bcryptLimitCountsUtf8Bytes, SecurityTest.invalidCredentialsAreBadRequests | Bean Validation тесті өтті. Екі HTTP маршруты тексерілмеді |
| SR-7 | Енгізілді. Төрт орта айнымалысы, health/info, қате хабарламаларын шектеу | security/SecurityConfig.java, signingKey және security. security/Accounts.java, конструктор. src/main/resources/application.yml | security/ConfigurationTest.packagedSettingsResolveSecretsFromEnvironment, SecurityTest.actuatorExposure | Spring YAML loader және environment binding тесті өтті. Actuator HTTP тексерісі орындалмады |
| SR-8 | Енгізілді. HS256, 900 секунд, stateless Bearer, тіркелуден тапсырысты оқуға дейінгі сценарий | security/SecurityConfig.java, jwtEncoder, jwtDecoder және security. security/AuthController.java, login | SecurityTest.jwtClaimsAndRepeatLogin, expiredSignedTokenRejected, malformedAndAlteredTokensRejected. SecurityHttpTest.registerLoginCreateAndReadOverHttp | JWT интеграциялық тесттері орындалмады |

## Орындау нәтижесі

- `./mvnw clean test` және `./mvnw clean verify` уақытша жазылатын Maven кэшімен іске қосылды. Екеуі де тәуелділіктерді жинау кезеңінде BUILD FAILURE берді. Maven Central домені DNS арқылы шешілмеді. Кэште Boot 3.4.4 security, actuator, oauth2-resource-server стартерлері және spring-security-test 6.4.4 жоқ.
- Кэштегі жобаның бұрынғы тәуелділіктерімен Java бастапқы файлдарының тәуелсіз бөлігі javac арқылы компиляцияланды. JUnit Platform Launcher арқылы CredentialsTest (1), ConfigurationTest (1), SupplierAdapterTest (8), LoyaltyListenerTests (1) орындалды. Нәтиже **11/11**, қате 0. Жаңа екі unit-тестің нәтижесі осы есепке кіреді.
- Жаңа 16 тест әдісі параметрлерді есептегенде 19 JUnit орындалуын береді. Бұрынғы 24 орындалумен бірге толық жиында 43 сценарий бар. Барлық 43 сценарий өткенін дәлелдейтін есеп жоқ.
- Жаңа JAR жиналмады. Нақты HTTP арқылы Swagger UI, OpenAPI, login және JWT тексерулері аяқталмады. docs/evidence ішіндегі бастапқы логтар мен docs/openapi-v*.json алдыңғы практиканың материалдары.
- Оқиғалар, бизнес тыңдаушылары, InventoryStore және SupplierAdapter бастапқы тармақпен салыстырылды. Сол файлдарда өзгеріс жоқ. Бұрынғы HTTP тесттеріне тиісті USER немесе ADMIN контексті қосылды.

## Бағалау

Таратпа материалында аутентификацияға 3, авторизацияға 3, деректерді қорғауға 1, өткен тесттерге 2 және командалық қорғауға 1 ұпай берілген. JWT бонусының сандық салмағы көрсетілмеген. Код бойынша алғашқы 7 ұпайға шешім ұсынылды. HTTP мінез-құлқы мен толық жасыл жинақ расталмағандықтан, дәлелденген жиынтық ұпайды анықтау мүмкін емес. Командалық қорғауды оқытушы бағалайды.
