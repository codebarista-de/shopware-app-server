package de.codebarista.shopware.appserver.service;

import de.codebarista.shopware.appserver.AdminApi;
import de.codebarista.shopware.appserver.AdminApiContext;
import de.codebarista.shopware.appserver.ShopwareApp;
import de.codebarista.shopware.appserver.config.AppServerProperties;
import de.codebarista.shopware.appserver.model.ShopwareShopEntity;
import de.codebarista.shopware.appserver.service.dto.CreateShopwareNotificationDto;
import de.codebarista.shopware.appserver.service.dto.search.SearchQuery;
import de.codebarista.shopware.appserver.service.dto.search.SearchResult;
import de.codebarista.shopware.appserver.service.dto.sync.SyncResult;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Service providing high-level Shopware Admin API operations.
 * <p>
 * This service is automatically configured by {@link de.codebarista.shopware.appserver.config.AppServerServiceAutoConfiguration}.
 * Users can override it by defining their own {@code AdminApiService} bean.
 */
public class AdminApiService implements AdminApi {
    public static final String BEARER_PREFIX = "Bearer ";
    private final RestClient restClient;
    private final ShopManagementService shopManagementService;
    private final ShopwareAccessTokenClientService shopwareAccessTokenClientService;
    private final boolean sslOnly;
    private int pageSize = 100;

    public AdminApiService(RestClient restClient,
                           ShopManagementService shopManagementService,
                           ShopwareAccessTokenClientService shopwareAccessTokenClientService,
                           @NonNull AppServerProperties appServerProperties) {
        this.restClient = restClient;
        this.shopManagementService = shopManagementService;
        this.shopwareAccessTokenClientService = shopwareAccessTokenClientService;
        sslOnly = appServerProperties.isSslOnly();
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }

    @Override
    public UriComponentsBuilder getShopUrlBuilder(ShopwareApp app, String shopId) {
        ShopwareShopEntity shop = shopManagementService.getShopByIdOrThrow(app, shopId);
        var builder = UriComponentsBuilder.fromUriString(shop.getShopRequestUrl());
        if (sslOnly) {
            builder.scheme("https");
        }
        return builder;
    }

    @Override
    @NonNull public <T> List<T> search(ShopwareApp app,
                                       String shopId,
                                       String entityName,
                                       @NonNull SearchQuery query,
                                       Class<? extends SearchResult<T>> responseType,
                                       AdminApiContext context) {
        List<T> results = new ArrayList<>();
        query.limit(pageSize);
        for (int currentPageNum = 1; ; currentPageNum++) {
            query.page(currentPageNum);
            SearchResult<T> page = postSearch(app, shopId, query, entityName, responseType, context);
            results.addAll(page.data());
            if (page.data().isEmpty() || page.total() < pageSize) {
                break;
            }
        }
        return results;
    }

    @Override
    public <T> @NonNull List<T> search(ShopwareApp app, String shopId, String entityName, SearchQuery query,
            Class<? extends SearchResult<T>> responseType) {
        return search(app, shopId, entityName, query, responseType, AdminApiContext.empty());
    }

