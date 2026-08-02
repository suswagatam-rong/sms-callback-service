# SMS Delivery Callback API Specification

**Document Version:** 1.0

**Project:** SMS Delivery Callback Service

**Application:** SMS Gateway Integration

**Prepared By:** Suswagatam Rong

**Status:** Draft

---

# 1. Overview

The SMS Delivery Callback API is a gateway-facing endpoint used to receive asynchronous delivery notifications from the external SMS Gateway. The service validates callback payloads, authenticates the caller, resolves the original SMS transaction across multiple Oracle databases, updates delivery status when required, logs the callback event, and returns a plain-text acknowledgment.

This document describes the interface contract, authentication model, request requirements, response behavior, and overload protection semantics.

---

# 2. API Endpoint

| Property       | Value                                  |
| -------------- | -------------------------------------- |
| Protocol       | HTTPS                                  |
| HTTP Method    | POST                                   |
| URL Path       | `/sms/callback/delivery`               |
| Authentication | HTTP Basic Authentication              |
| Content-Type   | `application/x-www-form-urlencoded`    |
| Accept         | `application/x-www-form-urlencoded`    |

Example endpoint:

```
https://<host>:<port>/sms/callback/delivery
```

---

# 3. Authentication

The service requires HTTP Basic Authentication on every request.

Header example:

```
Authorization: Basic <base64-encoded-credentials>
```

Invalid or missing credentials return:

- `401 Unauthorized`

Credentials are configured by deployment properties and must not be embedded in the WAR file for production.

---

# 4. Request Payload

The callback request is submitted as URL-encoded form data.

### Parameters

| Name          | Type   | Required | Description |
|---------------|--------|----------|-------------|
| `umid`        | String | Yes      | Unique Message ID assigned when the SMS was originally submitted. |
| `mobile`      | String | No       | Recipient mobile number. Used for logging and secondary validation. |
| `sms_status`  | String | Yes      | Delivery status returned by the gateway. |
| `error_code`  | String | Yes      | Gateway-provided error code. Use `000` or gateway-specific code. |
| `error_desc`  | String | Yes      | Gateway-provided error description. |
| `delivery_time` | String | Yes    | Delivery timestamp in `yyyy-MM-dd HH:mm:ss` format. |

### Sample request

```
POST /sms/callback/delivery
Content-Type: application/x-www-form-urlencoded
Authorization: Basic Q2FsbGJhY2tVc2VyOkNhbGxiYWNrUGFzcw==

umid=SBI98374928374&mobile=9876543210&sms_status=DELIVERED&error_code=000&error_desc=SUCCESS&delivery_time=2026-07-31%2011:30:54
```

---

# 5. Supported Status Values

The `sms_status` parameter must be one of the following case-insensitive values:

| Status    | Description |
|-----------|-------------|
| `SUBMITTED` | SMS accepted by the gateway. |
| `SENT`      | Message forwarded to operator network. |
| `DELIVERED` | Message delivered successfully. |
| `FAILED`    | Message delivery failed. |
| `EXPIRED`   | Message expired before delivery. |
| `REJECTED`  | Message rejected by the operator or gateway. |

---

# 6. Validation Rules

| Parameter      | Rules |
|----------------|-------|
| `umid`         | Required, non-empty, max 100 characters. |
| `mobile`       | Optional, digits only, 10–15 characters if present. |
| `sms_status`   | Required, must match allowed status values. |
| `error_code`   | Required, non-empty, max 20 characters. |
| `error_desc`   | Required, non-empty, max 500 characters. |
| `delivery_time`| Required, must match `yyyy-MM-dd HH:mm:ss`. |

---

# 7. Response Behavior

## Success

A successfully validated callback returns:

- HTTP status: `200 OK`
- Body: `success`

This plain-text body is the documented acknowledgment contract for the gateway.

## Failed authentication

- HTTP status: `401 Unauthorized`
- Content-Type: `text/plain`
- Body: a plain-text error message such as `Authentication failed`

## Invalid request

- HTTP status: `400 Bad Request`
- Content-Type: `text/plain`
- Body: a plain-text validation message such as `Missing mandatory parameter umid`

## Overload protection

