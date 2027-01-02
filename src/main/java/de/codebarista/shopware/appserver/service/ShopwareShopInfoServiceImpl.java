package de.codebarista.shopware.appserver.service;

import de.codebarista.shopware.appserver.ShopwareApp;
import de.codebarista.shopware.appserver.ShopwareShopInfo;
import de.codebarista.shopware.appserver.ShopwareShopInfoService;
import de.codebarista.shopware.appserver.model.ShopwareShopEntity;
import de.codebarista.shopware.appserver.model.ShopwareShopEntityRepository;
import org.jspecify.annotations.NonNull;

import java.util.Optional;

/**
 * Default implementation of ShopwareShopInfoService for retrieving information about registered shops.
 * The information is read from the app server's database, no request is sent to the shop.
 * <p>
 * This service is automatically configured by {@link de.codebarista.shopware.appserver.config.AppServerServiceAutoConfiguration}.
 * Users can override it by defining their own {@code ShopwareShopInfoService} bean.
 */
public class ShopwareShopInfoServiceImpl implements ShopwareShopInfoService {

    private final ShopwareShopEntityRepository repository;

    public ShopwareShopInfoServiceImpl(ShopwareShopEntityRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<ShopwareShopInfo> getShopInfoByShopId(
            @NonNull ShopwareApp app,
            @NonNull String shopId) {
        return repository.findByAppKeyAndShopId(app.getAppKey(), shopId)
                .filter(ShopwareShopEntity::isRegistrationConfirmed)
                .map(this::toShopInfo);
    }

    @Override
    public Optional<ShopwareShopInfo> getShopInfoByInternalShopId(
            @NonNull ShopwareApp app,
            long internalShopId) {
        return repository.findById(internalShopId)
                .filter(s -> s.getAppKey().equals(app.getAppKey()))
                .filter(ShopwareShopEntity::isRegistrationConfirmed)
                .map(this::toShopInfo);
    }

    private ShopwareShopInfo toShopInfo(ShopwareShopEntity entity) {
        return new ShopwareShopInfo(
                entity.getShopId(),
                entity.getId(),
                entity.getShopHost(),
                entity.getAppVersion(),
                entity.getShopwareVersion());
    }
}
