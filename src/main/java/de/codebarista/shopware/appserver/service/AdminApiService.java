package de.codebarista.shopware.appserver.service;

import de.codebarista.shopware.appserver.AdminApi;
import de.codebarista.shopware.appserver.ShopwareApp;
import de.codebarista.shopware.appserver.config.AppServerProperties;
import de.codebarista.shopware.appserver.model.ShopwareShopEntity;
import de.codebarista.shopware.appserver.service.dto.CreateShopwareNotificationDto;
import de.codebarista.shopware.appserver.service.dto.search.SearchQuery;
import de.codebarista.shopware.appserver.service.dto.search.SearchResult;
import de.codebarista.shopware.appserver.service.dto.sync.SyncResult;
import jakarta.annotation.Nonnull;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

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
                           AppServerProperties appServerProperties) {
        this.restClient = restClient;
        this.shopManagementService = shopManagementService;
        this.shopwareAccessTokenClientService = shopwareAccessTokenClientService;
        sslOnly = appServerProperties.isSslOnly();
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }

    public UriComponentsBuilder getShopUrlBuilder(ShopwareApp app, String shopId) {
        ShopwareShopEntity shop = shopManagementService.getShopByIdOrThrow(app, shopId);
        var builder = UriComponentsBuilder.fromUriString(shop.getShopRequestUrl());
        if (sslOnly) {
            builder.scheme("https");
        }
        return builder;
    }

    @Nonnull public <T> List<T> search(ShopwareApp app,
                                       String shopId,
                                       String entityName,
                                       SearchQuery query,
                                       Class<? extends SearchResult<T>> responseType,
                                       String shopwareLanguageId) {
        List<T> results = new ArrayList<>();
        query.limit(pageSize);
        for (int currentPageNum = 1; ; currentPageNum++) {
            query.page(currentPageNum);
            SearchResult<T> page = postSearch(app, shopId, query, entityName, responseType, shopwareLanguageId);
            results.addAll(page.data());
            if (page.data().isEmpty() || page.total() < pageSize) {
                break;
            }
        }
        return results;
    }

    public <T> SearchResult<T> postSearch(ShopwareApp app,
                                          String shopId,
                                          SearchQuery searchQuery,
                                          String entityName,
                                          Class<? extends SearchResult<T>> responseType,
                                          String shopwareLanguageId) {
        var headers = getTokenAndSetAuthorizationHeader(app, shopId);
        headers.add(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
        // set this header to get a response from Shopware where all data is included in top DTO
        headers.add(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
        if (shopwareLanguageId != null) {
            headers.add("sw-language-id", shopwareLanguageId);
        }

        // Replace underscores with dashes to prevent common API lookup failures.
        // When developers copy entity names from Shopware code (which uses
        // underscore_naming), those names won't work with the admin API that
        // expects dash-naming. This replacement allows both formats to work,
        // avoiding the frustrating debugging cycle of "entity not found" errors
        // when using underscored names copied directly from Definition classes.
        entityName = entityName.replace('_', '-');

        URI url = getShopUrlBuilder(app, shopId).pathSegment("api", "search", entityName).build().toUri();
        return postForObject(url, new HttpEntity<>(searchQuery, headers), responseType);
    }


    @Nonnull public <T> T getForObject(URI url, HttpEntity<?> request, Class<T> responseType) {
        T object = request(HttpMethod.GET, url, request).retrieve().body(responseType);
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

    public <T> void postEntity(ShopwareApp app, String shopId, String entity, T requestDto) {
        URI url = getShopUrlBuilder(app, shopId).pathSegment("api", entity).build().toUri();
        var request = new HttpEntity<>(requestDto, getTokenAndSetAuthorizationHeader(app, shopId));
        // Shopware responds with an empty body (204 No Content)
        request(HttpMethod.POST, url, request).retrieve().toBodilessEntity();
    }

    @Override
    @Nonnull public <T> T script(ShopwareApp app, String shopId, String hookName, Object requestBody, Class<T> responseClass) {
        var url = getShopUrlBuilder(app, shopId).pathSegment("api", "script", hookName).build().toUri();
        var headers = getTokenAndSetAuthorizationHeader(app, shopId);
        headers.add(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
        return postForObject(url, new HttpEntity<>(requestBody, headers), responseClass);
    }

    @Override
    @Nonnull public SyncResult sync(ShopwareApp app, String shopId, Object requestBody) {
        return sync(app, shopId, requestBody, SyncResult.class);
    }

    @Override
    @Nonnull public <T> T sync(ShopwareApp app, String shopId, Object requestBody, Class<T> responseClass) {
        var url = getShopUrlBuilder(app, shopId).pathSegment("api", "_action", "sync").build().toUri();
        var headers = getTokenAndSetAuthorizationHeader(app, shopId);
        headers.add(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
        headers.add("single-operation", "1");
        headers.add("indexing-behavior", "use-queue-indexing");
        return postForObject(url, new HttpEntity<>(requestBody, headers), responseClass);
    }

    @Nonnull public <T> T postForObject(URI url, HttpEntity<?> request, Class<T> responseClass) {
        T rsp = request(HttpMethod.POST, url, request).retrieve().body(responseClass);
        if (rsp == null) {
            // Do not add the request to the message, its headers contain the access token
            throw new RestClientException(String.format("Missing response body on POST request for \"%s\"", url));
        }
        return rsp;
    }

    private RestClient.RequestBodySpec request(HttpMethod method, URI url, HttpEntity<?> request) {
        var spec = restClient.method(method)
                .uri(url)
                .headers(headers -> headers.addAll(request.getHeaders()));
        Object body = request.getBody();
        if (body != null) {
            spec.body(body);
        }
        return spec;
    }

    public HttpHeaders getTokenAndSetAuthorizationHeader(ShopwareApp app, String shopId) {
        String accessToken = shopwareAccessTokenClientService.getAccessToken(app, shopId);
        var headers = new HttpHeaders();
        headers.add(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken);
        return headers;
    }
}
