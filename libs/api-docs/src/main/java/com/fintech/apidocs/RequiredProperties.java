package com.fintech.apidocs;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Schema;
import java.util.List;
import java.util.Map;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;

class RequiredProperties implements GlobalOpenApiCustomizer {

    private static final String REQUEST_SUFFIX = "Request";

    @Override
    public void customise(OpenAPI openApi) {
        openApi.getComponents().getSchemas().forEach(RequiredProperties::requireProperties);
    }

    private static void requireProperties(String name, Schema<?> schema) {
        Map<String, Schema> properties = schema.getProperties();
        if (properties == null) {
            return;
        }
        boolean request = name.endsWith(REQUEST_SUFFIX);
        List<String> required = properties.entrySet().stream()
                .filter(property -> !request || !nullable(property.getValue()))
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
        schema.setRequired(required);
    }

    private static boolean nullable(Schema<?> schema) {
        return schema.getTypes() != null && schema.getTypes().contains("null");
    }
}
