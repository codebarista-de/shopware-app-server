package de.codebarista.shopware.appserver;

import org.jspecify.annotations.Nullable;

/**
 * The context an Admin API request is executed in: the language, the entity version and the currency.
 * Each one that is set is sent as a header ({@code sw-language-id}, {@code sw-version-id}, {@code sw-currency-id}).
 * @param languageId ID of the language translated fields are populated in, or {@code null} for the
 *                   shop's default. You can use TranslatedField from the Shopware Model project
 *                   (de.codebarista.shopware.model.extension.TranslatedField) to get the translated
 *                   property value.
 * @param versionId  ID of the entity version to read, or {@code null} for the live version.
 * @param currencyId ID of the currency, or {@code null} for the shop's default currency.
 */
public record AdminApiContext(@Nullable String languageId, @Nullable String versionId, @Nullable String currencyId) {
    public static AdminApiContext empty() {
        return new AdminApiContext(null, null, null);
    }

    public static AdminApiContext languageId(@Nullable String languageId) {
        return new AdminApiContext(languageId, null, null);
    }

    public static AdminApiContext versionId(@Nullable String versionId) {
        return new AdminApiContext(null, versionId, null);
    }

    public static AdminApiContext currencyId(@Nullable String currencyId) {
        return new AdminApiContext(null, null, currencyId);
    }

    public AdminApiContext withLanguageId(@Nullable String languageId) {
        return new AdminApiContext(languageId, versionId, currencyId);
    }

    public AdminApiContext withVersionId(@Nullable String versionId) {
        return new AdminApiContext(languageId, versionId, currencyId);
    }

    public AdminApiContext withCurrencyId(@Nullable String currencyId) {
        return new AdminApiContext(languageId, versionId, currencyId);
    }
}
