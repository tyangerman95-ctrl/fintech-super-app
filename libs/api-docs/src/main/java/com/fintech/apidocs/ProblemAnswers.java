package com.fintech.apidocs;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.SpecVersion;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.util.List;
import java.util.Set;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;

class ProblemAnswers implements GlobalOpenApiCustomizer {

    private static final String SCHEMA = "Problem";

    private final ApiErrorCodes codes;

    ProblemAnswers(ApiErrorCodes codes) {
        this.codes = codes;
    }

    @Override
    public void customise(OpenAPI openApi) {
        openApi.getComponents().addSchemas(SCHEMA, problem());
        openApi.getPaths().values().stream()
                .flatMap(path -> path.readOperations().stream())
                .forEach(operation -> operation.getResponses().addApiResponse("default", answer()));
    }

    private Schema<?> problem() {
        Schema<Object> schema = schema("object");
        schema.addProperty("title", schema("string"));
        schema.addProperty("status", schema("integer").format("int32"));
        schema.addProperty("detail", schema("string"));
        schema.addProperty("instance", schema("string"));
        if (!codes.values().isEmpty()) {
            Schema<Object> code = schema("string");
            code.setEnum(List.copyOf(codes.values()));
            schema.addProperty("code", code);
        }
        schema.setRequired(List.of("status"));
        return schema;
    }

    private static ApiResponse answer() {
        return new ApiResponse()
                .description("Error")
                .content(new Content().addMediaType("application/problem+json",
                        new MediaType().schema(new Schema<>(SpecVersion.V31).$ref("#/components/schemas/" + SCHEMA))));
    }

    private static Schema<Object> schema(String type) {
        Schema<Object> schema = new Schema<>(SpecVersion.V31);
        schema.setTypes(Set.of(type));
        return schema;
    }
}
