package de.codebarista.shopware.appserver.config;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

class AppServerHttpAutoConfigurationTest {
    private ListAppender<ILoggingEvent> log;

    @BeforeEach
    void setUp() {
        log = new ListAppender<>();
        log.start();
        ((Logger) LoggerFactory.getLogger(AppServerHttpAutoConfiguration.class)).addAppender(log);
    }

    @AfterEach
    void tearDown() {
        ((Logger) LoggerFactory.getLogger(AppServerHttpAutoConfiguration.class)).detachAppender(log);
    }

    @Test
    void warnsAboutSecretsInLogWhenHttpLoggingIsEnabled() {
        var properties = new AppServerProperties();
        properties.setHttpRequestResponseLoggingEnabled(true);

        new AppServerHttpAutoConfiguration().shopwareRestClient(RestClient.builder(), properties);

        assertThat(log.list)
                .filteredOn(event -> event.getLevel() == Level.WARN)
                .singleElement()
                .extracting(ILoggingEvent::getFormattedMessage)
                .asString()
                .contains("HTTP REQUEST/RESPONSE LOGGING IS ENABLED")
                .contains("INCLUDING SECRETS")
                .contains("AdminApiHTTPClient")
                .contains("NEVER enable it in production");
    }

    @Test
    void doesNotWarnWhenHttpLoggingIsDisabled() {
        new AppServerHttpAutoConfiguration().shopwareRestClient(RestClient.builder(), new AppServerProperties());

        assertThat(log.list).noneMatch(event -> event.getLevel().isGreaterOrEqual(Level.WARN));
    }
}
