package de.codebarista.shopware.appserver.service;

import com.aventrix.jnanoid.jnanoid.NanoIdUtils;
import de.codebarista.shopware.appserver.ShopwareApp;
import de.codebarista.shopware.appserver.config.AppServerProperties;
import de.codebarista.shopware.appserver.exception.InvalidShopUrlException;
import de.codebarista.shopware.appserver.exception.NoSuchShopException;
import de.codebarista.shopware.appserver.model.ShopwareShopEntity;
import de.codebarista.shopware.appserver.model.ShopwareShopEntityRepository;
import de.codebarista.shopware.appserver.util.Strings;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Service for managing shop registrations and lifecycle.
 * <p>
 * This service is automatically configured by {@link de.codebarista.shopware.appserver.config.AppServerServiceAutoConfiguration}.
 * Users can override it by defining their own {@code ShopManagementService} bean.
 */
public class ShopManagementService {
    private static final Logger LOGGER = LoggerFactory.getLogger(ShopManagementService.class);

    public static final char[] SHOP_SECRET_ALPHABET =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray();

    private final ShopwareShopEntityRepository shopwareShopEntityRepository;
    private final AppServerProperties properties;

    public ShopManagementService(ShopwareShopEntityRepository shopwareShopEntityRepository,
                                 AppServerProperties properties) {
        this.shopwareShopEntityRepository = shopwareShopEntityRepository;
        this.properties = properties;
    }

    @NonNull public String registerShop(@NonNull ShopwareApp app, @NonNull String shopId, @NonNull String shopUrl,
                                        @Nullable String shopwareVersion, boolean reRegistrationVerifiedWithShopSignature) {
        String shopHost = inferShopHost(shopUrl);
        ShopwareShopEntity shop = getShopById(app, shopId).orElse(new ShopwareShopEntity(app.getAppKey(), shopId));
        if (Strings.isNotNullOrBlank(shopwareVersion)) {
            shop.updateShopwareVersion(shopwareVersion);
        }
        if (reRegistrationVerifiedWithShopSignature) {
            // Once a shop has been re-registered with a valid shop signature all future
            // re-registrations will also require a shop signature
            shop.setReRegistrationRequiresShopSignature(true);
        }

        String secret = generateShopSecret();
        shop.setPendingRegistration(secret, shopUrl);

        shop = shopwareShopEntityRepository.save(shop);
        if (shop.getShopSecret().isEmpty()) {
            app.onRegisterShop(shopHost, shopId, shop.getId());
        } else {
            app.onReRegisterShop(shopHost, shopId, shop.getId());
        }

        return secret;
    }

    /**
     * Stores the version of the app installed in the shop and the Shopware version of the shop.
     * A version that is null or blank is not changed.
     */
    public void updateVersions(@NonNull ShopwareApp app, @NonNull String shopId,
                               @Nullable String appVersion, @Nullable String shopwareVersion) {
        ShopwareShopEntity shop = getShopByIdOrThrow(app, shopId);
        updateVersions(shop, appVersion,shopwareVersion);
    }

    /**
     * Stores the version of the app installed in the shop and the Shopware version of the shop.
     * A version that is null or blank is not changed.
     */
    public void updateVersions(@NonNull ShopwareShopEntity shop,
                               @Nullable String appVersion, @Nullable String shopwareVersion) {
        if (Strings.isNotNullOrBlank(appVersion)) {
            shop.updateAppVersion(appVersion);
        }
        if (Strings.isNotNullOrBlank(shopwareVersion)) {
            shop.updateShopwareVersion(shopwareVersion);
        }
        shopwareShopEntityRepository.save(shop);
    }

    private String inferShopHost(String shopUrl) {
        try {
            String host = new URI(shopUrl).getHost();
            if (properties.isMapLocalhostIPToLocalhostDomainName() && "127.0.0.1".equals(host)) {
                LOGGER.info("Mapping 127.0.0.1 to localhost");
                host = "localhost";
            }
            LOGGER.debug("Get shop host for url '{}': {}", shopUrl, host);
            return host;
        } catch (URISyntaxException e) {
            throw new InvalidShopUrlException("Cannot infer host from shop url '" + shopUrl + "': " + e.getMessage());
        }
    }

    /**
     * Confirms a pending registration and stores the Admin API credentials.
     * <p>
     * If the secret key is blank, the stored secret key is kept as long as it belongs to the same API key.
     * Otherwise, the registration is confirmed without usable Admin API credentials.
     *
     * @return false if the shop is unknown, has no pending registration, the API key is blank or the shop host
     * does not match the pending registration
     */
    public boolean confirmShopRegistration(
            @NonNull ShopwareApp app, @NonNull String shopId, @NonNull String shopUrl, @Nullable String apiKey, @Nullable String secretKey) {
        String shopHost = inferShopHost(shopUrl);
        return shopwareShopEntityRepository.findByAppKeyAndShopId(app.getAppKey(), shopId)
                .map(shopEntity -> confirmRegistration(shopEntity, shopHost, apiKey, secretKey))
                .orElse(false);
    }

