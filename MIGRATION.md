# Migration Guide

This guide describes the changes you need to make when upgrading to a new major version of the Shopware App Server.
See [CHANGELOG.md](CHANGELOG.md) for all changes.

## Upgrading from 1.x to 2.0.0

Version 2.0.0 requires Spring Boot 4 and Java 21. Follow the
[Spring Boot 4.0 Migration Guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide)
for your application, then check the App Server specific changes:

- **Jackson 3:** Spring Boot 4 uses Jackson 3, so does the App Server. Replace `com.fasterxml.jackson.databind.*` and
  `com.fasterxml.jackson.core.*` imports with `tools.jackson.databind.*` and `tools.jackson.core.*`.
  This affects `ShopwareAppLifecycleDataDto.payload()` (now a `tools.jackson.databind.JsonNode`) and the
  `SignatureService` constructor (now takes a `tools.jackson.databind.ObjectMapper`).
  Jackson annotations (`com.fasterxml.jackson.annotation.*`) are unchanged.
- **Dependencies:** The App Server brings `spring-boot-starter-webmvc`, `spring-boot-starter-restclient` and
  `spring-boot-starter-liquibase` with it. If your build pins versions of `liquibase-core`, `sqlite-jdbc` or
  `hibernate-community-dialects`, remove them and let Spring Boot manage them (Hibernate 7, Liquibase 5).
- **WebFlux removed:** The App Server no longer brings `spring-boot-starter-webflux` (Reactor, Netty) with it.
  If your application uses `WebClient`, add `spring-boot-starter-webclient` to your dependencies.
- **`RestClient` instead of `RestTemplate`:** `RestTemplate` is deprecated for removal in Spring Framework 7.1.
  The `shopwareRestTemplate` bean is replaced by the `RestClient` bean `shopwareRestClient`
  (see [HTTP Client](README.md#http-client)).
  The constructors of `AdminApiService` and `ShopwareAccessTokenClientService` take a `RestClient`.
  If you only use the `AdminApi` interface, nothing changes for you.
- **`AdminApiService.getForObject`/`postForObject`:** Both methods no longer take an `HttpEntity`. Pass the headers
  and the request body directly:
  `getForObject(url, new HttpEntity<>(headers), type)` becomes `getForObject(url, headers, type)` and
  `postForObject(url, new HttpEntity<>(body, headers), type)` becomes `postForObject(url, headers, body, type)`.
- **HTTP logging:** `app-server.http-request-response-logging-enabled` now works as documented. In 1.x the
  logging was always active and only controlled by the log level of the `AdminApiHTTPClient` logger.
- **Tests:** Spring Boot 4 moved its test auto-configurations into separate modules, for example
  `@DataJpaTest` requires `spring-boot-starter-data-jpa-test` and is now located in
  `org.springframework.boot.data.jpa.test.autoconfigure`. `@SpringBootTest` no longer configures a `WebTestClient`
  automatically, add `@AutoConfigureWebTestClient` (from `spring-boot-starter-webflux-test`).
- **`AdminApi.search` requires an `AdminApiContext`:** The language ID and the entity version are passed as an
  `AdminApiContext`, and the overloads without a context are removed:
  `search(app, shopId, "product", query, ProductSearchResult.class, languageId)` becomes
  `search(app, shopId, "product", query, ProductSearchResult.class, AdminApiContext.languageId(languageId))`,
  and `search(app, shopId, "product", query, ProductSearchResult.class)` becomes
  `search(app, shopId, "product", query, ProductSearchResult.class, AdminApiContext.languageId(null))`.
  Use `AdminApiContext.versionId(versionId)` to read a specific entity version.
  The same applies to `AdminApiService.postSearch`.
