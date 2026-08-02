# SMS Callback Service — Technical Documentation

## 1. Purpose

The `sms-callback-service` receives asynchronous SMS delivery notifications from an external SMS Gateway, validates them, locates the original SMS record across multiple Oracle databases, updates delivery status, persists audit records, and returns `200 OK` to the gateway.

This application is designed for deployment in an enterprise environment using WebSphere Traditional and multiple Oracle database instances.

---

## 2. High-Level Architecture

- SMS Gateway → HTTPS POST → Load Balancer → 15 WebSphere servers
- Each server runs the stateless `sms-callback-service`
- The service performs:
  - Basic Authentication
  - Request validation
  - Parallel UMID lookup across 4 Oracle databases
  - Status update if required
  - Audit persistence
  - Response `200 OK` with body `success`

### Architecture diagram

```
SMS Gateway
      │
      │ HTTPS POST
      ▼
Load Balancer
      │
      ▼
15 WebSphere Traditional Servers
      │
      ▼
SMS Callback Service
      │
      ▼
Lookup Orchestrator
      │
 ┌────┼────┬────┐
 ▼    ▼    ▼    ▼
DB1  DB2  DB3  DB4
```

---

## 3. Technology Stack

- Java 8
- Spring Boot 2.7.18
- Spring MVC
- Spring Security
- Spring JDBC
- Spring Validation
- Spring Actuator
- Oracle JDBC `ojdbc8`
- HikariCP
- Maven
- WAR packaging for WebSphere Traditional

---

## 4. Project Structure

```
src/main/java/com/tcs/sms/callbackservice/
  config/
  constants/
  controller/
  dto/
  exception/
  filter/
  interceptor/
  model/
  orchestrator/
  repository/
  service/
  util/
```

Key packages:
- `config` — Spring configuration, datasource, executors, security, interceptor registration
- `controller` — REST endpoint
- `service` — callback processing and status progression
- `orchestrator` — parallel lookup coordination
- `repository` — DB access layer
- `exception` — global exception handling
- `interceptor` — request tracing
- `util` — timestamp parsing, input sanitization, correlation ID handling

---

## 5. API Specification

### Endpoint

- URL: `/sms/callback/delivery`
- Method: `POST`
- Content-Type: `application/x-www-form-urlencoded`
- Accept: `application/x-www-form-urlencoded`
- Response body: `success`

### Authentication

- HTTP Basic Authentication
- Configured in `SecurityConfig`
- Default credentials loaded from properties:
  - `sms.callback.security.username`
  - `sms.callback.security.password`
- Defaults in `application.yaml`:
  - `SMS_CALLBACK_USERNAME` → `gateway`
  - `SMS_CALLBACK_PASSWORD` → `changeme`

### Request parameters

| Parameter       | Type   | Mandatory | Description                                       |
|----------------|--------|-----------|---------------------------------------------------|
| `umid`         | String | Yes       | Unique Message ID                                  |
| `mobile`       | String | Optional  | Recipient mobile number                            |
| `sms_status`   | String | Yes       | Delivery status                                    |
| `error_code`   | String | Yes       | Gateway error code                                 |
| `error_desc`   | String | Yes       | Gateway error description                          |
| `delivery_time`| String | Yes       | Delivery timestamp in `yyyy-MM-dd HH:mm:ss`       |

### Example request

```
POST /sms/callback/delivery
Content-Type: application/x-www-form-urlencoded

umid=SBI98374928374
mobile=9876543210
sms_status=DELIVERED
error_code=000
error_desc=SUCCESS
delivery_time=2026-07-31 11:30:54
```

### Supported status values

- `SUBMITTED`
- `SENT`
- `DELIVERED`
- `FAILED`
- `EXPIRED`
- `REJECTED`

### Responses

- `200 OK` with body `success`
- `401 Unauthorized` when authentication fails
- `400 Bad Request` for invalid request parameters
- `429 Too Many Requests` when the callback endpoint is overloaded
- `500 Internal Server Error` for unhandled server errors

