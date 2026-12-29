package de.codebarista.shopware.appserver;

import de.codebarista.shopware.appserver.api.dto.event.ShopwareEventDataDto;
import de.codebarista.shopware.appserver.api.dto.event.ShopwareEventDto;
import de.codebarista.shopware.appserver.api.dto.event.ShopwareEventSourceDto;
import de.codebarista.shopware.appserver.model.ShopwareShopEntity;
import de.codebarista.shopware.appserver.model.ShopwareShopEntityRepository;
import de.codebarista.shopware.testutils.TestAppA;
import de.codebarista.shopware.testutils.TestHelper;
import de.codebarista.shopware.testutils.WebServerTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@WebServerTest
public class LifecycleEventApiTest {
    private static final String HOST_HEADER_VALUE = TestAppA.APP_KEY + ".app-backend.de";
    private static final String URL_DELETED = "/shopware/api/v1/lifecycle/deleted";
    private static final String URL_LIFECYCLE = "/shopware/api/v1/lifecycle/";
    // shop ID, host, secret and internal ID of insert_testshop_for_testapp_a.sql
    private static final String SHOP_ID = "test1234";
    private static final String SHOP_HOST = "myshopurl.test";
    private static final String SHOP_SECRET = "qwertzuiopasdfghjklyxcvbnm0123456789";
    private static final long INTERNAL_SHOP_ID = 1234L;
    @Autowired
    private WebTestClient webTestClient;
    @Autowired
    private ShopwareShopEntityRepository shopwareShopEntityRepository;
    @MockitoSpyBean
    private TestAppA testAppA;

    @Test
    @Sql("/insert_testshop_for_testapp_a.sql")
    public void successfullyDeleteShop() {
        webTestClient.post()
                .uri(URL_DELETED)
                .header(HttpHeaders.HOST, HOST_HEADER_VALUE)
                .header("shopware-shop-signature",
                        "ca02cd7c8eff3ec0502239b05c089fd5510a593dfabdc7106caf03d7f3a2cbd2")
                .contentType(MediaType.APPLICATION_JSON)
                // use hardcoded JSON value to prevent test failures after dependency upgrades due to changes in the property serialization order
                .bodyValue("{\"timestamp\":\"1702212669\",\"data\":{\"payload\":[],\"event\":\"app.deleted\"},\"source\":{\"appVersion\":\"0.0.1\",\"shopId\":\"test1234\",\"eventId\":\"e4ent1d\",\"url\":\"http://myshopurl.test\"}}")
                .exchange()
                .expectStatus()
                .is2xxSuccessful();

        assertThat(shopwareShopEntityRepository.findAll()).isEmpty();
    }

    @Test
    @Sql("/insert_testshop_for_testapp_a.sql")
    public void shopDeletionFailsWithInvalidSignature() {
        String shopId = "test1234";
        String shopUrl = "http://myshopurl.test";
        String shopHost = "myshopurl.test";
        var deletedEventDto = buildDeletedEventDto(shopUrl, shopId);

        String signature = "invalid-shop-signature";
        webTestClient.post()
                .uri(URL_DELETED)
                .header(HttpHeaders.HOST, HOST_HEADER_VALUE)
                .header("shopware-shop-signature", signature)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(deletedEventDto)
                .exchange()
                .expectStatus()
                .is4xxClientError();

        var shop = checkAndReturnShopEntity(shopId, shopHost);
        assertThat(shop).isNotNull();
    }

    @Test
    @Sql("/insert_testshop_for_testapp_a.sql")
    public void activatedCallsOnAppActivated() {
        postLifecycleEvent("activated", SHOP_ID, SHOP_SECRET)
                .expectStatus().isNoContent();

        verify(testAppA).onAppActivated(SHOP_HOST, SHOP_ID, INTERNAL_SHOP_ID);
    }

