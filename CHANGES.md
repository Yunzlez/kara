# 1.4.0
- Added github link to home page
- Added version to home page
- Fixed UI for headers
- Removed non-functioning cookie system
- Cleaned up empty projects
- Cleaned up dependencies
- Upgraded spring boot to 2.3.x
- Migrated to MySQL 8 
- Migrated to Java 11
- Migrated to InnoDB

# 1.4.1
- Updated Log4j to 2.15.0 to fix CVE-2021-44228

# 1.4.2
- Updated Log4j to 2.16.0 to fix CVE-2021-45046
- Updated Spring boot to 2.6.1
- Updated Spring to 5.3.13
- Updated SLF4J to 1.7.32
- Updated jackson to 2.13.0
- Updated guava to 31.0.1
- Updated MySQL connector to 8.0.25
- Updated Flyway to 8.1.0
- Updated jakarta XML to 2.3.3
- Cleaned up POM file

# 1.4.3
- Updated Log4j to 2.17.0 to fix CVE-2021-45105
- Updated Lang3 to 3.12.0

# 1.4.4
- Stage 1 of the upgrade: dependency and Java upgrades only, no functional changes
- Java 11 -> 17 (build target and Docker image)
- Spring Boot 2.7.18, Spring 5.3.39, Spring Integration 5.5.20, Hibernate 5.6.15, Thymeleaf 3.0.15
- Imported Spring Boot/Framework BOMs; pinned Tomcat 9.0.124 and snakeyaml 1.33
- Updated Log4j 2.25.6, slf4j 1.7.36, Jackson 2.13.5, Flyway 8.5.13, Guava 33.4.8, Lang3 3.20.0
- MySQL connector stays on mysql:mysql-connector-java, 8.0.25 -> 8.0.28 (see note below)
- Added flyway-mysql (MySQL support was split out of flyway-core in Flyway 8.2; without it startup fails)
- Pinned protobuf-java 3.25.5 (transitive dependency of the MySQL connector, only used for X DevAPI)
- Fixed compilation against Boot 2.5+ (removed @Override on ErrorController.getErrorPath)
- Fixed Dockerfile (Java 17 JRE, correct jar name)
- Note: MySQL Connector/J 8.0.29 and later write non-ASCII text to the latin1 tables differently (UTF-8 bytes instead
  of latin1 bytes), which garbles existing and new data. 8.0.28 is the last release that behaves like 8.0.25 and is
  therefore pinned. Moving to a current driver needs a decision about the table character set (planned for 1.5).
- Added characterization tests (bin/src/test, see README there) that pin down the behaviour of 1.4.3
- Fixed the 500 error page: the stack trace block no longer fails to render with Thymeleaf 3.0.12+ (it was cut off since 1.4.2)
- Fixed the error controller: errors on POST/PUT/DELETE/PATCH requests now show the 500 page instead of an empty 405, and opening /error directly shows the 404 page instead of throwing


# 1.5.0
- Stage 2 of the upgrade: Spring Boot 3.5.16 (Spring 6.2, Hibernate 6.6, Tomcat 10.1, Jackson 2.21, Spring Integration 6.5), Java 17
- javax.* -> jakarta.*
- MySQL Connector/J 9.7.0 and Flyway 11.20.3 for MySQL 9.7. Flyway only logs a warning for MySQL versions newer than 9.4 (the newest it was tested with, in every release up to 13.x)
- Log4j: log4j-slf4j2-impl (SLF4J 2)
- Hibernate 6 keeps working on existing databases: `ddl-auto=update` only adds missing tables, columns and constraints, as in Hibernate 5. A custom dialect (`KaraMySQLDialect`) stops Hibernate 6 from changing the type or length of columns that already exist (it would otherwise e.g. turn `text` into `varchar(255)` and truncate data), and foreign key names of the 1.4.x schema are pinned in the entity mappings so no duplicate constraints are added; request method and reply status are still stored as the old enum ordinals
- Trailing slash matching kept for all routes; JSON property order kept
- Characterization tests: legacy-data test, MQTT broker test, MySQL 9.7 in the helper script (see bin/src/test/README.md and golden/ACCEPTED-DIFFERENCES.md for what differs from 1.4.x)
- Frontend: version on the home page now says 1.5.0 (it still said 1.4.3); jQuery 3.7.1 (was 3.2.1 / 3.5.1, both with known XSS issues), SockJS 1.6.1 and Mustache 4.2.0 (both served from /js now, not from a CDN), clipboard.js 2.0.11, and the API docs page pins Redoc 2.5.4 instead of the floating `redoc@next`. Semantic UI 2.2.12 replaced by Fomantic UI 2.9.4 (fonts are now bundled instead of loaded from Google Fonts; a few CSS rules in main.css keep the accordion and input layout as it was), highlight.js 9.12.0 by a 11.12.0 build with the same two languages (javascript, json). stomp.js 2.3.3 is unchanged

# 1.6.0
- Spring Boot 4.2.0 (Spring Framework 7.1, Hibernate 7.4, Jackson 3, Tomcat 11, Spring Integration 7.2), Java 21 (build and Docker image), Guava 33.8.0, commons-lang3 3.22.0, compiler plugin 3.16.0, surefire 3.6.1
- Behaviour kept as in 1.5.0: JSON output, trailing slash matching, lower case header names, no CHECK constraints, add-only `ddl-auto=update`, MQTT and Flyway (see bin/src/test/resources/golden/ACCEPTED-DIFFERENCES.md for the few HTTP-level differences: `Content-Length` instead of chunked, relative `Location` on redirects, no `Vary` header on non-CORS requests)
- Settings page: the Add/Remove header buttons now work on bins that already have headers (Add did nothing, and new rows could overwrite an existing one)
- Eclipse Paho MQTT client stays at 1.2.5, the latest release
- A negative `page` or `limit` parameter now gives a 400 instead of a 500
- Frontend: the settings, cancel and empty buttons no longer append to the query string (`/log?page=1` + settings gave `/log?page=1/settings`, an error)

# 1.6.1
- `GET /api/v1/bins` (list all bins) is off by default and answers 404, because knowing a name is enough to read or clear a bin. Set `list.bins.enabled=true` (or `LIST_BINS_ENABLED=true`) to turn it back on
- Settings page: added a note that anyone who guesses a custom name can see, change and clear the bin
- MQTT: requests are published to `/log/<bin>` again. Nothing was published in at least 1.4.0 up to 1.6.0, because the MQTT service was never handed to the request controller
- Delays: a rejected delay request no longer raises the limit on simultaneous delays (`max.concurrent.delay`)
- README: updated for Java 21 and 1.6.x, corrected the run command and the MQTT defaults, added Docker build instructions and the MQTT topics