- HTTP status: `429 Too Many Requests`
- Content-Type: `text/plain`
- Body: `Too many requests`

## Server error

- HTTP status: `500 Internal Server Error`
- Content-Type: `text/plain`
- Body: `Internal server error`

---

# 8. Processing Semantics

## Idempotency

- Duplicate callbacks for the same `umid` are handled idempotently.
- If the callback repeats with the same status or a non-progressing status, the service avoids duplicate database updates.

## Not-found behavior

- If the service cannot locate an SMS record for the provided `umid`, it still returns `200 OK` with body `success`.
- This prevents the gateway from retrying callbacks when the message cannot be resolved.

## Status progression

The service maintains an internal status ordering that ensures later statuses do not regress earlier ones. Terminal statuses such as `DELIVERED`, `FAILED`, `EXPIRED`, and `REJECTED` are treated as final unless a later ordinal status is valid.

---

# 9. Overload Protection and Deployment Notes

The callback endpoint is protected by an adaptive throttling filter. Requests may be rejected with `429 Too Many Requests` when:

- the configured callback concurrency limit is reached,
- the internal update executor queue is saturated,
- or the service is already under heavy load.

Deployment should configure throttling parameters to match gateway volume, available JVM threads, and Oracle database latency. Conservative queue saturation thresholds keep the service responsive under bursts.

---

# 10. Example Error Responses

### Missing required parameter

```
Missing mandatory parameter umid
```

### Authentication failure

```
Authentication failed
```

### Overload rejection

```
Too many requests
```


### Deployment and tuning

- Production deployments should size `sms.callback.throttling.max-concurrent-requests` based on gateway load and JVM thread capacity.
- Adjust `sms.callback.throttling.queue-saturation-threshold` conservatively to reject before internal queues become full.
- Use monitoring and WebSphere thread limits to tune the callback service for reliability.

---

## Internal Error

```
500 Internal Server Error
```

---

# 10. Database Update

The callback service shall update the SMS transaction record.

Fields updated

* Delivery Status
* Error Code
* Error Description
* Delivery Time
* Callback Received Time
* Last Updated Timestamp

---

# 11. Logging

Each callback shall generate

### INFO

```
Callback received
UMID
Status
Timestamp
```

### DEBUG

Complete request parameters.

### ERROR

Stack trace

Validation failures

Database failures

Authentication failures

---

# 12. Security

* HTTPS only
* Basic Authentication
* Request parameter validation
* Input sanitization
* SQL Injection protection
* Sensitive information shall not be logged

---

# 13. Performance Requirements

| Requirement           | Value      |
| --------------------- | ---------- |
| Average Response Time | < 200 ms   |
| Maximum Response Time | < 1 second |
| Concurrent Requests   | 500+       |
| Availability          | 99.9%      |

---

# 14. Idempotency

The API must support duplicate callbacks.

If multiple callbacks with the same `umid` and status are received:

* Do not create duplicate records.
* Update only if the incoming status represents a valid progression (e.g., `SENT` → `DELIVERED`), or if additional information (such as error details) has changed.
* Always acknowledge the callback with HTTP `200 OK` once it has been processed or recognized as a duplicate.

---

# 15. Error Codes

| HTTP Status | Meaning                         |
| ----------- | ------------------------------- |
| 200         | Callback processed successfully |
| 400         | Invalid request parameters      |
| 401         | Authentication failed           |
| 404         | Endpoint not found              |
| 405         | Invalid HTTP method             |
| 500         | Internal server error           |

## Implementation Considerations

Given your environment, I recommend the service be implemented with these design characteristics:

* **Deployment:** WebSphere (WAR)
* **Language:** Java 8
* **Request Handling:** Lightweight Servlet or Spring MVC Controller (depending on project stack)
* **Asynchronous Processing:** Immediately acknowledge the callback after validation, then hand off database updates to a bounded thread pool or internal queue to keep response latency low under heavy callback traffic.
* **Idempotency:** Use `umid` as the primary correlation key.
* **Observability:** Include a generated correlation ID in logs to trace each callback across application servers.
* **Scalability:** Ensure the API is stateless so requests can be load-balanced across all 15 application servers without affinity.
