package de.codebarista.shopware.appserver;

import de.codebarista.shopware.appserver.api.dto.action.ActionRequestDto;
import de.codebarista.shopware.appserver.api.dto.action.ActionResponseDto;
import de.codebarista.shopware.appserver.api.dto.event.ShopwareEventDto;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * Represents an App Backend for a Shopware App.
 * <p>
 * Implementations need to be Spring Beans.
 */
public interface ShopwareApp {
    /**
     * The subdomain of the app, which is used to map requests to apps and therefore called app-key.
     * The backend part of a shopware app must always be hosted under a subdomain.
     * The subdomain identifies the app and must be unique.
     * When a request from shopware arrives the value returned by this method is used
     * to identify the correct ShopwareApp implementation to handle the request.
     *
     * @return a subdomain (e.g. "upload-app")
     */
    @NonNull
    String getAppKey();

    /**
     * The shared secret that is used by shopware to sign requests to the app backend
     *
     * @return the app secret
     */
    @NonNull
    String getAppSecret();

    /**
     * The technical name of the Shopware app.
     * Must match the value of the {@code <name>} tag of the manifest.xml
     *
     * @return the app name
     */
    @NonNull
    String getAppName();

    /**
     * Version of the app backend.
     * <p>
     * If not null, the version string will be injected into admin extension html pages as a dataset
     * attribute 'version' of the body element.
     * <p>
     * This returns the version of the app backend, not the app version installed in a specific shop.
     *
     * @return the version of the app backend or null.
     */
    @Nullable
    String getVersion();

    /// The name of the app-folder in the shopware-admin-extension folder which contains the admin extension for this app.
    ///
    /// The shopware-admin-extension folder is located in src/main/resources/public/shopware/admin.
    /// Inside the app-folder one or more version-folders which contain index.html files are expected.
    /// E.g.:
    /// <pre>
    /// src/main/resources/public/shopware/admin/myapp/v1/index.html
    /// </pre>
    /// <p>
    /// The following dataset attributes are injected into the HTML page if a corresponding placeholder is present:
    /// <table>
    ///     <tr>
    ///         <th>Attribute</th>
    ///         <th>Placeholder</th>
    ///         <th>Description</th>
    ///     </tr>
    ///     <tr>
    ///         <td>token</td>
    ///         <td>data-token=""</td>
    ///         <td>
    ///             A token that can be used to authenticate requests against the app backend.
    ///             Tokens can be validated with the [TokenService].
    ///         </td>
    ///     </tr>
    ///     <tr>
    ///         <td>version</td>
    ///         <td>data-version=""</td>
    ///         <td>
    ///             The string returned by [ShopwareApp#getVersion()]. Empty string if the version is null.
    ///         </td>
    ///     </tr>
    /// </table>
    /// All occurrences of a placeholder will be replaced.
    /// <p>
    /// The version dataset attribute should not be confused with the version-folder.
    /// Both serve a different purpose.
    ///
    /// @return a sub-folder name or null if the app does not have an admin extension
    @Nullable
    String getAdminExtensionFolderName();

    /**
     * Invoked when a new shop is registered with the app backend.
     * Triggered when the app is installed in a shopware instance.
     *
     * @param shopHost       the host name of the shop (usually a domain)
     * @param shopId         the ID of the shop assigned by shopware
     * @param internalShopId the ID which identifies the shop in this app-backend service instance
     */
    void onRegisterShop(@NonNull String shopHost, @NonNull String shopId, long internalShopId);

    /**
     * Invoked when a shop that is already registered is registered again.
     * This can happen if the app is not cleanly uninstalled or if the uninstall-request
     * does not reach the app-backend.
     *
     * @param shopHost       the host name of the shop (usually a domain)
     * @param shopId         the ID of the shop assigned by shopware
     * @param internalShopId the ID which identifies the shop in this app-backend service instance
     */
    void onReRegisterShop(@NonNull String shopHost, @NonNull String shopId, long internalShopId);

    /**
     * Invoked when a shop is deleted from the app backend.
     * Triggered when the app is uninstalled in a shopware instance.
     *
     * @param shopHost       the host name of the shop (usually a domain)
     * @param shopId         the ID of the shop assigned by shopware
     * @param internalShopId the ID which identifies the shop in this app-backend service instance
     */
    void onDeleteShop(@NonNull String shopHost, @NonNull String shopId, long internalShopId);

