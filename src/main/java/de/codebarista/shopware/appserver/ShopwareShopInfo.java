package de.codebarista.shopware.appserver;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Information about a shop that has registered an app.
 *
 * @see ShopwareShopInfoService
 */
public class ShopwareShopInfo {
    /**
     * The Shopware shop ID, which is sent by the shop with every request.
     */
    @NonNull
    private final String shopId;

    /**
     * The ID which identifies the shop in this app-backend service instance.
     */
    private final long internalShopId;

    /**
     * The host of the shop, e.g. "myshop.mydomain.de".
     */
    @NonNull
    private final String shopHost;

    /**
     * The version of the app installed in the shop, as of the last app activation or update.
     * Null if neither has been received yet.
     */
    @Nullable
    private final String appVersion;

    /**
     * The Shopware version of the shop, as of the last app registration, activation or update.
     * The shop may have been updated since then. Null if the shop never sent its version.
     */
    @Nullable
    private final String shopwareVersion;

    /**
     * Creates a new shop info.
     *
     * @param shopId          the Shopware shop ID
     * @param internalShopId  the ID which identifies the shop in this app-backend service instance
     * @param shopHost        the host of the shop, e.g. "myshop.mydomain.de"
     * @param appVersion      the version of the app installed in the shop, or {@code null} if unknown
     * @param shopwareVersion the Shopware version of the shop, or {@code null} if unknown
     */
    public ShopwareShopInfo(@NonNull String shopId,
                            long internalShopId,
                            @NonNull String shopHost,
                            @Nullable String appVersion,
                            @Nullable String shopwareVersion) {
        this.shopId = shopId;
        this.internalShopId = internalShopId;
        this.shopHost = shopHost;
        this.appVersion = appVersion;
        this.shopwareVersion = shopwareVersion;
    }

    /**
     * Gets the {@link #shopId}.
     */
    public @NonNull String getShopId() {
        return shopId;
    }

    /**
     * Gets the {@link #internalShopId}.
     */
    public long getInternalShopId() {
        return internalShopId;
    }

    /**
     * Gets the {@link #shopHost}.
     */
    public @NonNull String getShopHost() {
        return shopHost;
    }

    /**
     * Gets the version of the app installed in the shop, as of the last app activation or update.
     * Empty if neither has been received yet.
     */
    public Optional<String> getAppVersion() {
        return Optional.ofNullable(appVersion);
    }

    /**
     * Gets the Shopware version of the shop, as of the last app registration, activation or update.
     * The shop may have been updated since then. Empty if the shop never sent its version.
     */
    public Optional<String> getShopwareVersion() {
        return Optional.ofNullable(shopwareVersion);
    }
}