### Adaptive Throttling

- The callback endpoint `/sms/callback/delivery` is protected by an adaptive throttling filter.
- Requests may be rejected with `429 Too Many Requests` when the service is under heavy load.
- Throttling is based on:
  - configured concurrent callback capacity (`sms.callback.throttling.max-concurrent-requests`)
  - the update executor queue saturation threshold (`sms.callback.throttling.queue-saturation-threshold`)
- This limits the number of in-flight callback processes and prevents the update executor from becoming overloaded.

### Deployment tuning

- Tune callback capacity for expected gateway bursts and JVM thread availability.
- Adjust `queue-saturation-threshold` to reject early when executor queue usage is high.
- Monitor database response times and WebSphere thread limits to avoid queue saturation.

---

## 6. Controller and Validation

### Controller

- Class: `SmsDeliveryCallbackController`
- Binds request parameters to `DeliveryCallbackRequest` using `@ModelAttribute`
- Uses `@Valid` to trigger validation
- Returns `ResponseEntity.ok("success")`

### Request DTO

Class: `DeliveryCallbackRequest`

Validation rules:
- `umid`
  - `@NotBlank`
  - `@Size(max = 100)`
- `mobile`
  - `@Pattern("^[0-9]{10,15}$")`
- `sms_status`
  - `@NotBlank`
  - `@Pattern("^(?i)(SUBMITTED|SENT|DELIVERED|FAILED|EXPIRED|REJECTED)$")`
- `error_code`
  - `@NotBlank`
  - `@Size(max = 20)`
- `error_desc`
  - `@NotBlank`
  - `@Size(max = 500)`
- `delivery_time`
  - `@NotBlank`
  - `@Pattern("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}$")`

Utility methods:
- `getNormalizedSmsStatus()` → uppercase status
- `getSmsStatusEnum()` → converts to `SmsStatus` enum

---

## 7. Processing Flow

1. Controller receives request
2. Spring validates parameters
3. Service sanitizes inputs
4. Correlation ID is read from `CorrelationIdHolder`
5. Request is logged
6. Async callback processing begins on `updateExecutor`
7. `SmsLookupOrchestrator` locates UMID in parallel
8. If found, `DeliveryStatusProgressionService` decides whether update is required
9. If accepted, `SmsTransactionRepository.updateDeliveryStatus(...)` runs
10. `CallbackAuditRepository.saveAudit(...)` persists audit record
11. Returns `200 OK` regardless of UMID found or duplicate callback

---

## 8. Lookup and Update Architecture

### Parallel lookup

Class: `SmsLookupOrchestrator`

- Uses `lookupExecutor`
- Starts parallel `CompletableFuture` lookups for all `DatabaseInstance` values
- Waits up to `sms.callback.orchestrator.lookup-timeout-ms`
- Returns first successful lookup result
- Cancels pending tasks after completion

### Lookup result

Class: `LookupResult`
- `sourceDatabase`
- `transaction`
- `found`

### Update logic

Class: `SmsDeliveryCallbackService`

- If record exists:
  - evaluate progression via `DeliveryStatusProgressionService`
  - update only if status change is valid or error details changed
- If no record found:
  - log warning
  - still return `200 OK`
- Persist audit record against the selected source database

---

## 9. Business Rules

- `umid` uniquely identifies one SMS transaction
- If UMID is not found, log callback and still return `200 OK`
- Duplicate callbacks are idempotent
- Latest status overwrites transient statuses
- Failed deliveries must store error code and error description
- No duplicate updates for identical status unless error details changed

### Status progression

Class: `SmsStatus`

- `SUBMITTED` = 1
- `SENT` = 2
- `DELIVERED` = 3
- `FAILED` = 4
- `EXPIRED` = 5
- `REJECTED` = 6

Terminal statuses:
- `DELIVERED`
- `FAILED`
- `EXPIRED`
- `REJECTED`

`shouldOverwrite(...)` behavior:
- allow update if current is `null`
- allow if incoming order ≥ current order
- duplicate status may update if error details changed

