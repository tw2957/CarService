# API error responses

Errors use RFC 9457 `ProblemDetail` with the `application/problem+json` media type. Each response includes `type`, `title`, `status`, `detail`, and `instance`. Request validation errors also include an `errors` array containing the invalid `field` and its `message`.

| HTTP status | Conditions |
| --- | --- |
| 400 Bad Request | Invalid request fields or parameters, unreadable request bodies, and domain `IllegalArgumentException` values. |
| 404 Not Found | An order, car, client, mechanic, or repair job does not exist (including a job that is not part of the requested order). |
| 409 Conflict | Duplicate VIN, concurrent order update, data-integrity conflict, or a business rule that prevents an operation in the resource's current state. A 409 is appropriate because the request can be valid in isolation, but conflicts with the current state; retrying after that state changes may succeed. |
| 500 Internal Server Error | Unexpected failures. The response has a generic detail; the exception is logged server-side. |

Infrastructure exception messages and implementation details are not returned to clients.
