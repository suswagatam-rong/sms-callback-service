# SMS Callback Service - RAC Redesign

This package contains the replacement/new files for the Oracle RAC redesign.

## Target architecture

DB1, DB2, DB3 and DB4 are consolidated into one Oracle RAC database/service.

The application therefore uses one logical datasource. There is no application-level database selection, database registry, or parallel four-database lookup.

## Table responsibilities

### CERSAI_BULK_SEARCH_ENQUIRY

Existing table. This service is READ ONLY against it.

Used fields:

- `SMS_REF_ID` - gateway UMID/reference
- `MOBILE_NO` - original mobile number
- `SMS_SENT_STATUS` - Y/N indicating whether SMS was successfully sent

No UPDATE is performed against this table.

### SMS_TRANSACTION

New table.

One row per `SMS_REF_ID`.

Contains the latest delivery state received by the service. The latest state is determined by `DELIVERY_TIME`, not by enum ordering.

### SMS_CALLBACK_AUDIT

New append-only table.

Every callback creates exactly one audit row, including:

- unknown references
- duplicate callbacks
- out-of-order callbacks
- SMS_SENT_STATUS mismatches
- successful updates

## Status lifecycle

The internal status enum is:

- SUBMITTED
- SENT
- DELIVERED
- FAILED
- EXPIRED
- REJECTED

There is intentionally no status progression ordering.

The latest row in SMS_TRANSACTION is determined by the event's DELIVERY_TIME.

An older callback can therefore never overwrite a newer transaction state.

The audit table always records the callback, regardless of whether SMS_TRANSACTION was updated.

## SMS_SENT_STATUS = N edge case

A callback is NOT rejected when CERSAI_BULK_SEARCH_ENQUIRY.SMS_SENT_STATUS is N.

The callback is still persisted into SMS_TRANSACTION and SMS_CALLBACK_AUDIT.

The mismatch is recorded using:

- `SMS_SENT_STATUS_AT_CALLBACK = N`
- `SENT_STATUS_MISMATCH = Y`
- `EVENT_TYPE = SENT_STATUS_MISMATCH`

CERSAI_BULK_SEARCH_ENQUIRY is never modified.

## Files to delete from the old implementation

- DatabaseInstance.java
- JdbcTemplateRegistry.java
- SmsLookupOrchestrator.java
- LookupResult.java
- DeliveryStatusProgressionService.java

## Important integration note

The package intentionally contains only redesigned/replacement files. Existing unrelated security, filter, exception, correlation-ID and controller infrastructure should be retained from the original repository and merged with these files.

The exact Oracle RAC JDBC URL, pool sizing and gateway status vocabulary must be confirmed with the DBA/gateway specification before production deployment.
