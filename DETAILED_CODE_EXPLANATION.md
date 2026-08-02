# SMS Callback Service - Detailed Code Explanation

This document explains the full Spring Boot application in this workspace. It is written for a Java developer who understands Spring MVC but wants a deeper explanation of how Spring Boot and annotation-based Spring work together in this service.

The focus is on application startup, component wiring, request flow, concurrency, validation, and configuration.

---

## 1. What this service does

The application receives SMS delivery callbacks from an external gateway and updates transaction state in a database.

It does three main things:
- validate incoming callback fields
- look up the matching SMS transaction record across multiple databases
- update the transaction status and persist a callback audit record

It is built as a web service, not a batch job. The callback endpoint is `POST /sms/callback/delivery`.

Key behavior:
- only plain-text responses (`success`, validation errors, or overload messages)
- callback processing is executed asynchronously but still bounded with a timeout
- database lookup is done concurrently across multiple data sources
- the service limits concurrent callback processing and rejects overloads early
- HTTP Basic authentication protects the service

---

## 2. Spring Boot basics you need to know

This is a Spring Boot application, which means it uses annotation-based configuration and auto-bootstrapping.

### `@SpringBootApplication`

File: `src/main/java/com/tcs/sms/callbackservice/SmsCallbackServiceApplication.java`

`@SpringBootApplication` is a convenience annotation that combines three things:
- `@Configuration` — this class can declare `@Bean` methods
- `@EnableAutoConfiguration` — Spring Boot automatically configures beans based on classpath settings and property values
- `@ComponentScan` — Spring scans the package and its children for `@Component`, `@Service`, `@Repository`, `@Controller`, and so on

Because it is in `com.tcs.sms.callbackservice`, Spring scans that package and all subpackages.

### Why `exclude = DataSourceAutoConfiguration.class`?

Spring Boot would normally configure a single datasource automatically if it finds JDBC drivers and datasource settings.

This application uses 4 separate databases, so it disables the default single-datasource auto-configuration and defines all datasource beans manually.

That is why `DataSourceAutoConfiguration` is excluded.

---

## 3. Spring annotations explained

This app uses many of the core Spring annotations. Here is what they mean:

- `@Component` — generic Spring-managed bean
- `@Service` — a specialized component for service logic
- `@Repository` — a specialized component for data access logic
- `@Configuration` — a class that declares `@Bean` methods
- `@Bean` — a method that returns a Spring bean instance
- `@Value("${property}")` — injects a property value from `application.yaml` or environment variables
- `@Qualifier("beanName")` — when multiple beans of the same type exist, this selects the correct one
- `@Order` — decides ordering for filters or other ordered components
- `@RestController` — a controller whose methods return response bodies directly
- `@PostMapping` — maps a handler method to an HTTP POST route
- `@Validated` — enables validation on method parameters and controller arguments
- `@ModelAttribute` — binds request parameters to a model object
- `@Valid` — triggers validation on the bound object

A few Spring-specific details:
- `@RestController` is effectively `@Controller + @ResponseBody`
- `@Repository` gives additional exception translation for persistence exceptions
- `@Service` is mostly semantic, but it also makes the bean easier to identify when reading code

---

## 4. Application startup and bean creation

When Spring Boot starts, it performs these steps:
1. scan for classes annotated with `@Component`, `@Service`, `@Repository`, `@Controller`, `@Configuration`
2. create beans for them
3. resolve constructor dependencies by type and qualifier
4. apply `@Value` injection from properties
5. initialize web filters, interceptors, controllers, and request pipeline

Because this app uses constructor injection everywhere, Spring chooses the constructor and injects the required beans.

Example:
- `SmsDeliveryCallbackController` requires `SmsDeliveryCallbackService`
- Spring finds the `SmsDeliveryCallbackService` bean and calls the controller constructor with it

That is the core of annotation-based wiring.

---

## 5. Security setup explained

### `SecurityConfig`

