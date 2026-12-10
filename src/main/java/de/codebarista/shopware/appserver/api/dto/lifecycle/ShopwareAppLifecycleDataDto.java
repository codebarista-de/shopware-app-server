package de.codebarista.shopware.appserver.api.dto.lifecycle;

import tools.jackson.databind.JsonNode;

public record ShopwareAppLifecycleDataDto(String event, JsonNode payload) {
}
