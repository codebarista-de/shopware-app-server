# Changelog

All notable changes to this project will be documented in this file.

## [2.0.0] - 2026-12-29

### Added

- allow searching admin api entities by versionId.
- `ShopwareApp` lifecycle hooks `onAppActivated()`, `onAppDeactivated()` and `onAppUpdated()`.
- Admin api method `triggerFlowEvent` to trigger Shopware flow events.
- The installed app version and the Shopware version of a shop are stored on app activation and update. They are
  available through `ShopwareShopEntity.getAppVersion()` (was always null) and `getShopwareVersion()` (was only set on
  registration).

### Changed

- **Breaking:** Requires Spring Boot 4 (Spring Framework 7, Spring Security 7, Hibernate 7, Liquibase 5).
  Use version 1.x for Spring Boot 3.
- **Breaking:** Requires Java 21 or later (was Java 17)
- **Breaking:** Uses Jackson 3 (`tools.jackson.*`), the default JSON library of Spring Boot 4.
  `ShopwareAppLifecycleDataDto.payload()` is now a `tools.jackson.databind.JsonNode` and `SignatureService`
  takes a `tools.jackson.databind.ObjectMapper`. Jackson annotations (`com.fasterxml.jackson.annotation.*`) are unchanged.
- Depends on `spring-boot-starter-webmvc`, `spring-boot-starter-restclient` and `spring-boot-starter-liquibase`,
  following the modularization of Spring Boot 4
- `commons-logging` is no longer excluded, it is the logging bridge of Spring Framework 7
- Gradle Module Metadata is no longer published.
- **Breaking:** `RestClient` replaces the `RestTemplate` (deprecated for removal in Spring Framework 7.1).
  The `shopwareRestTemplate` bean is replaced by the `RestClient` bean `shopwareRestClient`, and the constructors of
  `AdminApiService` and `ShopwareAccessTokenClientService` take a `RestClient`. The `AdminApi` interface is unchanged.
- **Breaking:** `AdminApiService.getForObject(URI, HttpHeaders, Class)` and
  `AdminApiService.postForObject(URI, HttpHeaders, Object, Class)` take the headers (and the request body) directly
  instead of an `HttpEntity`
- Exception messages for missing response bodies no longer contain the request headers (which included the access token)
- **Breaking:** `AdminApi.search` takes an `AdminApiContext` instead of a `shopwareLanguageId`. The overloads
  `search(app, shopId, entityName, query, responseType, String shopwareLanguageId)` and
  `search(app, shopId, entityName, query, responseType)` are removed, the context is now required.
  The same applies to `AdminApiService.postSearch`.

### Fixed

- `app-server.http-request-response-logging-enabled` had no effect: the `AdminApiService` constructor always added the
  logging interceptor to the shared HTTP client, so requests and responses were logged whenever the `AdminApiHTTPClient`
  logger was at DEBUG level, including the client secret and access token of the OAuth token request
- A registration confirmation with an empty Admin API secret key no longer overwrites the stored secret key. Regular app
  updates are not affected: Shopware only sends such a confirmation if it has no shop secret stored for the app when the
  app is updated, and therefore registers it again. This can happen, for example, if the registration confirmation
  request timed out during the initial installation (Shopware 6.7.14 or later). If there is no stored secret key,
  the registration is still confirmed, but Admin API requests fail with a descriptive `ShopwareAccessException`.
- A registration confirmation with an empty API key is rejected

### Removed

- **Breaking:** `spring-boot-starter-webflux` is no longer a dependency. The library never used it, but it added
  the reactive stack (Reactor, Netty) to every application. If your application uses `WebClient`, add
  `spring-boot-starter-webclient` (or `spring-boot-starter-webflux` for `Mono`/`Flux` only) to your own dependencies.

## [1.1.0] - 2026-02-24

### Added

- Shop secret rotation: existing shop secret remains active during re-registration until the new registration is confirmed
- Shop signature verification on re-registration: once a shop re-registers with a valid shop signature, all future re-registrations for that shop require a valid shop signature

### Changed

- Shop deletion is now a hard delete (row removed from database) instead of a soft delete (timestamp marker)

## [1.0.1] - 2026-01-09

### Added

- allow security filter chain that targets all endpoints

## [1.0.0] - 2025-11-22

### Added

- App registration and lifecycle management with multi-app support
- Request/response signature verification using HMAC-SHA256
- OAuth token management with automatic expiration handling
- WebClient-based Admin API client with search support
- SQLite persistence with zero-config in-memory default
- Liquibase database migrations
- Spring Boot auto-configuration

[2.0.0]: https://github.com/codebarista-de/shopware-app-server/releases/tag/v2.0.0
[1.1.0]: https://github.com/codebarista-de/shopware-app-server/releases/tag/v1.1.0
[1.0.1]: https://github.com/codebarista-de/shopware-app-server/releases/tag/v1.0.1
[1.0.0]: https://github.com/codebarista-de/shopware-app-server/releases/tag/v1.0.0
