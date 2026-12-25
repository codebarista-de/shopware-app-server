package de.codebarista.shopware.appserver;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.annotation.JsonProperty;
import de.codebarista.shopware.appserver.exception.ShopwareAccessException;
import de.codebarista.shopware.appserver.model.ShopwareShopEntity;
import de.codebarista.shopware.appserver.service.ShopManagementService;
import de.codebarista.shopware.appserver.service.dto.search.SearchQuery;
import de.codebarista.shopware.appserver.service.dto.search.SearchResult;
import de.codebarista.shopware.testutils.ShopwareHttpStubServer;
import de.codebarista.shopware.testutils.ShopwareHttpStubServer.StubResponse;
import de.codebarista.shopware.testutils.TestAppA;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests the HTTP communication with the Shopware Admin API against a local stub server.
 * <p>
 * The HTTP request/response logging is disabled (default), but the log level of its logger is set to DEBUG
 * to verify that the property really disables it.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app-server.ssl-only=false",
        "logging.level.AdminApiHTTPClient=DEBUG"
})
public class AdminApiHttpClientTest {
    static final String HTTP_LOGGER_NAME = "AdminApiHTTPClient";
    static final String CLIENT_SECRET = "very-secret-client-secret";
    static final String ACCESS_TOKEN = "the-access-token";
    static final String TOKEN_PATH = "/api/oauth/token";

    static ShopwareHttpStubServer shopware;

    @Autowired
    AdminApi adminApi;

    @Autowired
    TestAppA app;

    @MockitoBean
    ShopManagementService shopManagementService;

    ListAppender<ILoggingEvent> httpLog;
    /**
     * Captures the log events of all loggers.
     */
    ListAppender<ILoggingEvent> allLogs;

    public record Manufacturer(@JsonProperty("id") String id, @JsonProperty("name") String name) {
    }

    public static class ManufacturerSearchResult extends SearchResult<Manufacturer> {
    }

    public record ScriptResponse(@JsonProperty("answer") int answer) {
    }

    @BeforeAll
    static void startShopware() {
        shopware = new ShopwareHttpStubServer();
    }

    @AfterAll
    static void stopShopware() {
        shopware.close();
    }

    @BeforeEach
    void setUp() {
        shopware.reset();
        shopware.stub("POST", TOKEN_PATH, StubResponse.json(200,
                "{\"token_type\":\"Bearer\",\"expires_in\":600,\"access_token\":\"" + ACCESS_TOKEN + "\"}"));
        httpLog = new ListAppender<>();
        httpLog.start();
        ((Logger) LoggerFactory.getLogger(HTTP_LOGGER_NAME)).addAppender(httpLog);
        allLogs = new ListAppender<>();
        allLogs.start();
        ((Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME)).addAppender(allLogs);
    }

    @AfterEach
    void tearDown() {
        ((Logger) LoggerFactory.getLogger(HTTP_LOGGER_NAME)).detachAppender(httpLog);
        ((Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME)).detachAppender(allLogs);
    }

    /**
     * Renders everything of a log event that may end up in a log: the message, the key value pairs and the
     * messages of the exception and its causes.
     */
    static String render(ILoggingEvent event) {
        var sb = new StringBuilder(event.getFormattedMessage());
        if (event.getKeyValuePairs() != null) {
            event.getKeyValuePairs().forEach(kv -> sb.append(' ').append(kv.key).append('=').append(kv.value));
        }
        for (IThrowableProxy t = event.getThrowableProxy(); t != null; t = t.getCause()) {
            sb.append(' ').append(t.getMessage());
        }
        return sb.toString();
    }

    /**
     * Registers a shop that points to the stub server. Every test uses its own shop ID, because
     * access tokens are cached per shop for the lifetime of the application context.
     */
    String givenShop() {
        String shopId = "shop-" + UUID.randomUUID();
        ShopwareShopEntity shop = mock(ShopwareShopEntity.class);
        when(shop.getShopId()).thenReturn(shopId);
        when(shop.getShopRequestUrl()).thenReturn(shopware.baseUrl());
        when(shop.getShopAdminApiKey()).thenReturn("client-id-" + shopId);
        when(shop.getShopAdminApiSecretKey()).thenReturn(CLIENT_SECRET);
        when(shop.getRegistrationConfirmedAt()).thenReturn(OffsetDateTime.now().minusDays(1));
        when(shopManagementService.getShopByIdOrThrow(any(), eq(shopId))).thenReturn(shop);
        return shopId;
    }