File: `src/main/java/com/tcs/sms/callbackservice/config/SecurityConfig.java`

This class configures HTTP security with Spring Security.

Key parts:
- `@EnableWebSecurity` enables Spring Security support
- `securityFilterChain(HttpSecurity http)` defines request authorization rules
- `.csrf().disable()` disables CSRF protection because this endpoint is not used by browsers
- `.authorizeHttpRequests(...)` controls access
- `/actuator/health` is publicly accessible
- all other requests require authentication
- `.httpBasic()` enables Basic Auth

The `UserDetailsService` bean defines a single username/password user in memory.
This is simple and suitable for gateway-protected services.

### Why use `PasswordEncoder`

Passwords should be stored in encoded form, even for in-memory users.
`PasswordEncoderFactories.createDelegatingPasswordEncoder()` returns a modern encoder that supports several password formats.

---

## 6. Request processing pipeline: filters and interceptors

Spring Boot uses the Servlet filter chain and Spring MVC interceptors.

### `CorrelationIdFilter`

File: `src/main/java/com/tcs/sms/callbackservice/filter/CorrelationIdFilter.java`

This is a `OncePerRequestFilter`, which means it runs once per HTTP request.

It does the following before the request reaches the controller:
- checks for `X-Correlation-Id`
- generates one if missing
- stores it in `CorrelationIdHolder` thread-local
- places it in MDC for logging
- adds the header to the response

It also clears the thread-local after request completion.

Because it is ordered with `Ordered.HIGHEST_PRECEDENCE`, it runs before other filters.

### `CallbackRequestThrottlingFilter`

File: `src/main/java/com/tcs/sms/callbackservice/filter/CallbackRequestThrottlingFilter.java`

This filter also extends `OncePerRequestFilter`.

It checks only requests to `/sms/callback/delivery`.

It prevents overload in two ways:
1. if the thread pool queue is too full, reject immediately
2. if too many callback requests are already running, reject immediately

It does this before the controller logic executes.

If the request is rejected, it does not call `filterChain.doFilter(...)`, so the controller is never reached.

### `RequestLoggingInterceptor`

File: `src/main/java/com/tcs/sms/callbackservice/interceptor/RequestLoggingInterceptor.java`

This is an MVC interceptor, not a servlet filter.

It runs later, after filters, and before/after controller execution.

It stores a start timestamp in the request and logs the duration after completion.

### `WebMvcConfig`

File: `src/main/java/com/tcs/sms/callbackservice/config/WebMvcConfig.java`

This configuration class registers the `RequestLoggingInterceptor` with Spring MVC.

That is how Spring MVC knows to execute the interceptor for every controller request.

---

## 7. How the callback endpoint is defined

### `SmsDeliveryCallbackController`

File: `src/main/java/com/tcs/sms/callbackservice/controller/SmsDeliveryCallbackController.java`

This controller handles the incoming callback.

Important points:
- `@RestController` makes Spring serialize method return values directly into HTTP responses
- `handleDeliveryCallback(...)` is mapped to `POST /sms/callback/delivery`
- `consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE` means it expects form parameters, not JSON
- `produces = MediaType.TEXT_PLAIN_VALUE` means the response body is plain text

The controller returns `ResponseEntity.ok(AppConstants.SUCCESS_RESPONSE)`.
That means on success the gateway will receive the literal text `success`.

### `@ModelAttribute` parameter binding

The method `bindDeliveryCallbackRequest(...)` uses `@ModelAttribute` on a method that builds the `DeliveryCallbackRequest` object.

This usage tells Spring MVC:
- take request parameters such as `umid`, `mobile`, `sms_status`
- bind them into the DTO
- then validate the DTO if `@Valid` is present when the controller method is called

Because the DTO uses validation annotations, Spring validates the input automatically.

---

## 8. Validation in detail

### `DeliveryCallbackRequest`

File: `src/main/java/com/tcs/sms/callbackservice/dto/DeliveryCallbackRequest.java`

