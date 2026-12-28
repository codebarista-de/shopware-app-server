package de.codebarista.shopware.appserver.controller;

import de.codebarista.shopware.appserver.ShopwareApp;
import de.codebarista.shopware.appserver.api.ApiConstants;
import de.codebarista.shopware.appserver.api.dto.lifecycle.ShopwareAppLifecycleEventDto;
import de.codebarista.shopware.appserver.service.AppLookupService;
import de.codebarista.shopware.appserver.service.ShopManagementService;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Receives the app lifecycle webhooks ({@code app.activated}, {@code app.deactivated}, {@code app.updated},
 * {@code app.deleted}) and passes them to the {@link ShopwareApp}.
 * <p>
 * Shopware sends lifecycle webhooks synchronously but ignores the response status.
 */
@RestController
@RequestMapping("/shopware/api/v1/lifecycle")
public class LifecycleEventController {
    private static final Logger LOGGER = LoggerFactory.getLogger(LifecycleEventController.class);
    private final ShopManagementService shopManagementService;
    private final AppLookupService appLookupService;

    public LifecycleEventController(ShopManagementService shopManagementService, AppLookupService appLookupService) {
        this.shopManagementService = shopManagementService;
        this.appLookupService = appLookupService;
    }

    @PostMapping("/updated")
    ResponseEntity<Void> lifecycleUpdated(
            @RequestHeader(HttpHeaders.HOST) String host,
            @Nullable @RequestHeader(value = ApiConstants.SHOPWARE_VERSION_HEADER, required = false) String shopwareVersion,
            @RequestBody ShopwareAppLifecycleEventDto eventDto) {
        var app = appLookupService.getAppForHost(host);
        var source = eventDto.source();
        var shop = shopManagementService.getShopByIdOrThrow(app, source.shopId());
        shopManagementService.updateVersions(shop, source.appVersion(), shopwareVersion);
        // the event is triggered by the updated app, it sends us the new version
        LOGGER.info("App {} updated to version {}. URL: {}, ID: {}",
                app, source.appVersion(), source.shopUrl(), source.shopId());
        app.onAppUpdated(shop.getShopHost(), shop.getShopId(), shop.getId(), source.appVersion());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/deleted")
    ResponseEntity<Void> lifecycleDeleted(
            @RequestHeader(HttpHeaders.HOST) String host,
            @RequestBody ShopwareAppLifecycleEventDto eventDto) {
        var app = appLookupService.getAppForHost(host);
        var source = eventDto.source();
        shopManagementService.deleteShop(app, source.shopId(), source.shopUrl());
        LOGGER.info("App {} deleted. URL: {}, ID: {}", app, source.shopUrl(), source.shopId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/activated")
    ResponseEntity<Void> lifecycleActivated(
            @RequestHeader(HttpHeaders.HOST) String host,
            @Nullable @RequestHeader(value = ApiConstants.SHOPWARE_VERSION_HEADER, required = false) String shopwareVersion,
            @RequestBody ShopwareAppLifecycleEventDto eventDto) {
        var app = appLookupService.getAppForHost(host);
        var source = eventDto.source();
        var shop = shopManagementService.getShopByIdOrThrow(app, source.shopId());
        shopManagementService.updateVersions(shop, source.appVersion(), shopwareVersion);
        LOGGER.info("App {} activated. URL: {}, ID: {}", app, source.shopUrl(), source.shopId());
        app.onAppActivated(shop.getShopHost(), shop.getShopId(), shop.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/deactivated")
    ResponseEntity<Void> lifecycleDeactivated(
            @RequestHeader(HttpHeaders.HOST) String host,
            @RequestBody ShopwareAppLifecycleEventDto eventDto) {
        var app = appLookupService.getAppForHost(host);
        var source = eventDto.source();
        var shop = shopManagementService.getShopByIdOrThrow(app, source.shopId());
        LOGGER.info("App {} deactivated. URL: {}, ID: {}", app, source.shopUrl(), source.shopId());
        app.onAppDeactivated(shop.getShopHost(), shop.getShopId(), shop.getId());
        return ResponseEntity.noContent().build();
    }
}
