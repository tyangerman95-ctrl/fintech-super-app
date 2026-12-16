package com.fintech.marketplace;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class OpenApiContractTest extends MarketplaceIntegrationTest {

    private static final JsonMapper SORTED = JsonMapper.builder()
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .enable(SerializationFeature.INDENT_OUTPUT)
            .build();

    @Value("${openapi.dir}")
    Path directory;

    @Test
    void publishesTheApiOfThisService() throws IOException {
        ObjectNode document = (ObjectNode) getJson(newUser(), "/v3/api-docs").body();
        document.remove("servers");
        document.remove("security");
        ((ObjectNode) document.get("components")).remove("securitySchemes");

        assertThat(document.get("components").get("schemas").has("Problem")).isTrue();
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("marketplace-service.json"), SORTED
                .writeValueAsString(SORTED.convertValue(document, Map.class)).replace("\r\n", "\n") + "\n");
    }
}