This DTO defines the shape of callback data and applies validation rules.

Field-by-field:
- `umid`: required with `@NotBlank` and max length 100
- `mobile`: optional but if present must be digits only, 10-15 characters
- `smsStatus`: required, validated by regex against allowed values
- `errorCode`: required, max length 20
- `errorDesc`: required, max length 500
- `deliveryTime`: required, must be `yyyy-MM-dd HH:mm:ss`

The DTO also has helper methods:
- `getNormalizedSmsStatus()` uppercases status text
- `getSmsStatusEnum()` converts the text into the `SmsStatus` enum

### How validation errors are handled

Spring performs validation before the controller method body executes because of `@Valid` on the `DeliveryCallbackRequest` parameter.

If validation fails, Spring throws a binding exception.

`GlobalExceptionHandler` catches that exception and returns a `400 Bad Request` response with a user-friendly text message.

This means the service is robust against invalid callback payloads.

---

## 9. The main callback processing service

### `SmsDeliveryCallbackService`

File: `src/main/java/com/tcs/sms/callbackservice/service/SmsDeliveryCallbackService.java`

This service is where the actual callback processing logic lives.

The controller calls `processCallback(request)`.
This service does not return any data to the controller; it only executes work.

### What happens inside `processCallback(...)`

1. `Objects.requireNonNull(request, ...)` ensures the request object is not null.
2. `sanitizeRequest(request)` removes dangerous whitespace characters.
3. `CorrelationIdHolder.get()` reads the correlation id stored by `CorrelationIdFilter`.
4. `TimestampParser.now()` records when the callback arrived.
5. It starts async processing using `CompletableFuture.runAsync(...)` on `updateExecutor`.
6. It waits for the async work to complete within `processingTimeoutMs`.

The important behavior is this:
- `processCallback(...)` waits for the async task to complete or time out
- if the task times out, it logs a warning but does not fail the HTTP request
- if the task throws an exception, it wraps it and rethrows it as `IllegalStateException`

This gives the callback endpoint a controlled timeout while still allowing the work to execute in a worker thread.

### Why use async processing here?

The service uses the `updateExecutor` thread pool to keep the HTTP thread from doing too much work directly.

The HTTP request thread delegates to a worker thread, but still waits for the result with a timeout.

This is different from fire-and-forget. The service still observes the timeout and can fail the request if worker execution throws an exception.

---

## 10. Lookup orchestration and concurrency

### `SmsLookupOrchestrator`

File: `src/main/java/com/tcs/sms/callbackservice/orchestrator/SmsLookupOrchestrator.java`

This class does the database search.

The application stores transaction records in four separate databases.
The orchestrator checks all four in parallel rather than one by one.

### How `CompletableFuture` is used

For each `DatabaseInstance`, it calls `CompletableFuture.supplyAsync(...)`.
That submits a lookup task to the `lookupExecutor` thread pool.

Each task does this:
- call `lookupInDatabase(databaseInstance, umid)`
- if a record is found, complete the shared `firstHit` future

The orchestrator then waits for `firstHit.get(lookupTimeoutMs, TimeUnit.MILLISECONDS)`.

Important behavior:
- if any lookup finds a row quickly, the method returns immediately
- if no lookup finishes with a hit within timeout, the method may still gather results from completed tasks
- if nothing is found, it returns `null`

This is an example of a racing or speculative lookup strategy.

### Why this is useful

If the requested UMID is most likely in any database, the service does not need to wait for sequential scans.

A query in a slow database does not block the entire lookup if another database already has the row.

### `cancelPendingLookups(...)`

After the timeout or match, the orchestrator cancels any unfinished futures.
That helps release threads sooner, although JDBC calls may still run depending on how interrupts are handled.

---

## 11. Data access and repository details

### `DataSourceConfig`

File: `src/main/java/com/tcs/sms/callbackservice/config/DataSourceConfig.java`

