# KARA
## Kara, another request analyzer
an HTTP bin in Java

Test it out at [https://kara.rest](https://kara.rest)

I made this for me an my colleagues, tailored to our needs.

## Features
 * Websocket interface
 * Custom response bodies
 * REST api for retrieving bins, results or parts thereof (See the openApi definition)
 * MQTT support
 * Docker image: build it yourself, see below (the images on [Docker Hub](https://hub.docker.com/r/yunzlez/kara/) are old)
 
## Stuff I wanna do at some point
 * Replace thymeleaf interface with React, or something
 * Support custom headers & cookies in the response
 * Support simple template responses (Some work already done, such as an ANTLR4 grammar)
 * Statistics (With fancy graphs)
 * Scriptable responses
 * Externalize configuration
 * Support for something else than MySQL
 
## How to run
You need:
 * Java 21
 * Maven, to build it
 * MySQL 8 or 9, with an empty schema called `kara` (other names are not supported)
 * An MQTT broker, only if you want MQTT

You do:
 * `mvn package`
 * `java -Xmx128M -Dspring.profiles.active=docker -jar bin/target/kara-bin-1.6.1.jar`, with the environment variables below. Setting an Xmx is a good idea, I found 128M to be a good value.

Kara listens on port 3400.

The `docker` profile (which also works without Docker) reads these environment variables:
* DATABASE_URI -> The database host, optionally with a port (not a jdbc string)
* DATABASE_USR -> DB user
* DATABASE_PWD -> DB password
* MQTT_ENABLED -> Whether to enable MQTT (default false)
* MQTT_ENDPOINT -> The MQTT broker URI, for example `tcp://localhost:1883`
* LIST_BINS_ENABLED -> Whether `GET /api/v1/bins` lists all bins (default false)

You can also pass the following options using -D. They have to come before `-jar`:
* spring.datasource.url -> JDBC connection string. Use 'kara' as the schema, other names are not yet supported
* spring.datasource.username -> DB username
* spring.datasource.password -> DB password
* server.forward-headers-strategy -> `framework` if running behind a proxy (default in the `docker` profile). Kara needs this to detect the base URL.
* server.port -> The port to listen on (default 3400)
* mqtt.broker.url -> broker to use if MQTT is enabled
* mqtt.enabled -> enable MQTT
* mqtt.clientid -> Client id used for receiving messages
* list.bins.enabled -> Whether `GET /api/v1/bins` lists all bins (default false)
* logging.level.be.zlz.kara -> The logging level

Obviously, you can mix these up with the environment variables.

If the first start fails with `Public Key Retrieval is not allowed` (MySQL's default login method since version 8), pass the full URL yourself:
`"-Dspring.datasource.url=jdbc:mysql://<host>/kara?serverTimezone=UTC&useSSL=false&allowPublicKeyRetrieval=true"`. Only do that if you trust the network between Kara and MySQL.

### With Docker
    mvn package
    docker build -t kara bin
    docker run -p 3400:3400 -e DATABASE_URI=<host> -e DATABASE_USR=<user> -e DATABASE_PWD=<password> kara

## Who can see a bin
There are no logins: anyone who knows the name of a bin can see, change and clear it. New bins get a random name that is practically impossible to guess, but a custom name can be guessed.

`GET /api/v1/bins` gives away every name, so it answers 404 unless you set `list.bins.enabled=true`. Only do that on a private installation.

## MQTT
With MQTT enabled, every bin has two topics on the broker:
* `/bin/<name>` -> messages you publish here are stored in the bin, like an HTTP request
* `/log/<name>` -> Kara publishes the body of everything the bin receives here, over HTTP or MQTT. Requests without a body, and bodies over 32768 characters, are not published.

Anyone who can subscribe to `/log/#` or `/bin/#` on the broker sees the messages of all bins, so restrict that on the broker if it is public.