    @Test
    @Sql("/insert_testshop_for_testapp_a.sql")
    public void deactivatedCallsOnAppDeactivated() {
        postLifecycleEvent("deactivated", SHOP_ID, SHOP_SECRET)
                .expectStatus().isNoContent();

        verify(testAppA).onAppDeactivated(SHOP_HOST, SHOP_ID, INTERNAL_SHOP_ID);
    }

    @Test
    @Sql("/insert_testshop_for_testapp_a.sql")
    public void updatedCallsOnAppUpdatedWithNewAppVersion() {
        postLifecycleEvent("updated", SHOP_ID, SHOP_SECRET)
                .expectStatus().isNoContent();

        verify(testAppA).onAppUpdated(SHOP_HOST, SHOP_ID, INTERNAL_SHOP_ID, "0.0.2");
    }

    @Test
    @Sql("/insert_testshop_for_testapp_a.sql")
    public void deletedCallsOnDeleteShop() {
        postLifecycleEvent("deleted", SHOP_ID, SHOP_SECRET)
                .expectStatus().isNoContent();

        verify(testAppA).onDeleteShop(SHOP_HOST, SHOP_ID, INTERNAL_SHOP_ID);
        assertThat(shopwareShopEntityRepository.findAll()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"activated", "deactivated", "updated", "deleted"})
    @Sql("/insert_testshop_for_testapp_a.sql")
    public void lifecycleEventForUnknownShopIsUnauthorized(String lifecycleEvent) {
        postLifecycleEvent(lifecycleEvent, "unknown-shop", SHOP_SECRET)
                .expectStatus().isUnauthorized();

        verify(testAppA, never()).onAppActivated(anyString(), anyString(), anyLong());
        verify(testAppA, never()).onAppDeactivated(anyString(), anyString(), anyLong());
        verify(testAppA, never()).onAppUpdated(anyString(), anyString(), anyLong(), anyString());
        verify(testAppA, never()).onDeleteShop(anyString(), anyString(), anyLong());
        assertThat(shopwareShopEntityRepository.findAll()).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"activated", "deactivated", "updated"})
    @Sql("/insert_testshop_for_testapp_a.sql")
    public void lifecycleEventWithInvalidSignatureIsUnauthorized(String lifecycleEvent) {
        postLifecycleEvent(lifecycleEvent, SHOP_ID, "wrong-secret")
                .expectStatus().isUnauthorized();

        verify(testAppA, never()).onAppActivated(anyString(), anyString(), anyLong());
        verify(testAppA, never()).onAppDeactivated(anyString(), anyString(), anyLong());
        verify(testAppA, never()).onAppUpdated(anyString(), anyString(), anyLong(), anyString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"activated", "updated"})
    @Sql("/insert_testshop_for_testapp_a.sql")
    public void storesAppAndShopwareVersion(String lifecycleEvent) {
        var before = checkAndReturnShopEntity(SHOP_ID, SHOP_HOST);

        postLifecycleEvent(lifecycleEvent, SHOP_ID, SHOP_SECRET, "6.7.5.1")
                .expectStatus().isNoContent();

        var shop = checkAndReturnShopEntity(SHOP_ID, SHOP_HOST);
        assertThat(shop.getAppVersion()).isEqualTo("0.0.2");
        assertThat(shop.getAppVersionLastUpdatedAt()).isAfter(before.getAppVersionLastUpdatedAt());
        assertThat(shop.getShopwareVersion()).isEqualTo("6.7.5.1");
        assertThat(shop.getShopwareVersionLastUpdatedAt()).isAfter(before.getShopwareVersionLastUpdatedAt());
    }

    @ParameterizedTest
    @ValueSource(strings = {"activated", "updated"})
    @Sql("/insert_testshop_for_testapp_a.sql")
    public void keepsShopwareVersionIfHeaderIsMissing(String lifecycleEvent) {
        var before = checkAndReturnShopEntity(SHOP_ID, SHOP_HOST);

        postLifecycleEvent(lifecycleEvent, SHOP_ID, SHOP_SECRET)
                .expectStatus().isNoContent();

        var shop = checkAndReturnShopEntity(SHOP_ID, SHOP_HOST);
        assertThat(shop.getAppVersion()).isEqualTo("0.0.2");
        assertThat(shop.getShopwareVersion()).isEqualTo("6.X.X.X");
        assertThat(shop.getShopwareVersionLastUpdatedAt()).isEqualTo(before.getShopwareVersionLastUpdatedAt());
    }

    @Test
    @Sql("/insert_testshop_for_testapp_a.sql")
    public void storesVersionsBeforeCallingOnAppUpdated() {
        var versions = new ArrayList<String>();
        doAnswer(invocation -> {
            var shop = checkAndReturnShopEntity(SHOP_ID, SHOP_HOST);
            versions.add(shop.getAppVersion());
            versions.add(shop.getShopwareVersion());
            return null;
        }).when(testAppA).onAppUpdated(anyString(), anyString(), anyLong(), anyString());

        postLifecycleEvent("updated", SHOP_ID, SHOP_SECRET, "6.7.5.1")
                .expectStatus().isNoContent();

        assertThat(versions).containsExactly("0.0.2", "6.7.5.1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"activated", "updated"})
    @Sql("/insert_testshop_for_testapp_a.sql")
    public void doesNotStoreVersionsIfSignatureIsInvalid(String lifecycleEvent) {
        postLifecycleEvent(lifecycleEvent, SHOP_ID, "wrong-secret", "6.7.5.1")
                .expectStatus().isUnauthorized();

        var shop = checkAndReturnShopEntity(SHOP_ID, SHOP_HOST);
        assertThat(shop.getAppVersion()).isEqualTo("0.0.1");
        assertThat(shop.getShopwareVersion()).isEqualTo("6.X.X.X");
    }

    private WebTestClient.ResponseSpec postLifecycleEvent(String lifecycleEvent, String shopId, String shopSecret) {
        return postLifecycleEvent(lifecycleEvent, shopId, shopSecret, null);
    }

    private WebTestClient.ResponseSpec postLifecycleEvent(String lifecycleEvent, String shopId, String shopSecret,
                                                          String shopwareVersion) {
        // use hardcoded JSON value to prevent test failures after dependency upgrades due to changes in the property serialization order
        String body = String.format(
                "{\"timestamp\":\"1702212669\",\"data\":{\"payload\":[],\"event\":\"app.%s\"},\"source\":{\"appVersion\":\"0.0.2\",\"shopId\":\"%s\",\"eventId\":\"e4ent1d\",\"url\":\"http://myshopurl.test\"}}",
                lifecycleEvent, shopId);
        byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);
        return webTestClient.post()
                .uri(URL_LIFECYCLE + lifecycleEvent)
                .header(HttpHeaders.HOST, HOST_HEADER_VALUE)
                .header("shopware-shop-signature", TestHelper.hmac256(bodyBytes, shopSecret))
                .headers(headers -> {
                    if (shopwareVersion != null) {
                        headers.set("sw-version", shopwareVersion);
                    }
                })
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(bodyBytes)
                .exchange();
    }

    private ShopwareEventDto buildDeletedEventDto(String shopUrl, String shopId) {
        String appVersion = "0.0.1";
        String eventId = "e4ent1d";
        var source = new ShopwareEventSourceDto(shopUrl, appVersion, shopId, eventId);
        var data = new ShopwareEventDataDto(Collections.emptyList(), "app.deleted");
        String timestamp = "1702212669";
        return new ShopwareEventDto(timestamp, data, source);
    }

    private ShopwareShopEntity checkAndReturnShopEntity(String shopId, String shopHost) {
        var shops = shopwareShopEntityRepository.findAll();
        assertThat(shops.size()).isEqualTo(1);
        var shop = shops.get(0);
        assertThat(shop.getAppKey()).isEqualTo(TestAppA.APP_KEY);
        assertThat(shop.getShopId()).isEqualTo(shopId);
        assertThat(shop.getShopHost()).isEqualTo(shopHost);
        return shop;
    }
}