This class creates 4 datasource beans and 4 `NamedParameterJdbcTemplate` beans.

It uses `@ConfigurationProperties("spring.datasource.db1")` and so on to bind datasource settings from `application.yaml`.

This wiring is explicit because the app needs multiple independent database connections.

### `JdbcTemplateRegistry`

File: `src/main/java/com/tcs/sms/callbackservice/repository/JdbcTemplateRegistry.java`

Spring injects a map of `DatabaseInstance -> NamedParameterJdbcTemplate`.
That map is used by repositories to choose the correct database at runtime.

`getRequired` throws an exception if a template is missing, which prevents silent failures.

### `SmsTransactionRepository`

File: `src/main/java/com/tcs/sms/callbackservice/repository/SmsTransactionRepository.java`

The repository performs two actions:
- `findByUmid` executes a SELECT query and maps a row to `SmsTransaction`
- `updateDeliveryStatus` executes an UPDATE query with new callback values

The query uses `SqlConstants.FIND_BY_UMID` and `SqlConstants.UPDATE_DELIVERY_STATUS`.

If the SELECT returns no row, `EmptyResultDataAccessException` is caught and `null` is returned.

### `mapRow(...)`

This method is passed to `queryForObject(...)` and maps columns from the `ResultSet` into a `SmsTransaction` model.

If status text is null, `SmsStatus.fromValue(...)` handles it safely.

### `CallbackAuditRepository`

File: `src/main/java/com/tcs/sms/callbackservice/repository/CallbackAuditRepository.java`

This repository inserts a callback audit row for every incoming callback.

It always writes audit information, even when the UMID cannot be located.

That means there is a persistent record of every callback request for troubleshooting.

---

## 12. Status progression rules and enums

### `SmsStatus`

File: `src/main/java/com/tcs/sms/callbackservice/constants/SmsStatus.java`

This enum defines valid SMS statuses and their relative ordering.

The allowed statuses are:
- `SUBMITTED`
- `SENT`
- `DELIVERED`
- `FAILED`
- `EXPIRED`
- `REJECTED`

The `order` value is used to compare statuses.

### `shouldOverwrite(...)`

This method decides if an incoming status should update an existing status.

The rules are:
- if current is terminal (`DELIVERED`, `FAILED`, `EXPIRED`, `REJECTED`), only allow if incoming order is greater than current order
- otherwise allow if incoming order is greater or equal
- if statuses are equal, the service can still update when error fields change

This prevents backward or duplicate status updates from overwriting newer transaction state.

### `DeliveryStatusProgressionService`

File: `src/main/java/com/tcs/sms/callbackservice/service/DeliveryStatusProgressionService.java`

This service applies the progression rules:
- if the incoming status is null, reject
- if the current status is null, allow
- if `shouldOverwrite` returns true, allow
- if the statuses are identical, allow only when error details differ
- otherwise reject

That is the gatekeeper for updates.

---

## 13. Utility classes

### `TimestampParser`

File: `src/main/java/com/tcs/sms/callbackservice/util/TimestampParser.java`

Parses delivery timestamps from the expected string format into `java.sql.Timestamp`.

If parsing fails, it throws `IllegalArgumentException` with a clear message.

### `InputSanitizer`

File: `src/main/java/com/tcs/sms/callbackservice/util/InputSanitizer.java`

Sanitizes text fields by removing newlines, carriage returns, and tabs.

This is important for safely writing text into database fields and logs.

### `CorrelationIdHolder`

File: `src/main/java/com/tcs/sms/callbackservice/util/CorrelationIdHolder.java`

This stores the correlation id in a thread-local variable.

Worker threads can read the same correlation id if the task decorator propagates it.

### `CorrelationIdTaskDecorator`

File: `src/main/java/com/tcs/sms/callbackservice/config/CorrelationIdTaskDecorator.java`

This decorator wraps async tasks so thread-local correlation ids and MDC values are carried into worker threads.

Without this, async threads would lose the request-specific correlation id.

