# Accepted differences from 1.4.3

The golden files were recorded on 1.4.3 (Spring Boot 2.6.1). Anything listed here was reviewed and accepted when the
golden file was re-recorded; `git log -p` on a golden file shows the exact change.

## 1.4.4 (Spring Boot 2.7.18, Spring 5.3.39, Tomcat 9.0.124, Java 17)

| Golden file | Change | Why it is acceptable |
|---|---|---|
| `capture-all-methods` | `HEAD /bin/{uuid}` no longer has a `Transfer-Encoding: chunked` header | Tomcat 9.0.124 no longer sends it on an empty HEAD response. Status (400), headers and (empty) body are otherwise identical. |
| `lifecycle-and-listing` | The error page for `?page=-1` shows `Page index must not be less than zero` instead of `...zero!` (and is 1 byte shorter) | Wording of an exception message inside Spring Data. The status code and page are unchanged. |

Everything else (all responses, database contents, schema, stored enum ordinals, cleanup task results, websocket
frames) is identical to 1.4.3.