    @Test
    void requestsAccessTokenWithClientCredentials() {
        String shopId = givenShop();
        shopware.stub("POST", "/api/notification", StubResponse.empty(204));

        adminApi.pushSuccessMessage(app, shopId, "hello");

        var tokenRequests = shopware.requests("POST", TOKEN_PATH);
        assertThat(tokenRequests).hasSize(1);
        assertThat(tokenRequests.get(0).header("Content-Type")).startsWith("application/json");
        assertThat(tokenRequests.get(0).header("Accept")).isEqualTo("application/json");
        assertThat(tokenRequests.get(0).body())
                .contains("\"grant_type\":\"client_credentials\"")
                .contains("\"client_id\":\"client-id-" + shopId + "\"")
                .contains("\"client_secret\":\"" + CLIENT_SECRET + "\"");
    }

    @Test
    void reusesCachedAccessToken() {
        String shopId = givenShop();
        shopware.stub("POST", "/api/notification", StubResponse.empty(204));

        adminApi.pushInfoMessage(app, shopId, "first");
        adminApi.pushInfoMessage(app, shopId, "second");

        assertThat(shopware.requests("POST", TOKEN_PATH)).hasSize(1);
        assertThat(shopware.requests("POST", "/api/notification")).hasSize(2);
    }

    @Test
    void failedTokenRequestThrowsShopwareAccessException() {
        String shopId = givenShop();
        shopware.stub("POST", TOKEN_PATH, StubResponse.json(401, "{\"errors\":[]}"));

        assertThatThrownBy(() -> adminApi.pushInfoMessage(app, shopId, "hello"))
                .isInstanceOf(ShopwareAccessException.class);
        assertThat(shopware.requests("POST", "/api/notification")).isEmpty();
    }

    @Test
    void missingSecretKeyFailsWithoutTokenRequest() {
        String shopId = givenShop();
        when(shopManagementService.getShopByIdOrThrow(app, shopId).getShopAdminApiSecretKey()).thenReturn(null);

        assertThatThrownBy(() -> adminApi.pushInfoMessage(app, shopId, "hello"))
                .isInstanceOf(ShopwareAccessException.class)
                .hasMessageContaining("No Admin API credentials for shop " + shopId);
        assertThat(shopware.requests("POST", TOKEN_PATH)).isEmpty();
    }

    @Test
    void pushMessageSendsNotificationAndAcceptsEmptyResponse() {
        String shopId = givenShop();
        shopware.stub("POST", "/api/notification", StubResponse.empty(204));

        adminApi.pushErrorMessage(app, shopId, "Something went wrong");

        var request = shopware.requests("POST", "/api/notification").get(0);
        assertThat(request.header("Authorization")).isEqualTo("Bearer " + ACCESS_TOKEN);
        assertThat(request.header("Content-Type")).startsWith("application/json");
        assertThat(request.header("Accept")).isEqualTo("application/json");
        assertThat(request.body())
                .contains("\"status\":\"error\"")
                .contains("\"message\":\"Something went wrong\"");
    }

    @Test
    void searchSendsQueryAndParsesResult() {
        String shopId = givenShop();
        shopware.stub("POST", "/api/search/product-manufacturer", StubResponse.json(200,
                "{\"total\":2,\"data\":[{\"id\":\"m1\",\"name\":\"Acme\"},{\"id\":\"m2\",\"name\":\"Globex\"}]}"));

        List<Manufacturer> result = adminApi.search(app, shopId, "product_manufacturer", new SearchQuery(),
                ManufacturerSearchResult.class,
                AdminApiContext.languageId("language-id-123").withCurrencyId("currency-id-123"));

        assertThat(result).containsExactly(new Manufacturer("m1", "Acme"), new Manufacturer("m2", "Globex"));
        var request = shopware.requests("POST", "/api/search/product-manufacturer").get(0);
        assertThat(request.header("Authorization")).isEqualTo("Bearer " + ACCESS_TOKEN);
        assertThat(request.header("Accept")).isEqualTo("application/json");
        assertThat(request.header("sw-language-id")).isEqualTo("language-id-123");
        assertThat(request.header("sw-currency-id")).isEqualTo("currency-id-123");
        assertThat(request.body()).contains("\"limit\":100").contains("\"page\":1");
    }

