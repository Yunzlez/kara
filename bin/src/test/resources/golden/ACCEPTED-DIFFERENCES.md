# Accepted differences from 1.4.3

The golden files were recorded on 1.4.3 (Spring Boot 2.6.1). Anything listed here was reviewed and accepted when the
golden file was re-recorded; `git log -p` on a golden file shows the exact change.

## 1.4.4 (Spring Boot 2.7.18, Spring 5.3.39, Tomcat 9.0.124, Java 17)

| Golden file | Change | Why it is acceptable |
|---|---|---|
| `capture-all-methods` | `HEAD /bin/{uuid}` no longer has a `Transfer-Encoding: chunked` header | Tomcat 9.0.124 no longer sends it on an empty HEAD response. Status (400), headers and (empty) body are otherwise identical. |
| `lifecycle-and-listing` | The error page for `?page=-1` shows `Page index must not be less than zero` instead of `...zero!` (and is 1 byte shorter) | Wording of an exception message inside Spring Data. The status code and page are unchanged. |

## 1.4.4: intentional bug fix, error page template

| Golden files | Change | Why |
|---|---|---|
| every golden containing the 500 error page (`capture-bodies-headers-params`, `code-endpoint`, `delay-endpoints`, `error-pages-and-routing`, `html-settings-form`, `lifecycle-and-listing`, `log-views`) | The error page is now rendered completely: it ends with the stack-trace block, the closing tags and the scripts, and is sent chunked instead of with a `Content-Length` | Since Thymeleaf 3.0.12 (1.4.2) the template `kara-error.html` threw `Instantiation of new objects and access to static classes is forbidden` while rendering the stack trace, which cut every 500 page off after the header. The template no longer calls `T(java.lang.System)`; it splits the trace on a newline instead. |

## 1.4.4: intentional bug fixes, `/error` controller

| Golden files | Change | Why |
|---|---|---|
| `capture-bodies-headers-params`, `rename-permanent-clear`, `settings-custom-reply` | An unhandled exception on a non-GET request (POST/PUT/DELETE/PATCH) now returns the 500 error page. It used to return an empty `405` with `Allow: GET` | `/error` was mapped with `@GetMapping`, but the container forwards the error with the method of the failed request, so the error page itself was rejected. `/error` now accepts every method. |
| `error-pages-and-routing` | `GET /error` requested directly returns the 404 page with status 404. It used to return a 500 (NullPointerException) | The controller assumed the container always set the error attributes. With none present there is nothing to show, so it is treated as not found. |

The stack frames themselves are elided in the golden files (they differ per library version); the exception line is kept.

## 1.5.0 (Spring Boot 3.5.16, Spring 6.2, Hibernate 6.6, Tomcat 10.1, Jackson 2.21, Connector/J 9.7.0, Flyway 11.20.3)

Compared with the 1.4.4 goldens. The database schema (columns, indexes, 11 foreign keys incl. their names), the stored
enum ordinals, rows written by 1.4.x, JSON bodies and property order, the cleanup task, websocket frames and MQTT in/out
are all identical. What changed:

| Golden files | Change | Why it is acceptable |
|---|---|---|
| error pages in `capture-bodies-headers-params`, `rename-permanent-clear`, `settings-custom-reply`, `lifecycle-and-listing` | The exception line says `jakarta.servlet.ServletException: Request processing failed: <cause>` instead of `NestedServletException: Request processing failed; nested exception is <cause>`; Hibernate/Spring Data messages now carry the SQL error and statement (e.g. `Duplicate entry ... for key ...`) | Wording of exceptions in Spring 6 / Hibernate 6. Statuses and pages are unchanged. |
| `html-settings-form`, `legacy-data`, `log-views` | A 406 response now carries an `Accept:` header listing the supported types | Spring 6.2 adds it. `GET /bin/{uuid}/log/settings` still answers 406 for `Accept: text/html`, as in 1.4.x. The *order* of the listed types (for example `text/html, application/json` vs `application/json, text/html`) is not guaranteed: it follows handler registration order, which can differ between JVMs and builds, so the tests compare the list sorted. |
| `pages-and-static` | `.js` files are served as `text/javascript` instead of `application/javascript` | Tomcat 10.1 / Spring 6 MIME mapping (RFC 9239). |
| `error-pages-and-routing` | `HEAD /api/v1/bins` no longer has a `Content-Length` header | Spring 6 no longer computes it for HEAD. |
| `error-pages-and-routing` | `GET //` (a double slash) is a 404 page; it served the home page before | Tomcat 10.1 no longer collapses `//` in the path. Not a URL anything links to. |
| `log-views`, `size-calculation` | The rows of the request header table on the HTML log page are listed in a different order | They come from a `HashMap`; Hibernate 6 fills it differently. The set of headers is identical, the JSON views are unaffected. |

