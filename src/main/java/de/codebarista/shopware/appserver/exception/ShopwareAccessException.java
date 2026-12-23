package de.codebarista.shopware.appserver.exception;

public class ShopwareAccessException extends ShopwareAppException {
    public ShopwareAccessException(String message) {
        super(message);
    }

    public ShopwareAccessException(String message, Throwable cause) {
        super(message, cause);
    }

    public static ShopwareAccessException create(String shopId, String shopUrl) {
        return new ShopwareAccessException("Could not get access token for shop " + shopId + " (" + shopUrl + ")");
    }

    public static ShopwareAccessException missingCredentials(String shopId) {
        return new ShopwareAccessException("No Admin API credentials for shop " + shopId
                + ". Rotate the app secret in Shopware or reinstall the app.");
    }

    public static ShopwareAccessException create(String shopId) {
        return new ShopwareAccessException("Could not get access token for shop " + shopId);
    }
}
