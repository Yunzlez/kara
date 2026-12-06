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

The stack frames themselves are elided in the golden files (they differ per library version); the exception line is kept.

Everything else (all responses, database contents, schema, stored enum ordinals, cleanup task results, websocket
frames) is identical to 1.4.3.