---

## 10. Database Design and Data Access

### Data sources

Class: `DataSourceConfig`

- 4 separate Oracle datasources
- Configured with Spring properties:
  - `spring.datasource.db1`
  - `spring.datasource.db2`
  - `spring.datasource.db3`
  - `spring.datasource.db4`
- Uses `HikariDataSource`
- Each datasource gets its own `NamedParameterJdbcTemplate`
- `DB1` is registered as primary datasource

### JDBC templates

- 1 `NamedParameterJdbcTemplate` per datasource
- Registry: `JdbcTemplateRegistry`
- Repositories lookup templates by `DatabaseInstance`

### SQL statements

Class: `SqlConstants`
- `FIND_BY_UMID`
- `UPDATE_DELIVERY_STATUS`
- `INSERT_CALLBACK_AUDIT`

### Repository classes

- `SmsTransactionRepository`
  - `findByUmid(databaseInstance, umid)`
  - `updateDeliveryStatus(databaseInstance, transaction)`
- `CallbackAuditRepository`
  - `saveAudit(databaseInstance, request, correlationId, recordFound, updated, receivedAt)`

---

## 11. Threading and Execution

### Executor configuration

Class: `ExecutorConfig`

- `lookupExecutor`
- `updateExecutor`
- Uses `ThreadPoolTaskExecutor`
- Configured by:
  - `core-pool-size`
  - `max-pool-size`
  - `queue-capacity`
  - `thread-name-prefix`
- Rejected policy: `CallerRunsPolicy`
- Task decorator: `CorrelationIdTaskDecorator`

### Correlation propagation

Class: `CorrelationIdTaskDecorator`

- copies `CorrelationIdHolder` value into async thread
- preserves MDC `correlationId`

### Async handling

- `SmsDeliveryCallbackService.processCallback(...)`
- runs processing asynchronously on `updateExecutor`
- waits up to `sms.callback.orchestrator.processing-timeout-ms`
- logs timeout or failure

---

## 12. Security

Class: `SecurityConfig`

### HTTP security

- CSRF disabled
- `/actuator/health` permitted anonymously
- all other endpoints require authentication
- HTTP Basic Auth enabled

### Credentials

- In-memory user configured via `UserDetailsService`
- Role: `GATEWAY`
- Username/password loaded from properties

### Property resolution

- `application.yaml` uses environment variable placeholders
- If env vars are absent, defaults are used

---

## 13. Logging and Observability

### Log patterns

Configured in `application.yaml`:

```yaml
logging:
  pattern:
    console: "%d{yyyy-MM-dd HH:mm:ss.SSS Z} [%thread] %-5level %logger{40} [correlationId=%X{correlationId}] - %msg%n"
    file: "%d{yyyy-MM-dd HH:mm:ss.SSS Z} [%thread] %-5level %logger{40} [correlationId=%X{correlationId}] - %msg%n"
```

- Includes timezone offset via `Z`
- Includes MDC `correlationId`

### Log levels

- root: INFO
- `com.tcs.sms.callbackservice`: DEBUG
- `org.springframework.security`: WARN
- `org.springframework.web`: INFO
- Hikari: INFO

### Request logging

Class: `RequestLoggingInterceptor`

- logs incoming request details in `preHandle`
- logs completion and duration in `afterCompletion`
- registered via `WebMvcConfig`

### Correlation ID

- ThreadLocal holder: `CorrelationIdHolder`
- used throughout service, repository, and async tasks
- propagated to MDC

---

## 14. Error Handling

Class: `GlobalExceptionHandler`

- Handles validation-related exceptions and returns `400 Bad Request`
- Handles all other exceptions with `500 Internal Server Error`
- Extracts validation messages from:
  - `MethodArgumentNotValidException`
  - `BindException`
  - `ConstraintViolationException`
  - `MissingServletRequestParameterException`
  - `IllegalArgumentException`

---

## 15. Runtime Configuration

### Important properties

