# Coffee-Flow

Java 21 және Spring Boot 3.4.4 негізіндегі кофехана сервисі. Тапсырыс оқиғалары қоймадағы қорды резервтейді, баристаны хабардар етеді және әр бесінші дайын сусынды адалдық бағдарламасында белгілейді. Пайдаланушылар мен тапсырыстар жадта сақталады.

## Іске қосу

JDK 21 және Maven Wrapper пайдаланыңыз. Алғашқы жинауға Maven Central немесе тәуелділіктері толық Maven кэші керек. Төмендегі командаларды Bash-та Coffee-Flow каталогынан орындаңыз. Әр пайдаланушыға бөлек, кемінде 8 таңбалық құпиясөз енгізіңіз. BCrypt шегі UTF-8 бойынша 72 байт.

```bash
read -rsp 'admin құпиясөзі: ' ADMIN_PASSWORD; echo
read -rsp 'user1 құпиясөзі: ' USER1_PASSWORD; echo
read -rsp 'user2 құпиясөзі: ' USER2_PASSWORD; echo
export ADMIN_PASSWORD USER1_PASSWORD USER2_PASSWORD
export JWT_SECRET="$(openssl rand -hex 32)"
./mvnw clean test && ./mvnw clean verify && java -jar target/Coffee-Flow-0.0.1-SNAPSHOT.jar
```

Екі Maven іске қосуында да Surefire қорытындысын тексеріңіз. Толық жиында 43 сценарий бар. HTTP тесттері жергілікті уақытша TCP портын ашады. Тәуелділіктер түгел кэштелген болса, Maven командаларында `./mvnw -o` қолданыңыз.

Әзірлеу кезінде қолданбаны сол терминалда `./mvnw spring-boot:run` командасымен де іске қосуға болады. Әкімшілік жеткізуші сценарийі үшін екінші терминалда `python3 scripts/mock_supplier.py` іске қосыңыз. Әдепкі жеткізуші мекенжайы `http://localhost:8091`. Оны `SUPPLIER_BASE_URL` өзгертеді.

Spring Boot іске қосқан процестің environment айнымалыларын оқиды. `application.yml` төрт міндетті құпияны `${...}` арқылы байланыстырады. IDE қолдансаңыз, сол айнымалыларды Run Configuration-ға енгізіңіз. Қаласаңыз, `.env.example` файлын жергілікті `.env` ретінде көшіріп, shell синтаксисімен толтырыңыз. Бұл жағдайда іске қосар алдында `set -a; source ./.env; set +a` орындаңыз. Spring Boot .env файлын өздігінен жүктемейді. Тесттер уақытша мәндерді өздері жасайды.

## Swagger UI

[Swagger UI ашу](http://localhost:8080/swagger-ui/index.html). Анықтамалар тізімінен **Coffee-Flow** таңдаңыз. **Auth → register** сұранысымен username және password жіберіңіз. **login** жауабынан `accessToken` көшіріп, **Authorize** терезесіне токеннің өзін енгізіңіз. Swagger сұранысқа Bearer префиксін қосады.

**Orders** бөлімінде `POST /api/v2/orders` үшін `{"customerId":"C1","drink":"LATTE"}` жіберіңіз. Жауаптағы `orderId` арқылы күйін оқыңыз. **Logout** жасап, басқа USER токенімен сол ID-ді сұрағанда 403 күтіледі. Дайын `user1` мен `user2` USER рөлін, `admin` ADMIN рөлін алады. Әрқайсысы үшін login-де орнатылған құпиясөзін қолданыңыз. ADMIN барлық тапсырыстарды көреді және **Admin** бөлімінен жеткізушідегі қорды тексереді.

Толық OpenAPI JSON мекенжайы `/v3/api-docs`. Нұсқа бойынша келісімшарттар `/v3/api-docs/v1` және `/v3/api-docs/v2` арқылы ашылады. Репозиторийдегі екі JSON файл алдыңғы HTTP экспортын сақтайды. Жаңа сервер іске қосылғанда экспортты жаңарту командалары:

```bash
curl -fsS localhost:8080/v3/api-docs/v1 -o docs/openapi-v1.json
curl -fsS localhost:8080/v3/api-docs/v2 -o docs/openapi-v2.json
```

[Қолжетімділік матрицасы](docs/access-matrix.md) · [Қауіпсіздік механизмдері](docs/SECURITY.md) · [3 минуттық демо](docs/DEMO.md) · [Тексеру нәтижелері](docs/SECURITY-AUDIT.md) · [PR мәтіні](docs/PR.md)

Алдыңғы практиканың бизнес-келісімшарттары мен архитектуралық шешімі [интеграция сипаттамасында](docs/INTEGRATION_AND_COMPATIBILITY.md) және [ADR-003 құжатында](docs/ADR-003.md) берілген.

## Pull Request ашу

Жеткізілген көшірмеде Git тарихы мен remote болмағандықтан, жергілікті main бастапқы көшірмені сақтайды. Жаңа бос GitHub репозиторийіне жариялау үшін GitHub CLI орнатылған ортада келесі командаларды қолданыңыз. Атауын нақты репозиториймен ауыстырыңыз.

```bash
git remote add origin https://github.com/OWNER/REPO.git
git push -u origin main
git push -u origin security
gh pr create --base main --head security --title "Практика 1 — Coffee-Flow Spring Security" --body-file docs/PR.md
```

Егер түпнұсқа репозиторийдің өз тарихы бар болса, оның клонында негізгі тармақтан security тармағын ашып, осы өзгеріс коммитін cherry-pick арқылы көшіріңіз. Сол кезде PR түпнұсқа негізгі тармақпен салыстырылады.
