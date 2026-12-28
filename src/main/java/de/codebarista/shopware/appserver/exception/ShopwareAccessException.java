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
                + ". The app has to be reinstalled in the shop, or its secret rotated with"
                + " bin/console app:secret:rotate (available since Shopware 6.6.10.15 and 6.7.8.1).");
    }

    public static ShopwareAccessException create(String shopId) {
        return new ShopwareAccessException("Could not get access token for shop " + shopId);
    }
}