    @Test
    void syncSendsSyncHeaders() {
        String shopId = givenShop();
        shopware.stub("POST", "/api/_action/sync", StubResponse.json(200, "{\"success\":true}"));

        var result = adminApi.sync(app, shopId, Map.of("op", "upsert"));

        assertThat(result.successful()).isTrue();
        var request = shopware.requests("POST", "/api/_action/sync").get(0);
        assertThat(request.header("Accept")).isEqualTo("application/json");
        assertThat(request.header("single-operation")).isEqualTo("1");
        assertThat(request.header("indexing-behavior")).isEqualTo("use-queue-indexing");
        assertThat(request.body()).isEqualTo("{\"op\":\"upsert\"}");
    }

    @Test
    void scriptParsesResponse() {
        String shopId = givenShop();
        shopware.stub("POST", "/api/script/my-hook", StubResponse.json(200, "{\"answer\":42}"));

        var result = adminApi.script(app, shopId, "my-hook", Map.of("question", "?"), ScriptResponse.class);

        assertThat(result).isEqualTo(new ScriptResponse(42));
    }

    @Test
    void scriptWithoutResponseBodyThrows() {
        String shopId = givenShop();
        shopware.stub("POST", "/api/script/my-hook", StubResponse.empty(200));

        assertThatThrownBy(() -> adminApi.script(app, shopId, "my-hook", Map.of(), ScriptResponse.class))
                .isInstanceOf(RestClientException.class)
                .hasMessageContaining("Missing response body");
    }

    @Test
    void triggerFlowEventPostsPayloadToTriggerEventEndpoint() {
        String shopId = givenShop();
        String path = "/api/_action/trigger-event/my_app.thing_created";
        shopware.stub("POST", path, StubResponse.json(200,
                "{\"message\":\"The trigger `my_app.thing_created`successfully dispatched!\"}"));
        var payload = new LinkedHashMap<String, Object>();
        payload.put("orderId", "order-id-123");
        payload.put("thingNumber", "T-1001");
        payload.put("quantity", 3);
        payload.put("express", true);
        payload.put("tags", List.of("a", "b"));
        payload.put("customer", Map.of("name", "Jane"));

        adminApi.triggerFlowEvent(app, shopId, "my_app.thing_created", payload, AdminApiContext.empty());

        var requests = shopware.requests("POST", path);
        assertThat(requests).hasSize(1);
        var request = requests.get(0);
        assertThat(request.header("Authorization")).isEqualTo("Bearer " + ACCESS_TOKEN);
        assertThat(request.header("Content-Type")).startsWith("application/json");
        assertThat(request.header("Accept")).isEqualTo("application/json");
        assertThat(request.body()).isEqualTo("{\"orderId\":\"order-id-123\",\"thingNumber\":\"T-1001\"," +
                "\"quantity\":3,\"express\":true,\"tags\":[\"a\",\"b\"],\"customer\":{\"name\":\"Jane\"}}");
        assertThat(request.header("sw-language-id")).isNull();
        assertThat(request.header("sw-currency-id")).isNull();
    }

    @Test
    void triggerFlowEventRunsTheFlowsInTheLanguageAndCurrencyOfTheContext() {
        String shopId = givenShop();
        String path = "/api/_action/trigger-event/my_app.thing_created";
        shopware.stub("POST", path, StubResponse.json(200,
                "{\"message\":\"The trigger `my_app.thing_created`successfully dispatched!\"}"));

        adminApi.triggerFlowEvent(app, shopId, "my_app.thing_created", Map.of("orderId", "order-id-123"),
                AdminApiContext.languageId("language-id-123").withCurrencyId("currency-id-123"));

        var request = shopware.requests("POST", path).getFirst();
        assertThat(request.header("sw-language-id")).isEqualTo("language-id-123");
        assertThat(request.header("sw-currency-id")).isEqualTo("currency-id-123");
        // Flows run on the live data
        assertThat(request.header("sw-version-id")).isNull();
    }

