package de.codebarista.shopware.appserver;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

public class ShopwareShopInfo {
    /**
     * TODO
     */
    @NonNull
    private final String shopId;

    /**
     * TODO
     */
    private final long internalShopId;

    /**
     * TODO
     */
    @NonNull
    private final String shopHost;

    /**
     * TODO
     */
    @Nullable
    private final String appVersion;

    /**
     * TODO
     */
    @Nullable
    private final String shopwareVersion;

    /**
     * TODO
     * @param shopId
     * @param internalShopId
     * @param shopHost
     * @param appVersion
     * @param shopwareVersion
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
    public @NonNull Long getInternalShopId() {
        return internalShopId;
    }

    /**
     * Gets the {@link #shopHost}.
     */
    public @NonNull String getShopHost() {
        return shopHost;
    }

    /**
     * Gets the {@link #appVersion}.
     */
    public Optional<String> getAppVersion() {
        return Optional.ofNullable(appVersion);
    }

    /**
     * Gets the {@link #shopwareVersion}.
     */
    public Optional<String> getShopwareVersion() {
        return Optional.ofNullable(shopwareVersion);
    }
}