---

## 14. Configuration and properties

This service reads configuration from `src/main/resources/application.yaml`.

The most important property groups are:

### datasource settings
- `spring.datasource.db1.*`
- `spring.datasource.db2.*`
- `spring.datasource.db3.*`
- `spring.datasource.db4.*`

Each datasource has JDBC URL, username, password, driver class, and Hikari settings.

### callback settings
- `sms.callback.security.username`
- `sms.callback.security.password`
- `sms.callback.executor.lookup.*`
- `sms.callback.executor.update.*`
- `sms.callback.throttling.*`
- `sms.callback.orchestrator.lookup-timeout-ms`
- `sms.callback.orchestrator.processing-timeout-ms`

### logging and actuator
- logging file path and pattern
- actuator health exposure

Spring Boot automatically makes these property values available for `@Value` injection.

---

## 15. Error handling and response contract

### Normal success response

On valid callback data, the controller returns HTTP `200 OK` and body `success`.

That is the gateway-facing contract.

### Validation errors

If request parameters are missing or invalid, `GlobalExceptionHandler` returns `400 Bad Request` with a descriptive plain-text message.

Examples:
- missing `umid`
- invalid `delivery_time` format
- invalid `sms_status`

### Overload rejection

When the app is under heavy load, `CallbackRequestThrottlingFilter` returns `429 Too Many Requests` with plain-text `Too many requests`.

This is done before business logic executes.

### Internal errors

Unexpected exceptions are handled by `GlobalExceptionHandler` and return `500 Internal Server Error` with plain-text `Internal server error`.

---

## 16. What happens during a single callback request

1. HTTP request arrives at the embedded servlet container (Tomcat/Jetty provided by Spring Boot).
2. `CorrelationIdFilter` runs and establishes a correlation id.
3. `CallbackRequestThrottlingFilter` runs and may reject the request if overload is detected.
4. Spring Security checks HTTP Basic auth credentials.
5. `RequestLoggingInterceptor` records request start time.
6. `SmsDeliveryCallbackController.handleDeliveryCallback(...)` receives the request.
7. `DeliveryCallbackRequest` is populated from form parameters via `@ModelAttribute`.
8. Spring validates the DTO using Bean Validation annotations.
9. If valid, `SmsDeliveryCallbackService.processCallback(request)` executes.
10. The service sanitizes fields and starts async processing.
11. `SmsLookupOrchestrator` searches all databases in parallel for the UMID.
12. If the record is found, `SmsTransactionRepository.updateDeliveryStatus(...)` may update the row.
13. `CallbackAuditRepository.saveAudit(...)` writes an audit row.
14. The controller returns `200 success`.
15. If any validation or application error happens, the exception handler formats the response.

---

## 17. Why this architecture is useful

This application is built around a few important goals:
- resilience under load by rejecting overloads early
- correctness by validating callback data before processing
- tracing by using correlation ids in logs
- speed by searching multiple databases in parallel
- safety by using explicit datasource and executor beans instead of implicit defaults

For a Spring MVC coder new to Spring Boot, this is a solid example of how Spring Boot combines simple controller code with powerful startup and bean wiring.

---

## 18. Practical Spring Boot tips from this code

- `@SpringBootApplication` is the main entry point; it makes the app self-contained.
- `@Configuration` classes with `@Bean` let you create and customize beans explicitly.
- `@Value` and `@ConfigurationProperties` bind YAML properties into Java.
- `@Component`, `@Service`, and `@Repository` are all beans that Spring discovers automatically.
- controller method parameters like `@ModelAttribute` and `@Valid` are Spring MVC features that work with Spring Boot automatically.
- `OncePerRequestFilter` and `HandlerInterceptor` are the two main extension points for request lifecycle logic.
- `ThreadPoolTaskExecutor` is the Spring wrapper for thread pools and is a good fit for async work in a Boot app.

---

## 19. Annotated code examples

This section shows exact code snippets from the project and explains why they matter.

