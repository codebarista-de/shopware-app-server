package de.codebarista.shopware.appserver;

import ch.qos.logback.classic.spi.ILoggingEvent;
import de.codebarista.shopware.testutils.ShopwareHttpStubServer.StubResponse;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Same setup as {@link AdminApiHttpClientTest}, but with HTTP request/response logging enabled.
 */
@TestPropertySource(properties = "app-server.http-request-response-logging-enabled=true")
public class AdminApiHttpLoggingEnabledTest extends AdminApiHttpClientTest {

    @Test
    void logsRequestsAndResponsesWhenLoggingIsEnabled() {
        String shopId = givenShop();
        shopware.stub("POST", "/api/notification", StubResponse.empty(204));

        adminApi.pushInfoMessage(app, shopId, "hello");

        // token request + notification request, each logged as request and response
        assertThat(httpLog.list).extracting(ILoggingEvent::getMessage)
                .containsExactly("Request", "Response", "Request", "Response");
    }

    @Test
    void logsSecretsWhenLoggingIsEnabled() {
        String shopId = givenShop();
        shopware.stub("POST", "/api/notification", StubResponse.empty(204));

        adminApi.pushInfoMessage(app, shopId, "hello");

        // the logging is meant for debugging, so it must log the complete traffic including the secrets
        assertThat(httpLog.list).extracting(AdminApiHttpClientTest::render)
                .anyMatch(line -> line.contains(CLIENT_SECRET))
                .anyMatch(line -> line.contains(ACCESS_TOKEN));
    }

    @Override
    @Test
    void doesNotLogHttpTrafficWhenLoggingIsDisabled() {
        // not applicable, logging is enabled in this test class
    }

    @Override
    @Test
    void doesNotLogSecretsWhenLoggingIsDisabled() {
        // not applicable, logging is enabled in this test class
    }
}