    /**
     * Fetches a single page of a search via {@code POST /api/search/{entityName}}. Unlike
     * {@link #search(ShopwareApp, String, String, SearchQuery, Class, AdminApiContext)}, it does not page through the
     * results: limit and page are taken from the query as they are.
     *
     * @param app          the app that sends the request
     * @param shopId       the Shopware shop ID
     * @param searchQuery  the search criteria, including limit and page
     * @param entityName   the entity name; underscores are replaced with dashes, so {@code order_line_item} and
     *                     {@code order-line-item} both work
     * @param responseType the class of the search result
     * @param context      the language, version and currency ID sent as {@code sw-language-id}, {@code sw-version-id}
     *                     and {@code sw-currency-id} headers, if set
     * @param <T>          java type of the entity
     * @return the page of the search result
     * @throws de.codebarista.shopware.appserver.exception.NoSuchShopException if the shop is unknown to the app
     * @throws RestClientException if Shopware answers with a non-2xx status or without a body
     */
    public <T> SearchResult<T> postSearch(ShopwareApp app,
                                          String shopId,
                                          SearchQuery searchQuery,
                                          String entityName,
                                          Class<? extends SearchResult<T>> responseType,
                                          @NonNull AdminApiContext context) {
        var headers = getTokenAndSetAuthorizationHeader(app, shopId);
        headers.add(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
        // set this header to get a response from Shopware where all data is included in top DTO
        headers.add(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
        addContextHeaders(headers, context);

        // Replace underscores with dashes to prevent common API lookup failures.
        // When developers copy entity names from Shopware code (which uses
        // underscore_naming), those names won't work with the admin API that
        // expects dash-naming. This replacement allows both formats to work,
        // avoiding the frustrating debugging cycle of "entity not found" errors
        // when using underscored names copied directly from Definition classes.
        entityName = entityName.replace('_', '-');

        URI url = getShopUrlBuilder(app, shopId).pathSegment("api", "search", entityName).build().toUri();
        return postForObject(url, headers, searchQuery, responseType);
    }

    /**
     * Sends a GET request and returns the response body. A low-level method for Admin API endpoints that this
     * service does not cover; build the URL with {@link #getShopUrlBuilder(ShopwareApp, String)} and the headers with
     * {@link #getTokenAndSetAuthorizationHeader(ShopwareApp, String)}.
     *
     * @param url          the complete URL of the request
     * @param headers      the request headers, usually including the {@code Authorization} header
     * @param responseType the class the response body is deserialized to
     * @param <T>          java type of the response body
     * @return the response body
     * @throws RestClientException if Shopware answers with a non-2xx status or without a body
     */
    @NonNull public <T> T getForObject(URI url, HttpHeaders headers, Class<T> responseType) {
        T object = restClient.get()
                .uri(url)
                .headers(requestHeaders -> requestHeaders.addAll(headers))
                .retrieve()
                .body(responseType);
        if (object == null) {
            // Do not add the request to the message, its headers contain the access token
            throw new RestClientException(String.format("Missing response body on GET request for \"%s\"", url));
        }
        return object;
    }

    @Override
    public void pushSuccessMessage(ShopwareApp app, String shopId, String message) {
        pushMessage(app, shopId, CreateShopwareNotificationDto.success(message));
    }

    @Override
    public void pushInfoMessage(ShopwareApp app, String shopId, String message) {
        pushMessage(app, shopId, CreateShopwareNotificationDto.info(message));
    }

    @Override
    public void pushWarningMessage(ShopwareApp app, String shopId, String message) {
        pushMessage(app, shopId, CreateShopwareNotificationDto.warning(message));
    }

    @Override
    public void pushErrorMessage(ShopwareApp app, String shopId, String message) {
        pushMessage(app, shopId, CreateShopwareNotificationDto.error(message));
    }

    private void pushMessage(ShopwareApp app, String shopId, CreateShopwareNotificationDto notification) {
        postEntity(app, shopId, "notification", notification);
    }

    @Override
    public void triggerFlowEvent(ShopwareApp app, String shopId, String eventName, Object payload,
                                 @NonNull AdminApiContext context) {
        var url = getShopUrlBuilder(app, shopId)
                .pathSegment("api", "_action", "trigger-event", "{eventName}")
                .buildAndExpand(Map.of("eventName", eventName))
                .toUri();
        var headers = getTokenAndSetAuthorizationHeader(app, shopId);
        headers.add(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
        // The flows are not versioned: an event runs on the live data
        addContextHeaders(headers, context.withVersionId(null));
        postForObject(url, headers, payload, JsonNode.class);
    }

    /**
     * Adds the {@code sw-language-id}, {@code sw-version-id} and {@code sw-currency-id} headers for the values of the
     * context that are set.
     */
    private static void addContextHeaders(HttpHeaders headers, AdminApiContext context) {
        if (context.languageId() != null) {
            headers.add("sw-language-id", context.languageId());
        }
        if (context.versionId() != null) {
            headers.add("sw-version-id", context.versionId());
        }
        if (context.currencyId() != null) {
            headers.add("sw-currency-id", context.currencyId());
        }
    }

    @Override
    public <T> void postEntity(ShopwareApp app, String shopId, String entity, @NonNull T requestDto) {
        URI url = getShopUrlBuilder(app, shopId).pathSegment("api", entity).build().toUri();
        // Shopware responds with an empty body (204 No Content)
        restClient.post()
                .uri(url)
                .headers(requestHeaders -> requestHeaders.addAll(getTokenAndSetAuthorizationHeader(app, shopId)))
                .body(requestDto)
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    @NonNull public <T> T script(ShopwareApp app, String shopId, String hookName, Object requestBody, Class<T> responseClass) {
        var url = getShopUrlBuilder(app, shopId).pathSegment("api", "script", hookName).build().toUri();
        var headers = getTokenAndSetAuthorizationHeader(app, shopId);
        headers.add(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
        return postForObject(url, headers, requestBody, responseClass);
    }

    @Override
    @NonNull public SyncResult sync(ShopwareApp app, String shopId, Object requestBody) {
        return sync(app, shopId, requestBody, SyncResult.class);
    }

    @Override
    @NonNull public <T> T sync(ShopwareApp app, String shopId, Object requestBody, Class<T> responseClass) {
        var url = getShopUrlBuilder(app, shopId).pathSegment("api", "_action", "sync").build().toUri();
        var headers = getTokenAndSetAuthorizationHeader(app, shopId);
        headers.add(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
        headers.add("single-operation", "1");
        headers.add("indexing-behavior", "use-queue-indexing");
        return postForObject(url, headers, requestBody, responseClass);
    }

    /**
     * Sends a POST request and returns the response body. A low-level method for Admin API endpoints that this
     * service does not cover; build the URL with {@link #getShopUrlBuilder(ShopwareApp, String)} and the headers with
     * {@link #getTokenAndSetAuthorizationHeader(ShopwareApp, String)}. Not suitable for endpoints that answer with an
     * empty body (e.g. {@code 204 No Content}).
     *
     * @param url           the complete URL of the request
     * @param headers       the request headers, usually including the {@code Authorization} and
     *                      {@code Content-Type} headers
     * @param body          the request body, serialized according to the {@code Content-Type} header; {@code null}
     *                      sends no body
     * @param responseClass the class the response body is deserialized to
     * @param <T>           java type of the response body
     * @return the response body
     * @throws RestClientException if Shopware answers with a non-2xx status or without a body
     */
    @NonNull public <T> T postForObject(URI url, HttpHeaders headers, @Nullable Object body, Class<T> responseClass) {
        var spec = restClient.post()
                .uri(url)
                .headers(requestHeaders -> requestHeaders.addAll(headers));
        if (body != null) {
            spec.body(body);
        }
        T rsp = spec.retrieve().body(responseClass);
        if (rsp == null) {
            // Do not add the request to the message, its headers contain the access token
            throw new RestClientException(String.format("Missing response body on POST request for \"%s\"", url));
        }
        return rsp;
    }

    /**
     * Creates request headers with the {@code Authorization} header for the Admin API of the shop. The access token is
     * taken from the cache, or requested from the shop if there is no valid one.
     *
     * @param app    the app that sends the request
     * @param shopId the Shopware shop ID
     * @return new, modifiable headers containing only the {@code Authorization} header
     * @throws de.codebarista.shopware.appserver.exception.NoSuchShopException if the shop is unknown to the app
     * @throws RestClientException if a new access token is needed and the token request fails
     */
    public HttpHeaders getTokenAndSetAuthorizationHeader(ShopwareApp app, String shopId) {
        String accessToken = shopwareAccessTokenClientService.getAccessToken(app, shopId);
        var headers = new HttpHeaders();
        headers.add(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken);
        return headers;
    }
}