### 19.1 Main application entry point

File: `src/main/java/com/tcs/sms/callbackservice/SmsCallbackServiceApplication.java`

```java
@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class})
public class SmsCallbackServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmsCallbackServiceApplication.class, args);
    }
}
```

Why it matters:
- `@SpringBootApplication` enables Boot auto-configuration and component scanning.
- `exclude = {DataSourceAutoConfiguration.class}` disables the default single datasource auto-config because this app defines four datasources manually.

### 19.2 Security configuration

File: `src/main/java/com/tcs/sms/callbackservice/config/SecurityConfig.java`

```java
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${sms.callback.security.username}")
    private String username;

    @Value("${sms.callback.security.password}")
    private String password;

    @Bean
    public SecurityFilterChain securityFilterChain(@NonNull HttpSecurity http) throws Exception {
        http
                .csrf().disable()
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(new AntPathRequestMatcher("/actuator/health")).permitAll()
                        .anyRequest().authenticated())
                .httpBasic();
        return http.build();
    }

    @Bean
    public UserDetailsService userDetailsService(@NonNull PasswordEncoder passwordEncoder) {
        UserDetails user = User.builder()
                .username(username)
                .password(passwordEncoder.encode(password))
                .roles("GATEWAY")
                .build();
        return new InMemoryUserDetailsManager(user);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
```

Why it matters:
- Spring Boot creates the security filter chain from this bean.
- `httpBasic()` enables Basic Auth with username/password.
- `UserDetailsService` defines the credentials from properties.

### 19.3 Controller binding and validation

File: `src/main/java/com/tcs/sms/callbackservice/controller/SmsDeliveryCallbackController.java`

```java
@RestController
@Validated
public class SmsDeliveryCallbackController {

    @ModelAttribute
    public DeliveryCallbackRequest bindDeliveryCallbackRequest(
            @RequestParam("umid") String umid,
            @RequestParam(value = "mobile", required = false) String mobile,
            @RequestParam("sms_status") String smsStatus,
            @RequestParam("error_code") String errorCode,
            @RequestParam("error_desc") String errorDesc,
            @RequestParam("delivery_time") String deliveryTime) {

        DeliveryCallbackRequest request = new DeliveryCallbackRequest();
        request.setUmid(umid);
        request.setMobile(mobile);
        request.setSmsStatus(smsStatus);
        request.setErrorCode(errorCode);
        request.setErrorDesc(errorDesc);
        request.setDeliveryTime(deliveryTime);
        return request;
    }

    @PostMapping(
            value = "/sms/callback/delivery",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> handleDeliveryCallback(@Valid @ModelAttribute DeliveryCallbackRequest request) {
        smsDeliveryCallbackService.processCallback(request);
        return ResponseEntity.ok(AppConstants.SUCCESS_RESPONSE);
    }
}
```

Why it matters:
- `@ModelAttribute` creates and populates the DTO from request params.
- `@Valid` triggers Bean Validation before the method body runs.
- If validation fails, the request never reaches `processCallback`.
- `produces = MediaType.TEXT_PLAIN_VALUE` ensures the response is plain text.

### 19.4 Validation rules in the DTO

File: `src/main/java/com/tcs/sms/callbackservice/dto/DeliveryCallbackRequest.java`

```java
@NotBlank(message = "Missing mandatory parameter umid")
@Size(max = 100, message = "umid must not exceed 100 characters")
private String umid;

@Pattern(regexp = "^[0-9]{10,15}$", message = "mobile must be numeric and between 10 and 15 digits")
private String mobile;

@NotBlank(message = "Missing mandatory parameter sms_status")
@Pattern(regexp = "^(?i)(SUBMITTED|SENT|DELIVERED|FAILED|EXPIRED|REJECTED)$",
        message = "sms_status must be one of SUBMITTED, SENT, DELIVERED, FAILED, EXPIRED, REJECTED")
private String smsStatus;

@NotBlank(message = "Missing mandatory parameter delivery_time")
@Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}$",
        message = "delivery_time must be in format yyyy-MM-dd HH:mm:ss")
private String deliveryTime;
```