    /**
     * Invoked when the app is activated in a registered shop, including the activation right after installation.
     * Requires the {@code app.activated} webhook in the manifest.xml, pointing to
     * {@code /shopware/api/v1/lifecycle/activated}.
     * <p>
     * Shopware sends this event synchronously and waits for the response while activating the app.
     * Implementations must return quickly; run Admin API calls or other long-running work asynchronously.
     * <p>
     * Does nothing by default.
     *
     * @param shopHost       the host name of the shop (usually a domain)
     * @param shopId         the ID of the shop assigned by shopware
     * @param internalShopId the ID which identifies the shop in this app-backend service instance
     */
    default void onAppActivated(@NonNull String shopHost, @NonNull String shopId, long internalShopId) {
    }

    /**
     * Invoked when the app is deactivated in a registered shop.
     * Requires the {@code app.deactivated} webhook in the manifest.xml, pointing to
     * {@code /shopware/api/v1/lifecycle/deactivated}.
     * <p>
     * Shopware sends this event synchronously and waits for the response while deactivating the app.
     * Implementations must return quickly. Note that the app's Admin API access may already be revoked.
     * <p>
     * Does nothing by default.
     *
     * @param shopHost       the host name of the shop (usually a domain)
     * @param shopId         the ID of the shop assigned by shopware
     * @param internalShopId the ID which identifies the shop in this app-backend service instance
     */
    default void onAppDeactivated(@NonNull String shopHost, @NonNull String shopId, long internalShopId) {
    }

    /**
     * Invoked when the app is updated to a new version in a registered shop.
     * Requires the {@code app.updated} webhook in the manifest.xml, pointing to
     * {@code /shopware/api/v1/lifecycle/updated}.
     * <p>
     * Shopware sends this event synchronously and waits for the response while updating the app.
     * Implementations must return quickly; run Admin API calls or other long-running work asynchronously.
     * <p>
     * Does nothing by default.
     *
     * @param shopHost       the host name of the shop (usually a domain)
     * @param shopId         the ID of the shop assigned by shopware
     * @param internalShopId the ID which identifies the shop in this app-backend service instance
     * @param appVersion     the new version of the app (the version in the app's manifest.xml)
     */
    default void onAppUpdated(@NonNull String shopHost, @NonNull String shopId, long internalShopId,
                              @NonNull String appVersion) {
    }

    /**
     * Method that is invoked when an Event from a Webhook is triggered, to which the App is subscribed in the manifest.xml.
     * <p>
     * Define webhooks in your manifest.xml to receive notifications about Shopware events.
     * When an event occurs in a shop, this method is called with the event details.
     *
     * @param event              the event data sent by Shopware containing payload, event name, and source information
     * @param internalShopId     the ID which identifies the shop in this app-backend service instance
     * @param userLocale         the locale of the user who triggered the event, if available
     * @param shopwareLanguageId the Shopware language ID for the context in which the event occurred
     */
    void onEvent(@NonNull ShopwareEventDto event, long internalShopId, @Nullable Locale userLocale, @Nullable String shopwareLanguageId);

    /**
     * Method that is invoked when an Action, that is defined in the App's manifest.xml, is triggered.
     * As a response a notification can be displayed in Shopware, a modal dialog or a new tab can be opened
     * or the page can be refreshed.
     * <p>
     * Return {@code null} to disable Action handling. In this case Action requests will be responded with a 401 (UNAUTHORIZED).
     *
     * @param action             Those endpoints are called when an Action button is clicked or a Shopware event occurs, that the App registered to in the `manifest.xml`.
     * @param internalShopId     the ID which identifies the shop in this app-backend service instance
     * @param userLocale
     * @param shopwareLanguageId
     * @return a response to the Action or {@code null}, if action handling is disabled.
     */
    @Nullable
    ActionResponseDto<?> onAction(@NonNull ActionRequestDto action, long internalShopId, @Nullable Locale userLocale, @Nullable String shopwareLanguageId);
}