#### Datasource
- `spring.datasource.db[1-4].jdbc-url`
- `spring.datasource.db[1-4].username`
- `spring.datasource.db[1-4].password`
- `spring.datasource.db[1-4].driver-class-name`
- `spring.datasource.db[1-4].hikari.pool-name`
- `spring.datasource.db[1-4].hikari.maximum-pool-size`
- `spring.datasource.db[1-4].hikari.minimum-idle`
- `spring.datasource.db[1-4].hikari.connection-timeout`

#### Callback security
- `sms.callback.security.username`
- `sms.callback.security.password`

#### Executors
- `sms.callback.executor.lookup.core-pool-size`
- `sms.callback.executor.lookup.max-pool-size`
- `sms.callback.executor.lookup.queue-capacity`
- `sms.callback.executor.lookup.thread-name-prefix`
- `sms.callback.executor.update.core-pool-size`
- `sms.callback.executor.update.max-pool-size`
- `sms.callback.executor.update.queue-capacity`
- `sms.callback.executor.update.thread-name-prefix`

#### Orchestrator timeouts
- `sms.callback.orchestrator.lookup-timeout-ms`
- `sms.callback.orchestrator.processing-timeout-ms`

#### Actuator
- `management.endpoints.web.exposure.include`
- `management.endpoint.health.show-details`

---

## 16. Deployment and Build

### Build artifact

- Maven project
- Packaging: `war`
- Spring Boot Maven plugin used

### Dependencies

- `spring-boot-starter-web`
- `spring-boot-starter-jdbc`
- `spring-boot-starter-security`
- `spring-boot-starter-validation`
- `spring-boot-starter-actuator`
- `ojdbc8` (runtime)
- `lombok`
- `spring-boot-starter-tomcat` (provided)
- `spring-boot-starter-test` (test)
- `spring-security-test` (test)
- `h2` (test)

### Deployment target

- WebSphere Traditional
- Stateless service architecture
- Load-balanced across 15 application servers
- Four separate Oracle 19c database instances

---

## 17. Important Implementation Notes

- The application is stateless and suitable for horizontal scaling.
- It uses Spring JDBC rather than JPA to support multi-datasource access and explicit SQL control.
- If UMID is not found, the service still returns `200 OK` to avoid gateway retries.
- Audit persistence is saved in the resolved source database.
- `delivery_time` uses strict `yyyy-MM-dd HH:mm:ss` parsing.
- Input sanitization removes control characters before processing.

---

## 18. Key Files

- `src/main/java/com/tcs/sms/callbackservice/controller/SmsDeliveryCallbackController.java`
- `src/main/java/com/tcs/sms/callbackservice/service/SmsDeliveryCallbackService.java`
- `src/main/java/com/tcs/sms/callbackservice/orchestrator/SmsLookupOrchestrator.java`
- `src/main/java/com/tcs/sms/callbackservice/config/DataSourceConfig.java`
- `src/main/java/com/tcs/sms/callbackservice/config/ExecutorConfig.java`
- `src/main/java/com/tcs/sms/callbackservice/config/SecurityConfig.java`
- `src/main/java/com/tcs/sms/callbackservice/repository/SmsTransactionRepository.java`
- `src/main/java/com/tcs/sms/callbackservice/repository/CallbackAuditRepository.java`
- `src/main/resources/application.yaml`
- `pom.xml`

---

## 19. Notes on Environment Variables

The application uses Spring placeholder resolution for environment variables.

Example:

```yaml
username: ${SMS_CALLBACK_USERNAME:gateway}
```

This resolves to the environment variable `SMS_CALLBACK_USERNAME` if defined, otherwise it defaults to `gateway`.

---

## 20. Recommendations

- Replace default production credentials before deployment.
- Use a secure vault or secret store for DB credentials.
- Add request rate limiting if gateway volume increases.
- Consider moving audit persistence to a centralized logging or event stream service if audit volume grows.
- Add a correlation ID header extraction filter for end-to-end tracing.
