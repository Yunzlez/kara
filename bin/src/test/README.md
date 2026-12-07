# Characterization tests

These tests pin down what Kara does **today**, so dependency / framework upgrades can be proven not to change behaviour.
They are not a statement that the current behaviour is *right* (it includes quirks, see `golden/*.txt`), only that it
must not change by accident.

## How it works

* `@SpringBootTest` starts the real application with the `docker` profile (as deployed) on a random port, against a
  **real MySQL**. Flyway migrations and Hibernate `ddl-auto=update` run exactly as in production.
* Each scenario sends HTTP requests (plain JDK `HttpClient`, so the tests do not depend on Spring/Boot versions), and
  records the status, headers and body of every response, plus raw database dumps and the resulting schema.
* Run-specific values (port, UUIDs, timestamps) are normalised and the transcript is compared with the checked-in file in
  `src/test/resources/golden/`. The golden files were recorded on **1.4.3** (Spring Boot 2.6.1), before any upgrade, and re-recorded for 1.6.0 (see ACCEPTED-DIFFERENCES.md).
* Areas covered: capturing requests (all methods, both routes, bodies, headers, query params, limits, MQTT storage),
  bin settings / custom replies / rename / permanent / clear, JSON + HTML log views and paging, static pages, `/code` and
  `/delay`, error pages and routing edge cases (trailing slash, suffixes, CORS), STOMP websocket broadcast, the database
  schema, stored enum ordinals, the cleanup task (expiry, compaction, orphans) and size calculation.
* MQTT against a real broker (`MqttCharacterizationTest`) runs only when `KARA_TEST_MQTT_URL` is set, for example `tcp://127.0.0.1:1883`. Without it only the database side of an MQTT message is tested.

## Running

The schema `kara` is **dropped and recreated on every run**, so only ever use a throw-away database on localhost.
Without `KARA_TEST_DB_URL` the tests are skipped.

    bin/src/test/run-characterization.sh           # starts MySQL (9.7, or KARA_TEST_MYSQL=8.4 ...) and Mosquitto with docker, runs the tests, removes them

or against your own throw-away MySQL:

    export KARA_TEST_DB_URL='jdbc:mysql://127.0.0.1:3306/kara?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true'
    export KARA_TEST_DB_USER=root KARA_TEST_DB_PASSWORD=...
    mvn test

## When a test fails

`target/golden-actual/<name>.txt` holds what the application produced; diff it with `src/test/resources/golden/<name>.txt`.

* Unintended difference: fix the upgrade.
* Difference you have reviewed and accept (e.g. wording of a library's exception message): re-record with
  `mvn test -Dkara.golden.record=true`, review `git diff` on the golden files, and add an entry to
  `src/test/resources/golden/ACCEPTED-DIFFERENCES.md` saying what changed and why it is acceptable.
