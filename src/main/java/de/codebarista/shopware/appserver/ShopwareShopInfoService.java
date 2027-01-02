package de.codebarista.shopware.appserver;

import org.jspecify.annotations.NonNull;

import java.util.Optional;

/**
 * Service for retrieving information about the shops that have registered an app.
 * <p>
 *
 * Shops that have never confirmed their registration are not returned. This includes lookups of a new shop in
 * {@link ShopwareApp#onRegisterShop}, which is called before the confirmation. A confirmed shop is still returned while
 * it is registering again. Shops are removed when the app is uninstalled, provided that the app's manifest registers
 * the {@code deleted} lifecycle event.
 */
public interface ShopwareShopInfoService {
    /**
     * Gets information about a shop by its Shopware shop ID.
     *
     * @param app    the app for which the shop is registered
     * @param shopId the Shopware shop ID
     * @return the shop info, or empty if no shop with this ID has a confirmed registration for the app
     */
    Optional<ShopwareShopInfo> getShopInfoByShopId(@NonNull ShopwareApp app, @NonNull String shopId);

    /**
     * Gets information about a shop by its internal shop ID, e.g. the one passed to
     * {@link ShopwareApp#onEvent} or {@link ShopwareApp#onAction}.
     *
     * @param app            the app for which the shop is registered
     * @param internalShopId the ID which identifies the shop in this app-backend service instance
     * @return the shop info, or empty if no shop with this ID has a confirmed registration for the app, even if the ID
     * belongs to a shop of another app
     */
    Optional<ShopwareShopInfo> getShopInfoByInternalShopId(@NonNull ShopwareApp app, long internalShopId);
}
