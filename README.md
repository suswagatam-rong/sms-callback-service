# SMS Callback Service

## Overview

The **SMS Callback Service** is an enterprise-grade Spring Boot application responsible for receiving asynchronous SMS Delivery Reports (DLRs) from an external SMS Gateway and updating the corresponding SMS records maintained across multiple Oracle databases.

The application is designed for deployment in a highly available banking infrastructure comprising multiple WebSphere Traditional application servers and multiple standalone Oracle database instances.

---

# Business Objective

After an SMS is submitted to the SMS Gateway, the gateway returns a unique **UMID** for every message.

The application that sends the SMS stores this UMID in one of four Oracle databases.

Later, when the SMS is delivered (or fails), the SMS Gateway invokes a callback endpoint exposed by this service.

Using the received UMID, this application locates the original SMS record and updates its delivery status.

---

# High Level Architecture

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

# Callback Flow

```
SMS Gateway

        │

        ▼

Authenticate Request

        │

        ▼

Validate Payload

        │

        ▼

Parallel Lookup across all Oracle Databases

        │

        ▼

Locate UMID

        │

        ▼

Update Delivery Status

        │

        ▼

Audit Log

        │

        ▼

Return HTTP 200 + "success"
```

---

# Deployment Architecture

Application Servers

- IBM WebSphere Traditional
- 15 Application Servers
- Stateless Deployment

Database

- Oracle 19c
- Four independent database instances
- Identical schema
- Distinct business data

Network

- HTTPS
- Load Balanced
- Basic Authentication


## External Configuration for Secrets

This service is configured to load sensitive values from a server-hosted properties file that is not packaged inside the WAR.

Spring Boot imports the file from one of these locations at startup:

- `/etc/sms-callback-service/application.properties`
- `./config/application.properties`

The properties file must contain credentials and secrets such as database usernames/passwords and callback security credentials. Example keys include:

- `spring.datasource.db1.username`
- `spring.datasource.db1.password`
- `spring.datasource.db2.username`
- `spring.datasource.db2.password`
- `spring.datasource.db3.username`
- `spring.datasource.db3.password`
- `spring.datasource.db4.username`
- `spring.datasource.db4.password`
- `sms.callback.security.username`
- `sms.callback.security.password`

A sample template is provided in `application.properties.example`.

## Adaptive Callback Throttling

To protect the callback endpoint under heavy load, the service now performs adaptive throttling for `/sms/callback/delivery`.

The filter rejects requests with `429 Too Many Requests` when either:

- the `sms.callback.throttling.max-concurrent-requests` limit is reached, or
- the `sms.callback.throttling.queue-saturation-threshold` for the update executor is exceeded.

Default values are configured in `application.yaml`:

- `sms.callback.throttling.max-concurrent-requests: 50`
- `sms.callback.throttling.acquire-timeout-ms: 50`
- `sms.callback.throttling.queue-saturation-threshold: 0.8`

This helps keep the service responsive under bursts and prevents the update executor from becoming overloaded.

## Deployment tuning

For production deployment, adjust these values based on:

- expected callback request rate
- available JVM thread capacity
- timeouts and database response times
- WebSphere container limits

Tune `queue-saturation-threshold` conservatively to reject before internal queues become full.

---

# Technology Stack

| Technology | Version |
|------------|---------|
| Java | 8 |
| Spring Boot | 2.7.x |
| Spring MVC | 5.x |
| Spring Security | Basic Authentication |
| Spring JDBC | NamedParameterJdbcTemplate |
| Oracle Database | 19c |
| Maven | 3.x |
| Log4j2 | 2.x |
| WebSphere | Traditional |

---

# Key Architectural Decisions

## Stateless Application

The service maintains no in-memory business state.

Any application server can process any callback request.

---

## Spring JDBC

Spring JDBC is used instead of JPA because

- Multiple databases
- Better SQL control
- Lower overhead
- Simpler multi-datasource configuration
- Better performance for lookup/update operations

---

## Parallel Database Lookup

The originating database of a UMID is unknown.

Every callback performs parallel lookup across all four Oracle databases.

The first successful match is updated.

---

## Multi DataSource

The application configures four independent Oracle DataSources.

Each DataSource maintains its own

- Connection Pool
- JdbcTemplate
- NamedParameterJdbcTemplate

---

## Lookup Orchestrator

A dedicated orchestration component coordinates

- Parallel lookup
- Timeouts
- Failure handling
- Result aggregation

The business layer never directly communicates with individual databases.

---

## Threading Model

Dedicated bounded thread pools are used for

- Database Lookup
- Database Update

No business logic executes on request threads.

---

## Logging

The application maintains

- Request Logs
- Audit Logs
- Error Logs
- Performance Metrics

Every callback can be traced using

- UMID
- Correlation ID

---

## Security

- HTTPS
- Basic Authentication
- Request Validation

Future enhancements

- IP Whitelisting
- Mutual TLS
- API Gateway

---

# Project Structure

```
src/main/java/com/tcs/sms/callback

config/
constants/
controller/
dto/
exception/
executor/
filter/
interceptor/
model/
orchestrator/
repository/
security/
service/
util/
```

---

# Future Enhancements

The architecture intentionally separates business logic from infrastructure to allow future integration with

- Kafka
- RabbitMQ
- Redis
- Oracle RAC
- Prometheus
- Grafana

without major code changes.

---

# Design Goals

- High Availability
- Horizontal Scalability
- Low Latency
- High Throughput
- Maintainability
- Extensibility
- Fault Tolerance
- Production Observability

---

# Current Development Status

- [x] Project Initialized
- [ ] Maven Configuration
- [ ] Infrastructure Configuration
- [ ] Security
- [ ] Multi DataSource
- [ ] Thread Pools
- [ ] Lookup Orchestrator
- [ ] Repository Layer
- [ ] Service Layer
- [ ] REST Controller
- [ ] Exception Handling
- [ ] Logging
- [ ] Testing
- [ ] Deployment Validation