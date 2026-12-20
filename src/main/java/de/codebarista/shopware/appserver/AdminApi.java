package de.codebarista.shopware.appserver;

import de.codebarista.shopware.appserver.service.dto.search.SearchQuery;
import de.codebarista.shopware.appserver.service.dto.search.SearchResult;
import de.codebarista.shopware.appserver.service.dto.sync.SyncResult;
import org.jspecify.annotations.NonNull;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;

/**
 * Service interface for interacting with the Shopware Admin API.
 * <p>
 * This interface provides methods to interact with Shopware shops via their Admin API,
 * including sending notifications, searching entities, posting data, and executing sync operations.
 * All operations are authenticated using OAuth tokens managed by the App Server.
 */
public interface AdminApi {
    /**
     * Pushes a success notification to the Shopware Administration UI.
     *
     * @param app     the app from which the notification is sent
     * @param shopId  the Shopware shop ID to receive the notification
     * @param message the message text to display
     */
    void pushSuccessMessage(ShopwareApp app, String shopId, String message);

    /**
     * Pushes an info notification to the Shopware Administration UI.
     *
     * @param app     the app from which the notification is sent
     * @param shopId  the Shopware shop ID to receive the notification
     * @param message the message text to display
     */
    void pushInfoMessage(ShopwareApp app, String shopId, String message);

    /**
     * Pushes a warning notification to the Shopware Administration UI.
     *
     * @param app     the app from which the notification is sent
     * @param shopId  the Shopware shop ID to receive the notification
     * @param message the message text to display
     */
    void pushWarningMessage(ShopwareApp app, String shopId, String message);

    /**
     * Pushes an error notification to the Shopware Administration UI.
     *
     * @param app     the app from which the notification is sent
     * @param shopId  the Shopware shop ID to receive the notification
     * @param message the message text to display
     */
    void pushErrorMessage(ShopwareApp app, String shopId, String message);

    /**
     * Triggers a Flow Builder event that the app declares in its Resources/flow.xml.
     * Shopware passes the payload unchanged to the flows.
     * <p>
     * The flows run in the language and currency of the context. A mail sent by a flow is rendered with the mail
     * template's translation of that language, so pass the language of the entity the event is about, e.g. the
     * order's language and currency for an order. With an empty context the flows run in the shop's default language
     * and currency. Since Shopware 6.7.16 a flow's mail is not sent at all if the sales channel it is sent for does
     * not offer the currency of the context.
     *
     * @param app       the app that declares the event
     * @param shopId    the Shopware shop ID
     * @param eventName the event name as declared in the {@code flow.xml}, e.g. {@code my_app.thing_created}
     * @param payload   the event data, serialized to JSON
     * @param context   the language and currency the flows run in. <b>Do not set the version:</b>
     *                  Flows are not versioned, events run on the live data
     * @throws org.springframework.web.client.RestClientException if Shopware answers with a non-2xx status,
     *                                                            e.g. if the event is not declared or the
     *                                                            permission is missing
     */
    void triggerFlowEvent(ShopwareApp app, String shopId, String eventName, Object payload, AdminApiContext context);

    /**
     * Posts (creates) a new entity instance to the Shopware Admin API.
     *
     * @param app        the app making the request
     * @param shopId     the Shopware shop ID
     * @param entity     the entity name (e.g., "product", "order")
     * @param requestDto the entity data to post
     * @param <T>        the type of the request DTO
     */
    <T> void postEntity(ShopwareApp app, String shopId, String entity, T requestDto);

    /**
     * Searches all instances of an entity that match the query
     *
     * @param app          the app that implements the endpoint
     * @param shopId       the shop whose admin api is called
     * @param entityName   the name of the entity whose instances are searched.
     * @param query        the search criteria
     * @param responseType java type of the search result
     * @param context      the language of translated fields and the entity version the Admin API is queried in
     * @param <T>          java type of the entity
     * @return a list of all entity instances that match the query
     */
    @NonNull <T> List<T> search(ShopwareApp app, String shopId, String entityName, SearchQuery query, Class<? extends SearchResult<T>> responseType, AdminApiContext context);

    @NonNull <T> List<T> search(ShopwareApp app, String shopId, String entityName, SearchQuery query, Class<? extends SearchResult<T>> responseType);

    /**
     * Calls an Admin API endpoint implemented by a custom endpoint app script
     * <p>
     * <a href="https://developer.shopware.com/docs/guides/plugins/apps/app-scripts/custom-endpoints.html#admin-api-endpoints">See shopware developer documentation</a>
     *
     * @param app           the app that implements the endpoint
     * @param shopId        the shop whose admin api is called
     * @param hookName      the name of the folder that contains the app script without the 'app-' prefix
     * @param requestBody   object that will be serialized into the json body of the request
     * @param responseClass class in which the json response will be deserialized
     * @param <T>           type of the response class
     * @return deserialized json response
     */
    @NonNull <T> T script(ShopwareApp app, String shopId, String hookName, Object requestBody, Class<T> responseClass);

    /**
     * Executes a sync operation against the Shopware Admin API.
     * <p>
     * The Sync API allows for bulk operations (create, update, delete) across multiple entities in a single request.
     *
     * @param app         the app making the request
     * @param shopId      the Shopware shop ID
     * @param requestBody the sync payload containing operations to perform
     * @return the sync result indicating success or failure
     */
    @NonNull
    SyncResult sync(ShopwareApp app, String shopId, Object requestBody);

    /**
     * Executes a sync operation against the Shopware Admin API and deserializes the response.
     * <p>
     * The Sync API allows for bulk operations (create, update, delete) across multiple entities in a single request.
     *
     * @param app           the app making the request
     * @param shopId        the Shopware shop ID
     * @param requestBody   the sync payload containing operations to perform
     * @param responseClass the class to deserialize the response into
     * @param <T>           the type of the response
     * @return the deserialized sync response
     */
    @NonNull <T> T sync(ShopwareApp app, String shopId, Object requestBody, Class<T> responseClass);

    /**
     * Creates a UriComponentsBuilder pre-configured with the shop's base URL.
     * <p>
     * Use this to construct custom URLs for accessing Shopware resources.
     *
     * @param app    the app making the request
     * @param shopId the Shopware shop ID
     * @return a UriComponentsBuilder initialized with the shop's URL
     */
    UriComponentsBuilder getShopUrlBuilder(ShopwareApp app, String shopId);
}