Why it matters:
- Spring Boot uses Hibernate Validator under the hood.
- If a field fails validation, the exception is handled by `GlobalExceptionHandler`.
- This keeps invalid requests out of business logic.

### 19.5 Throttling filter behavior

File: `src/main/java/com/tcs/sms/callbackservice/filter/CallbackRequestThrottlingFilter.java`

```java
if (!CALLBACK_PATH.equals(request.getRequestURI())) {
    filterChain.doFilter(request, response);
    return;
}

if (isQueueSaturated(request, response)) {
    return;
}

boolean permitAcquired = false;
try {
    permitAcquired = semaphore.tryAcquire(acquireTimeoutMs, TimeUnit.MILLISECONDS);
} catch (InterruptedException ex) {
    Thread.currentThread().interrupt();
}

if (!permitAcquired) {
    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
    response.setContentType("text/plain;charset=UTF-8");
    response.getWriter().write("Too many requests");
    return;
}

try {
    filterChain.doFilter(request, response);
} finally {
    semaphore.release();
}
```

Why it matters:
- requests are rejected before controller execution when the app is overloaded.
- `Semaphore` limits concurrent callback processing.
- `isQueueSaturated(...)` checks the worker thread pool queue before enqueueing more work.

### 19.6 Parallel UMID lookup

File: `src/main/java/com/tcs/sms/callbackservice/orchestrator/SmsLookupOrchestrator.java`

```java
List<CompletableFuture<LookupResult>> futures = new ArrayList<>();
CompletableFuture<LookupResult> firstHit = new CompletableFuture<>();

for (DatabaseInstance databaseInstance : DatabaseInstance.values()) {
    CompletableFuture<LookupResult> future = CompletableFuture.supplyAsync(
            () -> lookupInDatabase(databaseInstance, umid), lookupExecutor)
            .whenComplete((result, throwable) -> {
                if (throwable != null) {
                    return;
                }
                if (result.isFound()) {
                    firstHit.complete(result);
                }
            });
    futures.add(future);
}

LookupResult firstMatch = firstHit.get(lookupTimeoutMs, TimeUnit.MILLISECONDS);
```

Why it matters:
- all databases are queried in parallel.
- the first successful lookup wins.
- this reduces latency when the record may reside in any database.

### 19.7 Data access query template

File: `src/main/java/com/tcs/sms/callbackservice/repository/SmsTransactionRepository.java`

```java
SmsTransaction transaction = jdbcTemplate.queryForObject(SqlConstants.FIND_BY_UMID, params, this::mapRow);
```

Why it matters:
- `NamedParameterJdbcTemplate` uses named SQL parameters, which are easier to read and safer than positional parameters.
- `this::mapRow` is a method reference that converts each row into an object.

### 19.8 Status progression rule

File: `src/main/java/com/tcs/sms/callbackservice/constants/SmsStatus.java`

```java
public boolean shouldOverwrite(SmsStatus current) {
    if (current == null) {
        return true;
    }
    if (this == current) {
        return false;
    }
    if (current.isTerminal()) {
        return this.order > current.order;
    }
    return this.order >= current.order;
}
```

Why it matters:
- this defines which incoming statuses are allowed to change the existing state.
- terminal statuses are protected from backward transitions.

### 19.9 Audit persistence

File: `src/main/java/com/tcs/sms/callbackservice/repository/CallbackAuditRepository.java`

```java
MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("umid", request.getUmid())
        .addValue("smsStatus", request.getNormalizedSmsStatus())
        .addValue("errorCode", request.getErrorCode())
        .addValue("errorDesc", request.getErrorDesc())
        .addValue("deliveryTime", request.getDeliveryTime())
        .addValue("correlationId", correlationId)
        .addValue("sourceDatabase", databaseInstance.name())
        .addValue("recordFound", recordFound ? "Y" : "N")
        .addValue("updated", updated ? "Y" : "N")
        .addValue("receivedAt", receivedAt);
```

