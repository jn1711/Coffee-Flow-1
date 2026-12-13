# Практика 1 — security тармағын тексеру

2026-12-10. Бастапқы коммит `c05adc2`. Java 21.0.13.1, Maven Wrapper 3.10.2, Spring Boot 3.4.4. **43 сценарийдің 35-і өтті.** 8 сценарийге қажет жергілікті TCP серверлері іске қосылмады. Негізгі 40 және тесттік 11 Java файлы компиляцияланды.

## Таратпа материалындағы талаптар

Java файлдары `src/main/java/com/example/coffee/`, тест кластары `src/test/java/com/example/coffee/` ішінде. MockMvc тексерулері Spring контексті, SecurityFilterChain, MVC және нақты қолтаңбалы JWT арқылы орындалды. Жеткізушінің сәтті жауабын SecurityTest тесттік SupplierService арқылы берді.

| PDF талабы | Код және жауапты әдіс | Тексерген тест | Нақты нәтиже |
|---|---|---|---|
| SR-1. Жадтағы пайдаланушылар, BCrypt, тіркелу | security/Accounts.java — Accounts.create, register, loadUserByUsername. security/AuthController.java — register | SecurityTest.seededCredentialsAreBCrypt, registrationCannotAssignAdminAndDuplicateConflicts | Үш бастапқы хеш пен BCrypt matches расталды. Жаңа жазба 201, қайталау 409, тіркеу жауабында үш өріс, рөлі USER |
| SR-2. Ашық әдістер мен жолдар, қалған API аутентификациясы | security/SecurityConfig.java — security. config/OpenApiConfig.java — coffeeApi, allEndpoints | SecurityTest.anonymousAndBasicDenied, actuatorExposure. OpenApiTest.groupedContractsHaveOnlyMatchingPathsAndProblemSchema | Токенсіз legacy/v1/v2 үшін 401. Swagger UI және OpenAPI MockMvc арқылы ашылды. Біріктірілген анықтамада orders үшін bearerAuth көрсетілген, auth операциялары ашық |
| SR-3. USER және ADMIN | api/SupplierController.java — availability. security/SecurityConfig.java — security | SecurityTest.adminCanCheckSupplierStock, registrationCannotAssignAdminAndDuplicateConflicts | Бір жеткізуші маршруты USER үшін 403, ADMIN үшін 200 қайтарды |
| SR-4. Тапсырыстың иесі | service/OrderService.java — place, visible. security/OwnershipService.java — permits. api/OrderController.java — status. api/VersionedOrdersController.java — getV1, getV2, update, delete | SecurityTest.ownershipAcrossVersions (3 параметр), listFiltersByOwner | Үш құру жолының әрқайсысынан алынған ID үш оқу жолында тексерілді. Иесі мен ADMIN оқыды, екінші USER 403 алды. Бөтен PATCH/DELETE 403, өзінікі 204. Тізім рөлге сай сүзілді |
| SR-5. Қауіпсіз қате және DTO | security/SecurityErrors.java — commence, handle. security/AuthController.java — register, login. api/ApiExceptionHandler.java — validation, handle | SecurityTest.wrongCredentialsIndistinguishable, anonymousAndBasicDenied, registrationCannotAssignAdminAndDuplicateConflicts, ownershipAcrossVersions | 401/403 үшін JSON Content-Type және дәл status/error денесі расталды. Қате логин мен қате құпиясөз бірдей жауап берді |
| SR-6. Кіріс валидациясы | security/Credentials.java — isPasswordLengthValid. security/AuthController.java — register, login. api/OrderRequest.java — DTO шектеулері | SecurityTest.invalidCredentialsAreBadRequests, security/CredentialsTest.bcryptLimitCountsUtf8Bytes, OrderV2ControllerTest.validatesAllMalformedBodiesAndMissingFields | Бос, қысқа немесе шектен асқан деректер үшін 400. UTF-8 бойынша 72 байт қабылданды, шектен асқан мән қабылданбады |
| SR-7. Actuator және орта айнымалылары | src/main/resources/application.yml. security/SecurityConfig.java — security, signingKey. security/Accounts.java — конструктор | SecurityTest.actuatorExposure, security/ConfigurationTest.packagedSettingsResolveSecretsFromEnvironment | health/info үшін 200. env, beans, configprops, mappings және health/components үшін токенсіз 401, ADMIN токенімен 403. Төрт айнымалының байланысы мен қате баптаулары тексерілді |
| SR-8. JWT және толық сценарий | security/AuthController.java — login. security/SecurityConfig.java — jwtEncoder, jwtDecoder, security | SecurityTest.jwtClaimsAndRepeatLogin, expiredSignedTokenRejected, malformedAndAlteredTokensRejected, registrationCannotAssignAdminAndDuplicateConflicts. SecurityHttpTest.registerLoginCreateAndReadOverHttp | HS256 қолтаңбасы, sub, roles, 900 секунд және жарамсыз токендерге 401 расталды. Тіркелу → login → JWT → тапсырыс жасау → өз тапсырысын оқу MockMvc арқылы өтті. Нақты TCP тесті серверді аша алмады |

