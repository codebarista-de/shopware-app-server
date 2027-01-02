package de.codebarista.shopware.appserver;

import de.codebarista.shopware.appserver.model.ShopwareShopEntity;
import de.codebarista.shopware.appserver.model.ShopwareShopEntityRepository;
import de.codebarista.shopware.testutils.TestAppA;
import de.codebarista.shopware.testutils.TestAppB;
import de.codebarista.shopware.testutils.WebServerTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

@WebServerTest
public class ShopwareShopInfoServiceTest {
    private static final String SHOP_ID = "test1234";
    private static final String SHOP_HOST = "myshopurl.test";
    private static final String APP_VERSION = "0.0.1";
    private static final String SHOPWARE_VERSION = "6.7.5.1";

    @Autowired
    private ShopwareShopInfoService shopInfoService;
    @Autowired
    private ShopwareShopEntityRepository repository;
    @Autowired
    private TestAppA testAppA;
    @Autowired
    private TestAppB testAppB;

    @Test
    public void getsShopInfoByShopId() {
        long internalShopId = saveConfirmedShopWithVersions();

        var shopInfo = shopInfoService.getShopInfoByShopId(testAppA, SHOP_ID);

        assertThat(shopInfo).hasValueSatisfying(info -> assertShopInfo(info, internalShopId));
    }

    @Test
    public void getsShopInfoByInternalShopId() {
        long internalShopId = saveConfirmedShopWithVersions();

        var shopInfo = shopInfoService.getShopInfoByInternalShopId(testAppA, internalShopId);

        assertThat(shopInfo).hasValueSatisfying(info -> assertShopInfo(info, internalShopId));
    }

    @Test
    public void versionsAreEmptyIfUnknown() {
        repository.save(confirmedShop(TestAppA.APP_KEY, SHOP_HOST));

        var shopInfo = shopInfoService.getShopInfoByShopId(testAppA, SHOP_ID);

        assertThat(shopInfo).hasValueSatisfying(info -> {
            assertThat(info.getAppVersion()).isEmpty();
            assertThat(info.getShopwareVersion()).isEmpty();
        });
    }

    @Test
    public void unknownShopIsNotReturned() {
        long internalShopId = saveConfirmedShopWithVersions();

        assertThat(shopInfoService.getShopInfoByShopId(testAppA, "unknown-shop")).isEmpty();
        assertThat(shopInfoService.getShopInfoByInternalShopId(testAppA, internalShopId + 1)).isEmpty();
    }

    @Test
    public void shopOfOtherAppIsNotReturned() {
        long internalShopId = saveConfirmedShopWithVersions();

        assertThat(shopInfoService.getShopInfoByShopId(testAppB, SHOP_ID)).isEmpty();
        assertThat(shopInfoService.getShopInfoByInternalShopId(testAppB, internalShopId)).isEmpty();
    }

    @Test
    public void getsShopInfoOfGivenAppIfShopHasRegisteredMultipleApps() {
        long idForAppA = repository.save(confirmedShop(TestAppA.APP_KEY, "a.test")).getId();
        long idForAppB = repository.save(confirmedShop(TestAppB.APP_KEY, "b.test")).getId();

        assertThat(shopInfoService.getShopInfoByShopId(testAppA, SHOP_ID)).hasValueSatisfying(info -> {
            assertThat(info.getInternalShopId()).isEqualTo(idForAppA);
            assertThat(info.getShopHost()).isEqualTo("a.test");
        });
        assertThat(shopInfoService.getShopInfoByShopId(testAppB, SHOP_ID)).hasValueSatisfying(info -> {
            assertThat(info.getInternalShopId()).isEqualTo(idForAppB);
            assertThat(info.getShopHost()).isEqualTo("b.test");
        });
    }

    @Test
    public void unconfirmedShopIsNotReturned() {
        var shop = new ShopwareShopEntity(TestAppA.APP_KEY, SHOP_ID);
        shop.setPendingRegistration("secret", "https://" + SHOP_HOST);
        long internalShopId = repository.save(shop).getId();

        assertThat(shopInfoService.getShopInfoByShopId(testAppA, SHOP_ID)).isEmpty();
        assertThat(shopInfoService.getShopInfoByInternalShopId(testAppA, internalShopId)).isEmpty();
    }

    @Test
    public void confirmedShopWithPendingReRegistrationIsReturned() {
        var shop = confirmedShop(TestAppA.APP_KEY, SHOP_HOST);
        shop.setPendingRegistration("new-secret", "https://new-host.test");
        long internalShopId = repository.save(shop).getId();

        assertThat(shopInfoService.getShopInfoByShopId(testAppA, SHOP_ID))
                .hasValueSatisfying(info -> assertThat(info.getShopHost()).isEqualTo(SHOP_HOST));
        assertThat(shopInfoService.getShopInfoByInternalShopId(testAppA, internalShopId))
                .hasValueSatisfying(info -> assertThat(info.getShopHost()).isEqualTo(SHOP_HOST));
    }

    private long saveConfirmedShopWithVersions() {
        var shop = confirmedShop(TestAppA.APP_KEY, SHOP_HOST);
        shop.updateAppVersion(APP_VERSION);
        shop.updateShopwareVersion(SHOPWARE_VERSION);
        return repository.save(shop).getId();
    }

    private ShopwareShopEntity confirmedShop(String appKey, String shopHost) {
        var shop = new ShopwareShopEntity(appKey, SHOP_ID);
        shop.setPendingRegistration("secret", "https://" + shopHost);
        shop.confirmPendingRegistrationAndAddShopApiSecrets("api-key", "api-secret-key");
        shop.setShopHost(shopHost);
        return shop;
    }

    private void assertShopInfo(ShopwareShopInfo info, long internalShopId) {
        assertThat(info.getShopId()).isEqualTo(SHOP_ID);
        assertThat(info.getInternalShopId()).isEqualTo(internalShopId);
        assertThat(info.getShopHost()).isEqualTo(SHOP_HOST);
        assertThat(info.getAppVersion()).hasValue(APP_VERSION);
        assertThat(info.getShopwareVersion()).hasValue(SHOPWARE_VERSION);
    }
}