Deliberately kept the same on 1.5.0 (these would otherwise have changed with the framework upgrade):
* trailing slashes still match (`/api/v1/bins/`): `WebConfig` re-enables `setUseTrailingSlashMatch`, which Spring 6 turned off;
* `Request.method` and `Reply.code` are still stored as the Spring 5 enum ordinals (`HttpMethodConverter`, `HttpStatusConverter`), and `method` is still serialised as a plain name even though `HttpMethod` is no longer an enum;
* the JSON property order of `BinDto` (`@JsonPropertyOrder`), because `-parameters` (required by Spring 6.1+) would put constructor properties first;
* `ddl-auto=update` behaves as in Hibernate 5: it only adds what is missing and never changes the type or length of an existing column (Hibernate 6 would turn e.g. `text` into `varchar(255)`, which truncates data). This is done by `KaraMySQLDialect`, so it holds for any column in any production schema; the mappings additionally pin `reply.body`, `request.body`, `request_query_params.query_params` and `bin_config.config_key` for fresh databases, and the Hibernate 5 foreign key names so no second set of constraints is added.

Everything else (all responses, database contents, schema, stored enum ordinals, cleanup task results, websocket
frames) is identical to 1.4.3.

## Frontend update (after 1.5.0)

The goldens were re-recorded after the frontend library updates (see `CHANGES.md`). The only differences are the version
number on the home page, the script URLs / SRI hash (jQuery 3.7.1, Redoc 2.5.4, SockJS and Mustache now served from
`/js`), and the size and hash of the static files `main.css` and `main.js` (`pages-and-static`). Server behaviour is unchanged.

## 1.6.0 (Spring Boot 4.2.0, Spring 7.1, Hibernate 7.4, Tomcat 11, Jackson 3.1, Java 21)

Compared with the 1.5.0 goldens (which were re-recorded for 1.6.0; the differences below are the whole diff apart from the
frontend library updates that came in with 1.5.0+, see the `CHANGES.md` entry: jQuery, SockJS, Mustache, Redoc, the new
version number and static file sizes). The database schema (including constraint names and no CHECK constraints), stored
enum ordinals, rows written by older versions, JSON bodies (property names, order, date format `+00:00`), stored header
names (lower case), websocket frames, MQTT in/out and the cleanup task are identical.

| Golden files | Change | Why it is acceptable |
|---|---|---|
| most files with HTTP transcripts | Responses of the REST endpoints carry `Content-Length` where they used `Transfer-Encoding: chunked` | Spring 7 / Jackson 3 write JSON into a buffer before sending. Same bytes. |
| files with a redirect (`lifecycle-and-listing`, `rename-permanent-clear`, ...) | `Location: /bin/<uuid>/log` instead of `Location: http://host:port/bin/<uuid>/log` | Servlet 6.1 (Tomcat 11) no longer turns redirects into absolute URLs. Relative references are valid (RFC 9110) and every browser/HTTP client resolves them; the REST API already used relative `Location` headers. |
| almost all | The `Vary: Origin` / `Vary: Access-Control-Request-*` response headers are gone for requests without an `Origin` header | Spring 7 only adds them for CORS requests. |
| `settings-custom-reply` | A custom reply header `Content-Type: ignored` (not a media type) no longer makes the response `Content-Type: ignored`; the mime type of the reply is used | Spring 7 refuses to write a response whose Content-Type cannot be parsed (it was a 500 error page first). A *valid* `Content-Type` custom header still overrides the mime type, as before. |
| `lifecycle-and-listing`, `log-views` | A negative `page` or `limit` (`/api/v1/bins?page=-1`, `/bin/<uuid>/log?page=-1`, `.../logs?limit=-1`, ...) answers 400 with the usual JSON error body instead of a 500 error page | Bug fix (the `IllegalArgumentException` from `PageRequest` was not handled). A value that is not a number was already a 400 and still is; the settings button on a `/log?page=1` page no longer produces such a URL (frontend fix). |
| `html-settings-form` | One empty `<div>` less on the settings page | Template fix for the add-header button on bins that already have headers. |

Deliberately kept the same on 1.6.0 (these would otherwise have changed with the framework upgrade):
* trailing slashes still match: Spring 7 removed the option, so `WebConfig` strips one trailing slash in a servlet filter (`//` stays a 404);
* request header names are stored in lower case (Tomcat 11 reports them as the client sent them);
* the JSON property names and order, and UTC dates written as `+00:00` (Jackson 3 changed the defaults); the websocket messages use the same mapper;
* no `CHECK` constraints on `reply.code` / `request.method` (Hibernate 7 would add them; they would reject rows written with the Spring 5 ordinals);
* `RequestMetric.counts` is fetched with a separate select: Hibernate 7 dropped all but one entry when it joined the collection through the circular `Bin`/`RequestMetric` relation;
* Flyway and Spring Integration (MQTT) need their own starters on Boot 4; without them no migration ran and the MQTT handler was not wired.

## 1.6.1

| Golden files | Change | Why it is acceptable |
|---|---|---|
| `mqtt-broker` | `published to /log/<bin>` now holds the message; it was recorded as `null` for 1.5.0 and 1.6.0 | Bug fix. Publishing was already broken in 1.4.0 and 1.4.3 (checked by running those versions against a broker), so "MQTT in/out identical" above meant identically broken. The test now asserts the message instead of only recording it. |
| `list-bins-disabled` (new) | `GET /api/v1/bins` answers 404 by default | Deliberate: the listing gave away every bin name. The other tests that list bins set `list.bins.enabled=true`; their output is unchanged. |
| `html-settings-form`, `pages-and-static` | Note under the bin name on the settings page; version number; size and hash of `main.css` and `openapi.yml` | Deliberate, see `CHANGES.md`. |