    private boolean confirmRegistration(ShopwareShopEntity shop, String confirmShopHost,
                                        @Nullable String apiKey, @Nullable String secretKey) {
        if (shop.getPendingShopUrl() == null) {
            LOGGER.atWarn()
                .setMessage("Shop confirmation received for shop {} ({}) without pending registration")
                .addArgument(shop.getShopId())
                .addArgument(shop.getShopHost())
                .log();
            return false;
        }

        if (apiKey == null || apiKey.isBlank()) {
            LOGGER.atWarn()
                .setMessage("Shop confirmation for shop {} ({}) rejected because the Admin API key is empty")
                .addArgument(shop.getShopId())
                .addArgument(confirmShopHost)
                .log();
            return false;
        }

        String expectedHost = inferShopHost(shop.getPendingShopUrl());
        if (!expectedHost.equals(confirmShopHost)) {
            LOGGER.atWarn()
                .setMessage("Shop confirmation for shop {} failed because expected host '{}' does not match actual host '{}'.")
                .addArgument(shop.getShopId())
                .addArgument(expectedHost)
                .addArgument(confirmShopHost)
                .log();
            return false;
        }

        // The shop may send a blank secret key when it registers the app during an app update, which can happen
        // in rare cases, where the app is installed but the shop has no shop secret stored for the app.
        // The confirmation must not be rejected in this case: Shopware would remove the app from the shop along
        // with all the app's user data. Instead, the stored secret key is kept if possible.
        String newSecretKey = null;
        if (Strings.isNotNullOrBlank(secretKey)) {
            newSecretKey = secretKey;
        } else if (apiKey.equals(shop.getShopAdminApiKey())) {
            newSecretKey = Strings.valueOrDefault(shop.getShopAdminApiSecretKey(), null);
        }
        shop.confirmPendingRegistrationAndAddShopApiSecrets(apiKey, newSecretKey);

        if (shop.getShopAdminApiSecretKey() == null) {
            LOGGER.atWarn()
                .setMessage("Shop {} ({}) was confirmed without an Admin API secret key. Admin API requests will fail " +
                        "until the shop admin rotates the shop secret or reinstalls the app.")
                .addArgument(shop.getShopId())
                .addArgument(confirmShopHost)
                .log();
        }
        shop.setShopHost(confirmShopHost);
        shopwareShopEntityRepository.save(shop);
        return true;
    }

    @NonNull public Optional<ShopwareShopEntity> getShopByUrl(@NonNull ShopwareApp app, @NonNull String shopUrl) {
        String shopHost = inferShopHost(shopUrl);
        LOGGER.debug("Get shop for {} by host '{}'", app, shopHost);
        var shops = shopwareShopEntityRepository.findByAppKeyAndShopHost(app.getAppKey(), shopHost);
        if (shops.isEmpty()) {
            return Optional.empty();
        } else if (shops.size() == 1) {
            return Optional.of(shops.get(0));
        } else {
            String candidates = shops.stream()
                    .map(shop -> shop.getShopId() + ": " + shop.getShopRequestUrl())
                    .collect(Collectors.joining("\n"));
            LOGGER.error("Cannot clearly identify shop for {} by shop host '{}' (URL: {})\nCandidates: {}",
                    app.getAppKey(), shopHost, shopUrl, candidates);
            return Optional.empty();
        }
    }

    @NonNull public Optional<ShopwareShopEntity> getShopById(@NonNull ShopwareApp app, @NonNull String shopId) {
        LOGGER.debug("Get shop for {} by id '{}'", app, shopId);
        return shopwareShopEntityRepository.findByAppKeyAndShopId(app.getAppKey(), shopId);
    }

    /**
     * @throws NoSuchShopException if no shop with the specified ID exists for this app
     */
    @NonNull public ShopwareShopEntity getShopByIdOrThrow(@NonNull ShopwareApp app, @NonNull String shopId) {
        LOGGER.debug("Get shop for {} by id '{}'", app, shopId);
        return shopwareShopEntityRepository.findByAppKeyAndShopId(app.getAppKey(), shopId)
                .orElseThrow(() -> NoSuchShopException.byId(app, shopId));
    }

    public void deleteShop(@NonNull ShopwareApp app, @NonNull String shopId, @NonNull String shopUrl) {
        String shopHost = inferShopHost(shopUrl);

        final var shop = shopwareShopEntityRepository.findByAppKeyAndShopId(app.getAppKey(), shopId).orElse(null);
        if (shop == null) {
            return;
        }

        app.onDeleteShop(shopHost, shopId, shop.getId());
        shopwareShopEntityRepository.delete(shop);

        LOGGER.info("Deleted shop {} ({}) for {}", shopId, shopHost, app);
    }

    String generateShopSecret() {
        return NanoIdUtils.randomNanoId(NanoIdUtils.DEFAULT_NUMBER_GENERATOR, SHOP_SECRET_ALPHABET, 64);
    }
}
