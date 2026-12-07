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

