# PharmaSync Debug Notes (Real Build & Test Failures Encountered)

## Issue 1: Spring Boot 4 / Jackson 3 `SerializationFeature.write-dates-as-timestamps` Binding Failure (Phase 2)
- **Command**: `mvn.cmd test` (Phase 2, `head-office`)
- **Symptom**: `HeadOfficeApplicationTests` failed to load `ApplicationContext` with:
  `BindException: Failed to bind properties under 'spring.jackson.serialization' to java.util.Map<tools.jackson.databind.SerializationFeature, java.lang.Boolean>`
  `Caused by: java.lang.IllegalArgumentException: No enum constant tools.jackson.databind.SerializationFeature.write-dates-as-timestamps`
- **Root Cause**: Spring Boot 4.0.10 migrates from Jackson 2 to Jackson 3 (`tools.jackson.databind`), where `WRITE_DATES_AS_TIMESTAMPS` was removed from `SerializationFeature` (moved to `DateTimeFeature`) and ISO-8601 formatting is enabled by default.
- **Fix**: Removed the legacy Spring Boot 3 property `spring.jackson.serialization.write-dates-as-timestamps: false` from `head-office/src/main/resources/application.yml`.
