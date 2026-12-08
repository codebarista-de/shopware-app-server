package de.codebarista.shopware.appserver;

import jakarta.annotation.Nullable;
import org.springframework.http.HttpHeaders;

/**
 * The context an Admin API request is executed in: the language and the entity version.
 * @param languageId ID of the language translated fields are populated in, or {@code null} for the
 *                   shop's default. You can use TranslatedField from the Shopware Model project
 *                   (de.codebarista.shopware.model.extension.TranslatedField) to get the translated
 *                   property value.
 * @param versionId  ID of the entity version to read, or {@code null} for the live version.
 */
public record AdminApiContext(@Nullable String languageId, @Nullable String versionId) {
    public static final AdminApiContext DEFAULT = new AdminApiContext(null, null);

    public static AdminApiContext language(@Nullable String languageId) {
        return new AdminApiContext(languageId, null);
    }

    public static AdminApiContext version(@Nullable String versionId) {
        return new AdminApiContext(null, versionId);
    }

    public AdminApiContext withLanguage(@Nullable String languageId) {
        return new AdminApiContext(languageId, versionId);
    }

    public AdminApiContext withVersion(@Nullable String versionId) {
        return new AdminApiContext(languageId, versionId);
    }
}
