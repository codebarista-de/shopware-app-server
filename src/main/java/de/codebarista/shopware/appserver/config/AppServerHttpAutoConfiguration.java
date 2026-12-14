package de.codebarista.shopware.appserver.config;

import de.codebarista.shopware.appserver.service.HttpRequestResponseLoggingInterceptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Auto-configuration for HTTP client functionality in the Shopware App Server.
 * Configures the {@link RestClient} for Shopware API communication with proper error handling and logging.
 */
@AutoConfiguration
@ConditionalOnClass(RestClient.class)
@EnableConfigurationProperties(AppServerProperties.class)
public class AppServerHttpAutoConfiguration {
    private static final Logger LOGGER = LoggerFactory.getLogger(AppServerHttpAutoConfiguration.class);

    /**
     * Name of the {@link RestClient} bean used for the communication with Shopware.
     */
    public static final String SHOPWARE_REST_CLIENT = "shopwareRestClient";

    static final String HTTP_LOGGING_ENABLED_WARNING = """

            ********************************************************************************
            *  WARNING: HTTP REQUEST/RESPONSE LOGGING IS ENABLED
            *  (app-server.http-request-response-logging-enabled=true)
            *
            *  All Shopware API requests and responses are logged in PLAIN TEXT,
            *  INCLUDING SECRETS: client secrets, access tokens and Authorization headers.
            *  Messages are logged at DEBUG level to the logger '%s'.
            *
            *  Use this for debugging only. NEVER enable it in production.
            ********************************************************************************"""
            .formatted(HttpRequestResponseLoggingInterceptor.LOGGER_NAME);

    /**
     * Creates a RestClient specifically configured for Shopware API communication.
     * Features:
     * - Disabled automatic redirects to prevent infinite redirect loops
     * - Buffered request factory to disable chunked encoding (required for some Shopware endpoints)
     * - Treats all non-2xx responses as errors (by default, only 4xx and 5xx are errors)
     * - Sends {@code Accept: application/json} by default
     * - Optional request/response logging
     */
    @Bean(SHOPWARE_REST_CLIENT)
    @ConditionalOnMissingBean(name = SHOPWARE_REST_CLIENT)
    public RestClient shopwareRestClient(RestClient.Builder restClientBuilder, AppServerProperties properties) {
        // Disable automatic redirect following to prevent infinite redirects
        var jdkClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        // Wrap in a buffering request factory to disable chunked transfer encoding which does not work
        // with some Shopware Admin-API endpoints. The complete request body will be buffered in memory
        // before the request is sent off.
        var requestFactory = new BufferingClientHttpRequestFactory(new JdkClientHttpRequestFactory(jdkClient));

        var builder = restClientBuilder.clone()
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                // 4xx and 5xx responses are handled by the default status handler of the RestClient,
                // which throws HttpClientErrorException or HttpServerErrorException.
                // Responses with 1xx and 3xx status codes must be treated as errors as well.
                .defaultStatusHandler(
                        status -> !status.is2xxSuccessful() && !status.isError(),
                        (request, response) -> {
                            throw createUnexpectedStatusException(response);
                        });

        if (properties.isHttpRequestResponseLoggingEnabled()) {
            LOGGER.warn(HTTP_LOGGING_ENABLED_WARNING);
            builder.requestInterceptor(new HttpRequestResponseLoggingInterceptor());
        } else {
            LOGGER.debug("HTTP request/response logging is disabled");
        }

        return builder.build();
    }

    private static RestClientResponseException createUnexpectedStatusException(ClientHttpResponse response)
            throws IOException {
        HttpStatusCode statusCode = response.getStatusCode();
        byte[] body;
        try {
            body = response.getBody().readAllBytes();
        } catch (IOException ex) {
            body = new byte[0];
        }
        String message = String.format("Unexpected status %d %s", statusCode.value(), response.getStatusText());
        Charset charset = Optional.ofNullable(response.getHeaders().getContentType())
                .map(MediaType::getCharset)
                .orElse(StandardCharsets.UTF_8);
        return new RestClientResponseException(message, statusCode, response.getStatusText(),
                response.getHeaders(), body, charset);
    }
}
