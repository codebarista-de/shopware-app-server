package de.codebarista.shopware.appserver;

import org.jspecify.annotations.NonNull;

import java.util.Optional;

public interface ShopwareShopInfoService {
    /**
     * TODO
     * @param app
     * @param shopId
     * @return
     */
    Optional<ShopwareShopInfo> getShopInfoByShopId(@NonNull ShopwareApp app, @NonNull String shopId);

    /**
     * TODO
     * @param app
     * @param internalShopId
     * @return
     */
    Optional<ShopwareShopInfo> getShopInfoByInternalShopId(@NonNull ShopwareApp app, @NonNull Long internalShopId);
}
