package de.codebarista.shopware.testutils;

import de.codebarista.shopware.appserver.AdminApi;
import de.codebarista.shopware.appserver.AdminApiContext;
import de.codebarista.shopware.appserver.ShopwareApp;
import de.codebarista.shopware.appserver.service.dto.search.SearchQuery;
import de.codebarista.shopware.appserver.service.dto.search.SearchResult;
import de.codebarista.shopware.appserver.service.dto.sync.SyncResult;
import org.jspecify.annotations.NonNull;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;

public class AdminApiStub implements AdminApi {
    private Object scriptResult;

    @Override
    public void pushSuccessMessage(ShopwareApp app, String shopId, String message) {

    }

    @Override
    public void pushInfoMessage(ShopwareApp app, String shopId, String message) {

    }

    @Override
    public void pushWarningMessage(ShopwareApp app, String shopId, String message) {

    }

    @Override
    public void pushErrorMessage(ShopwareApp app, String shopId, String message) {

    }

    @Override
    public void triggerFlowEvent(ShopwareApp app, String shopId, String eventName, Object payload,
                                 AdminApiContext context) {

    }

    @Override
    public <T> void postEntity(ShopwareApp app, String shopId, String entity, T requestDto) {
        throw new RuntimeException("Method 'postEntity' not implemented in stub");
    }

    @Override
    @NonNull
    public <T> List<T> search(ShopwareApp app, String shopId, String entityName, SearchQuery query,
            Class<? extends SearchResult<T>> responseType, AdminApiContext context) {
        return List.of();
    }

    @Override
    @NonNull
    public <T> List<T> search(ShopwareApp app, String shopId, String entityName, SearchQuery query,
            Class<? extends SearchResult<T>> responseType) {
        return List.of();
    }

    @Override
    @NonNull public <T> T script(ShopwareApp app, String shopId, String hookName, Object requestBody, Class<T> responseClass) {
        return responseClass.cast(scriptResult);
    }

    @Override
    @NonNull public SyncResult sync(ShopwareApp app, String shopId, Object requestBody) {
        throw new RuntimeException("Method 'sync' not implemented in stub");
    }

    @Override
    @NonNull public <T> T sync(ShopwareApp app, String shopId, Object requestBody, Class<T> responseClass) {
        throw new RuntimeException("Method 'sync' not implemented in stub");
    }

    @Override
    public UriComponentsBuilder getShopUrlBuilder(ShopwareApp app, String shopId) {
        throw new RuntimeException("Method 'getShopUrlBuilder' not implemented in stub");
    }

    public void setScriptResult(Object result) {
        scriptResult = result;
    }
}