PDF-тегі жұмыс және тапсыру шарттары:

- **1–2-беттер.** Бұрынғы Coffee-Flow коды жадтағы деректермен жалғасқан. Жұмыс тармағы — security. Бастапқы нұсқаның `docs/evidence/clean-verify.log` есебінде 24 тест өткен. Қазіргі рөлдер мен жеке өрістер `docs/access-matrix.md` ішінде көрсетілген.
- **3–4-беттер.** `pom.xml` құрамында Security, Validation, Security Test және OAuth2 Resource Server бар. `@EnableWebSecurity`, `@EnableMethodSecurity`, әдіс пен URL ережелері, соңғы `authenticated()` ережесі және `@PreAuthorize` қолданылған. Тапсырыс иесі SecurityContext арқылы анықталады.
- **5–6-беттер.** Контроллерлерде кіріс DTO-лары мен `@Valid` бар. Берілген кіріс DTO-ларында email немесе оң санды қажет ететін өріс жоқ. SR-1–SR-7 тесттері бар. Толық Maven verify үшін қажетті жасыл нәтиже алынбады.
- **6–7-беттер.** PR мәтіні `docs/PR.md` ішінде, команда мүшелерінің аты-жөні толтырылмаған. Remote бапталмаған. PR ашу және команданың 3 минуттық қорғауы орындалмаған. Swagger сценарийі `docs/DEMO.md` ішінде.

## Maven және HTTP нәтижесі

Maven Central сұранысы `curl: (6) Could not resolve host: repo.maven.apache.org` қатесін берді. Осы тексерісте төрт қажетті артефакт та жергілікті кэштен табылды. Maven lock-файлдарын жазу үшін кэштің көшірмесі /tmp ішінде пайдаланылды.

| Команда | Нәтиже |
|---|---|
| `./mvnw -o -Dmaven.repo.local=/tmp/coffee-m2 clean test` | Компиляция аяқталды. Surefire қорытындысы — 44 жазба, 0 assertion failure, 9 error, 0 skipped. BUILD FAILURE |
| `./mvnw -o -Dmaven.repo.local=/tmp/coffee-m2 clean verify` | Кеңейтілген MockMvc тексерулерімен сол нәтиже. Maven test фазасында тоқтады |
| `jar:jar spring-boot:repackage` (офлайн) | Әдепкі maven-jar-plugin 3.4.2 үшін транзитивті кітапханалар кэште жоқ. Орау осы командада тоқтады |
| `org.apache.maven.plugins:maven-jar-plugin:3.5.1:jar spring-boot:repackage` (офлайн) | Сол компиляцияланған кластардан орындалатын 38 MiB JAR жиналды. Тек осы команда кэштегі орау плагинін қолданды. POM, тесттер және Boot 3.4.4 нұсқасы сақталды |

`java -jar target/Coffee-Flow-0.0.1-SNAPSHOT.jar --server.address=127.0.0.1` командасы төрт уақытша құпиямен іске қосылды. Tomcat 8080 портын ашу кезінде `SocketException: Operation not permitted` алды. Swagger URL-іне curl сұранысы HTTP жауабын ала алмады. Командалардың шығысынан алынған [тексеру үзінділері](evidence/security-verification.txt) сақталған.

**Неліктен Surefire 44 жазба көрсетті?** SecurityHttpTest ішіндегі екі сценарийде Tomcat, ResilienceIntegrationTest ішіндегі алты сценарийде жеткізушінің тест сервері TCP сокетін аша алмады. Түпкі себеп — `java.net.SocketException: Operation not permitted`. ResilienceIntegrationTest класының аяқтау кезеңінде инициализациясы сәтсіз класқа қайта жүгінгенде Surefire аты бос тоғызыншы қате жазбасын қосты. Нәтижесінде 35 сәтті сценарий, 8 бөгелген сценарий және 1 класс деңгейіндегі қате тіркелді.

Swagger UI мен v1/v2 OpenAPI-дің MockMvc жауаптары тексерілді. Тапсырыс иесі, USER/ADMIN, JWT, Actuator және қате кодтары бойынша TCP арқылы дербес растау әлі қажет. Репозиторийдегі `docs/openapi-v*.json` файлдары алдыңғы практиканың HTTP экспорттары.

README және DEMO ішіндегі Bash блоктары `bash -n` арқылы, жергілікті сілтемелер мен mock_supplier.py синтаксисі бөлек тексерілді. Нақты компьютерде қайталауға арналған командалар [README](../README.md) мен [HTTP тексерісінде](DEMO.md) берілген.

## Бағалау

PDF рубрикасы бойынша функционалға арналған **7/10 ұпайға** тесттік дәлел бар: SR-1–2 үшін 3, SR-3–4 үшін 3, SR-5–7 үшін 1. Барлық тесттің өтуіне арналған 2 ұпай және командалық қорғаудың 1 ұпайы расталмаған. SR-8 үшін MockMvc сценарийі өтті, нақты HTTP сынағы ашық қалды. Бонустың мөлшерін таратпа материал белгілемейді.