    @Test
    void triggerFlowEventRaisesAnErrorIfShopwareRejectsTheEvent() {
        String shopId = givenShop();
        // Shopware answers like this if the event is not declared or app_flow_event cannot be read
        shopware.stub("POST", "/api/_action/trigger-event/my_app.unknown", StubResponse.json(404,
                "{\"errors\":[{\"status\":\"404\",\"code\":\"FRAMEWORK__APP_FLOW_EVENT_NOT_FOUND\"}]}"));

        assertThatThrownBy(() -> adminApi.triggerFlowEvent(app, shopId, "my_app.unknown", Map.of(),
                AdminApiContext.empty()))
                .isInstanceOfSatisfying(RestClientResponseException.class,
                        e -> assertThat(e.getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void requestBodiesAreNotChunked() {
        String shopId = givenShop();
        shopware.stub("POST", "/api/_action/sync", StubResponse.json(200, "{\"success\":true}"));

        adminApi.sync(app, shopId, Map.of("op", "upsert"));

        var request = shopware.requests("POST", "/api/_action/sync").get(0);
        assertThat(request.header("Transfer-Encoding")).isNull();
        assertThat(request.header("Content-Length")).isEqualTo(String.valueOf(request.body().length()));
    }

    @Test
    void redirectsAreNotFollowedButRaiseAnError() {
        String shopId = givenShop();
        shopware.stub("POST", "/api/_action/sync", StubResponse.redirect(shopware.baseUrl() + "/elsewhere"));
        shopware.stub("POST", "/elsewhere", StubResponse.json(200, "{\"success\":true}"));
        shopware.stub("GET", "/elsewhere", StubResponse.json(200, "{\"success\":true}"));

        assertThatThrownBy(() -> adminApi.sync(app, shopId, Map.of()))
                .isInstanceOfSatisfying(RestClientResponseException.class,
                        e -> assertThat(e.getStatusCode().value()).isEqualTo(302));
        assertThat(shopware.requests().stream().filter(r -> r.path().equals("/elsewhere"))).isEmpty();
    }

    @Test
    void errorResponsesRaiseAnError() {
        String shopId = givenShop();
        shopware.stub("POST", "/api/_action/sync", StubResponse.json(500, "{\"errors\":[]}"));
        shopware.stub("POST", "/api/script/missing", StubResponse.json(404, "{\"errors\":[]}"));

        assertThatThrownBy(() -> adminApi.sync(app, shopId, Map.of()))
                .isInstanceOfSatisfying(RestClientResponseException.class,
                        e -> assertThat(e.getStatusCode().value()).isEqualTo(500));
        assertThatThrownBy(() -> adminApi.script(app, shopId, "missing", Map.of(), ScriptResponse.class))
                .isInstanceOfSatisfying(RestClientResponseException.class,
                        e -> assertThat(e.getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void doesNotLogHttpTrafficWhenLoggingIsDisabled() {
        String shopId = givenShop();
        shopware.stub("POST", "/api/notification", StubResponse.empty(204));

        adminApi.pushInfoMessage(app, shopId, "hello");

        assertThat(httpLog.list)
                .as("app-server.http-request-response-logging-enabled is false, nothing must be logged " +
                        "(the token request contains the client secret)")
                .isEmpty();
    }

    @Test
    void doesNotLogSecretsWhenLoggingIsDisabled() {
        String shopId = givenShop();
        shopware.stub("POST", "/api/notification", StubResponse.empty(204));
        shopware.stub("POST", "/api/_action/sync", StubResponse.json(500, "{\"errors\":[]}"));

        adminApi.pushInfoMessage(app, shopId, "hello");
        assertThatThrownBy(() -> adminApi.sync(app, shopId, Map.of()))
                .isInstanceOf(RestClientResponseException.class);

        assertThat(allLogs.list).extracting(AdminApiHttpClientTest::render)
                .as("app-server.http-request-response-logging-enabled is false, no logger must log secrets")
                .noneMatch(line -> line.contains(CLIENT_SECRET))
                .noneMatch(line -> line.contains(ACCESS_TOKEN));
    }
}