Why it matters:
- audit rows are recorded for every callback, which is essential for troubleshooting.
- the audit contains both found and not-found cases.

---

## 12. Configuration keys in `application.yaml`

These are the main settings used by the application.

### Datasources
- `spring.datasource.db1.*`
- `spring.datasource.db2.*`
- `spring.datasource.db3.*`
- `spring.datasource.db4.*`

### Security
- `sms.callback.security.username`
- `sms.callback.security.password`

### Executors
- `sms.callback.executor.lookup.core-pool-size`
- `sms.callback.executor.lookup.max-pool-size`
- `sms.callback.executor.lookup.queue-capacity`
- `sms.callback.executor.lookup.thread-name-prefix`
- `sms.callback.executor.update.core-pool-size`
- `sms.callback.executor.update.max-pool-size`
- `sms.callback.executor.update.queue-capacity`
- `sms.callback.executor.update.thread-name-prefix`

### Throttling
- `sms.callback.throttling.max-concurrent-requests`
- `sms.callback.throttling.acquire-timeout-ms`
- `sms.callback.throttling.queue-saturation-threshold`

### Orchestrator timeouts
- `sms.callback.orchestrator.lookup-timeout-ms`
- `sms.callback.orchestrator.processing-timeout-ms`

### Logging and management
- standard Spring Boot logging and actuator settings

---

## 13. Request lifecycle summary

1. Spring Boot starts and registers beans
2. A request arrives at `/sms/callback/delivery`
3. `CorrelationIdFilter` assigns or propagates a correlation id
4. `CallbackRequestThrottlingFilter` decides whether to allow or reject the request
5. `RequestLoggingInterceptor` records request timing
6. `SmsDeliveryCallbackController` binds form fields into `DeliveryCallbackRequest`
7. Spring validates the request fields
8. If valid, controller calls `SmsDeliveryCallbackService.processCallback(request)`
9. Service sanitizes inputs and starts async processing
10. In async processing, `SmsLookupOrchestrator.locateUmid()` searches all databases in parallel
11. If found, `updateIfRequired(...)` may update the record
12. `CallbackAuditRepository.saveAudit(...)` inserts an audit row
13. Controller returns `200 success`
14. If validation fails or an exception occurs, `GlobalExceptionHandler` returns plain-text 400/500

---

## 14. Important runtime notes

- The endpoint expects `application/x-www-form-urlencoded` POST data.
- A request is only accepted if HTTP Basic auth credentials are valid.
- The controller always produces `text/plain`.
- The service can return success even when async processing times out.
- `SmsLookupOrchestrator` may return `null` if the UMID is not found or if lookups time out.
- Audit records are saved even for callbacks that do not match any transaction.
- The app uses 4 databases and checks all of them in parallel.

---

## 15. Suggested reading order for the code

1. `SmsCallbackServiceApplication.java`
2. `SecurityConfig.java`
3. `CorrelationIdFilter.java`
4. `CallbackRequestThrottlingFilter.java`
5. `SmsDeliveryCallbackController.java`
6. `DeliveryCallbackRequest.java`
7. `SmsDeliveryCallbackService.java`
8. `SmsLookupOrchestrator.java`
9. `SmsTransactionRepository.java`
10. `CallbackAuditRepository.java`
11. `DeliveryStatusProgressionService.java`
12. `SmsStatus.java`
13. `DataSourceConfig.java`
14. `ExecutorConfig.java`

---

## 16. Final explanation

This code is a good example of a Spring Boot callback-processing service with:
- controller validation
- security
- request tracing
- throttling
- async processing
- parallel database lookup
- JDBC-based repository access
- error handling with plain-text responses

If you want, I can also create a second file that draws a visual flow diagram and explains the callback payload fields one by one.