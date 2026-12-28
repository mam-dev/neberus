package net.oneandone.neberus.test.springwebmvc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.BeforeClass;
import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

public class OpenApiConformanceTest {

    private static final Set<String> HTTP_METHODS = Set.of("get", "put", "post", "delete", "options", "head", "patch", "trace");
    private static JsonNode document;

    @BeforeClass
    public static void readDocument() throws Exception {
        document = new ObjectMapper().readTree(new File("../neberus-test-spring-webmvc/target/apidocs/openApi.json"));
    }

    @Test
    public void documentUsesLatestOpenApiVersionAndHasValidOperations() {
        assertThat(document.get("openapi").asText()).isEqualTo("3.2.0");
        assertThat(document.get("info").hasNonNull("title")).isTrue();
        assertThat(document.get("info").hasNonNull("version")).isTrue();
        assertThat(document.get("paths").size()).isPositive();
        assertNoSerializerProperties(document);
        assertSchemaReferencesResolve(document);
        assertSchemaTypeShapes(document);

        Set<String> operationIds = new HashSet<>();
        Iterator<JsonNode> pathItems = document.get("paths").elements();
        Iterator<String> pathNames = document.get("paths").fieldNames();

        while (pathItems.hasNext()) {
            JsonNode pathItem = pathItems.next();
            String path = pathNames.next();

            pathItem.fields().forEachRemaining(operationEntry -> {
                if (!HTTP_METHODS.contains(operationEntry.getKey())) {
                    return;
                }

                JsonNode operation = operationEntry.getValue();
                String operationId = operation.get("operationId").asText();
                assertThat(operationIds.add(operationId)).as("unique operationId %s", operationId).isTrue();
                assertThat(operation.get("responses").size()).isPositive();
                assertSecurityRequirementsAreValid(operation.get("security"));
                JsonNode operationParameters = operation.get("parameters");
                if (operationParameters != null) {
                    for (JsonNode parameter : operationParameters) {
                        if (parameter.get("in").asText().equals("path")) {
                            assertThat(path).contains("{" + parameter.get("name").asText() + "}");
                        }
                    }
                }
                operation.get("responses").fields().forEachRemaining(responseEntry -> {
                    JsonNode response = responseEntry.getValue();
                    assertThat(response.hasNonNull("description")).as("response description").isTrue();
                    if (response.has("headers")) {
                        response.get("headers").fields().forEachRemaining(header ->
                                assertThat(header.getValue().has("schema")).as("schema for response header %s", header.getKey()).isTrue());
                    }
                });

                Matcher pathParameters = Pattern.compile("\\{([^}]+)}").matcher(path);
                while (pathParameters.find()) {
                    String pathParameter = pathParameters.group(1);
                    boolean found = false;
                    JsonNode parameters = operation.get("parameters");
                    if (parameters != null) {
                        for (JsonNode parameter : parameters) {
                            if (parameter.get("name").asText().equals(pathParameter)) {
                                assertThat(parameter.get("in").asText()).isEqualTo("path");
                                assertThat(parameter.get("required").asBoolean()).isTrue();
                                found = true;
                            }
                        }
                    }
                    assertThat(found).as("required path parameter %s", pathParameter).isTrue();
                }
            });
        }
    }

    @Test
    public void displayOrderIsMappedFromResourcesMethodsAndDocumentationInterfaces() throws Exception {
        JsonNode metadata = document.get("x-resources-metadata");
        assertThat(metadata.get("RestService").get("x-order").asInt()).isEqualTo(2);
        assertThat(metadata.get("RestServiceWithInterfaceDoc").get("x-order").asInt()).isEqualTo(-1);

        JsonNode frontend = new ObjectMapper().readTree(Files.readString(
                Path.of("../neberus-test-spring-webmvc/target/apidocs/openApi.js"))
                .replaceFirst("^var openApiJsonString = `", "").replaceFirst("`;\\s*$", "")
                .replace("\\`", "`").replace("\\\\", "\\"));
        assertThat(frontend.get("extensions").get("x-resources-metadata")
                .get("RestService").get("x-order").asInt()).isEqualTo(2);

        Set<String> orderedSummaries = new HashSet<>();
        for (JsonNode path : document.get("paths")) {
            for (JsonNode operation : path) {
                String summary = operation.path("summary").asText();
                Integer expected = switch (summary) {
                    case "This is an awesome method" -> 0;
                    case "This is another awesome method" -> -2;
                    case "PUT method with interface doc" -> 10;
                    default -> null;
                };
                if (expected != null) {
                    orderedSummaries.add(summary);
                    assertThat(operation.get("x-order").isIntegralNumber()).isTrue();
                    assertThat(operation.get("x-order").asInt()).isEqualTo(expected);
                } else {
                    assertThat(operation.has("x-order")).as("no synthetic order for %s", summary).isFalse();
                }
            }
        }
        assertThat(orderedSummaries).containsExactlyInAnyOrder(
                "This is an awesome method", "This is another awesome method", "PUT method with interface doc");
    }

    @Test
    public void securitySchemesAndCookiesRemainUsable() {
        JsonNode schemes = document.get("components").get("securitySchemes");
        assertThat(schemes.get("BasicAuth").get("type").asText()).isEqualTo("http");
        assertThat(schemes.get("BasicAuth").get("scheme").asText()).isEqualTo("Basic");
        assertThat(schemes.get("BasicAuth").has("name")).isFalse();
        assertThat(schemes.get("BearerAuth").get("scheme").asText()).isEqualTo("Bearer");
        assertThat(schemes.get("ApiKeyAuth").get("in").asText()).isEqualTo("header");
        assertThat(schemes.get("ApiKeyAuth").get("name").asText()).isEqualTo("API-KEY");
        assertThat(schemes.get("OAuth2").get("flows").get("clientCredentials").get("tokenUrl").asText())
                .isEqualTo("https://auth.invalid/token");
        assertThat(schemes.get("OpenID").get("openIdConnectUrl").asText()).isEqualTo("https://custom.invalid");
        assertThat(schemes.get("Roles").get("type").asText()).isEqualTo("http");
        assertThat(schemes.get("BasicAuth").has("extensions")).isFalse();
        assertThat(schemes.get("BasicAuth").has("x-title")).isTrue();
        schemes.fieldNames().forEachRemaining(name -> assertThat(name).matches("[A-Za-z0-9._-]+"));
        document.get("components").get("schemas").fieldNames()
                .forEachRemaining(name -> assertThat(name).matches("[A-Za-z0-9._-]+"));

        JsonNode security = findOperationWithRoleSecurity().get("security").get(0);
        assertThat(security.get("Roles").size()).isZero();
        assertThat(security.get("x-roles").get(0).asText()).isEqualTo("ROLE_1");

        JsonNode cookies = document.findValue("Set-Cookie");
        assertThat(cookies.get("schema").get("type").asText()).isEqualTo("array");
        assertThat(cookies.get("schema").get("items").get("type").asText()).isEqualTo("string");
        assertThat(cookies.get("x-cookies").size()).isPositive();
        assertThat(cookies.get("x-cookies").get(0).get("required").asBoolean()).isTrue();
        assertThat(cookies.get("x-cookies").get(0).has("x-cookie-options")).isTrue();

        String frontendDocument;
        try {
            frontendDocument = Files.readString(Path.of("../neberus-test-spring-webmvc/target/apidocs/openApi.js"));
        } catch (Exception e) {
            throw new AssertionError("Could not read generated frontend OpenAPI data.", e);
        }
        assertThat(frontendDocument).contains("\"x-cookie-options\"");
        assertThat(frontendDocument).contains("\"extensions\":{\"x-cookies\"");
        assertThat(frontendDocument).contains("\"extensions\":{\"x-java-type\"");
        assertThat(frontendDocument).doesNotContain("\"extensions\":{\"x-roles\"");
    }

    @Test
    public void javaTypesMapToMatchingOpenApiTypes() {
        JsonNode schemas = document.get("components").get("schemas");
        JsonNode dto = schemas.get("request-net.oneandone.neberus.test.request.SomeFieldDto");

        assertThat(dto.get("type").asText()).isEqualTo("object");
        assertThat(dto.get("properties").get("intField").get("type").asText()).isEqualTo("integer");
        assertThat(dto.get("properties").get("floatField").get("type").asText()).isEqualTo("number");
        assertThat(dto.get("properties").get("doubleField").get("type").asText()).isEqualTo("number");
        assertThat(dto.get("properties").get("booleanWrapperField").get("type").asText()).isEqualTo("boolean");
        assertThat(dto.get("properties").get("integerWrapperField").get("type").asText()).isEqualTo("integer");
        assertThat(dto.get("properties").get("longWrapperField").get("type").asText()).isEqualTo("integer");
        assertThat(dto.get("properties").get("bigDecimalField").get("type").asText()).isEqualTo("number");
        assertThat(dto.get("properties").get("bigIntegerField").get("type").asText()).isEqualTo("integer");
        assertThat(dto.get("properties").get("byteArrayField").get("type").asText()).isEqualTo("string");
        JsonNode properties = dto.get("properties");
        assertThat(properties.get("listOfStringsField").get("type").asText()).isEqualTo("array");
        assertThat(properties.get("mapOfStringsField").get("type").asText()).isEqualTo("object");
        assertThat(dto.get("properties").get("enumField").get("type").asText()).isEqualTo("string");
        assertThat(properties.get("collectionOfStringsField").get("type").asText()).isEqualTo("array");
        assertThat(properties.get("collectionOfStringsField").get("items").get("type").asText()).isEqualTo("string");
        assertThat(properties.get("arrayListOfIntegersField").get("type").asText()).isEqualTo("array");
        assertThat(properties.get("arrayListOfIntegersField").get("items").get("type").asText()).isEqualTo("integer");
        assertThat(properties.get("customListField").get("type").asText()).isEqualTo("array");
        assertThat(properties.get("customListField").get("items").get("type").asText()).isEqualTo("string");
        assertThat(properties.get("hashMapOfIntegersField").get("type").asText()).isEqualTo("object");
        assertThat(properties.get("hashMapOfIntegersField").get("additionalProperties").get("type").asText())
                .isEqualTo("integer");
    }

    @Test
    public void recordCollectionConstraintsAreIncludedInOpenApiSchema() {
        JsonNode schemas = document.get("components").get("schemas");
        JsonNode recordDto = schemas.get("request-net.oneandone.neberus.test.request.SomeRecordDto");
        JsonNode properties = recordDto.get("properties");

        assertThat(properties.get("someChildRecordDtoList").get("minItems").asInt()).isEqualTo(1);
        assertThat(properties.get("stringFieldWithNotBlank").get("pattern").asText()).isEqualTo(".*\\S.*");
        assertThat(properties.get("stringFieldWithNotBlank").get("x-java-validation-constraints").get(0).asText())
                .isEqualTo("NotBlank");
        assertThat(recordDto.get("required").toString()).contains("someChildRecordDtoList", "stringFieldWithNotBlank",
                "stringFieldWithNotNull");
        assertThat(properties.get("stringFieldWithEmail").get("format").asText()).isEqualTo("email");
        assertThat(properties.get("decimalFieldWithExclusiveMinimum").get("minimum").decimalValue())
                .isEqualByComparingTo("1.25");
        assertThat(properties.get("decimalFieldWithExclusiveMinimum").get("exclusiveMinimum").asBoolean()).isTrue();
        assertThat(properties.get("decimalFieldWithMaximum").get("maximum").decimalValue()).isEqualByComparingTo("42.75");
        assertThat(properties.get("booleanFieldThatMustBeTrue").get("enum").get(0).asBoolean()).isTrue();
        assertThat(properties.get("booleanFieldThatMustBeFalse").get("enum").get(0).asBoolean()).isFalse();
    }

    private void assertNoSerializerProperties(JsonNode node) {
        if (node.isObject()) {
            assertThat(node.has("extensions")).isFalse();
            assertThat(node.has("types")).isFalse();
            assertThat(node.has("valueSetFlag")).isFalse();
            assertThat(node.has("exampleSetFlag")).isFalse();
            node.elements().forEachRemaining(this::assertNoSerializerProperties);
        } else if (node.isArray()) {
            node.elements().forEachRemaining(this::assertNoSerializerProperties);
        }
    }

    private void assertSchemaReferencesResolve(JsonNode node) {
        if (node.isObject()) {
            JsonNode reference = node.get("$ref");
            if (reference != null && reference.asText().startsWith("#/components/schemas/")) {
                String schemaName = reference.asText().substring("#/components/schemas/".length());
                assertThat(document.get("components").get("schemas").has(schemaName)).isTrue();
            }
            node.elements().forEachRemaining(this::assertSchemaReferencesResolve);
        } else if (node.isArray()) {
            node.elements().forEachRemaining(this::assertSchemaReferencesResolve);
        }
    }

    private void assertSchemaTypeShapes(JsonNode node) {
        if (node.isObject()) {
            JsonNode type = node.get("type");
            if (type != null && type.isTextual()) {
                if (!type.asText().equals("array")) {
                    assertThat(node.has("minItems") || node.has("maxItems")).isFalse();
                }
                if (type.asText().equals("array")) {
                    assertThat(node.has("items")).isTrue();
                } else if (type.asText().equals("object")) {
                    assertThat(node.has("items")).isFalse();
                } else if (Set.of("string", "integer", "number", "boolean", "null").contains(type.asText())) {
                    assertThat(node.has("properties")).isFalse();
                    assertThat(node.has("items")).isFalse();
                    assertThat(node.has("additionalProperties")).isFalse();
                }
            }
            node.elements().forEachRemaining(this::assertSchemaTypeShapes);
        } else if (node.isArray()) {
            node.elements().forEachRemaining(this::assertSchemaTypeShapes);
        }
    }

    private void assertSecurityRequirementsAreValid(JsonNode securityRequirements) {
        if (securityRequirements == null) {
            return;
        }
        JsonNode schemes = document.get("components").get("securitySchemes");
        for (JsonNode requirement : securityRequirements) {
            requirement.fields().forEachRemaining(entry -> {
                if (entry.getKey().startsWith("x-")) {
                    return;
                }
                JsonNode scheme = schemes.get(entry.getKey());
                assertThat(scheme).as("security scheme %s", entry.getKey()).isNotNull();
                assertThat(entry.getValue().isArray()).isTrue();
                String type = scheme.get("type").asText();
                if (!type.equals("oauth2") && !type.equals("openIdConnect")) {
                    assertThat(entry.getValue().size()).as("non-OAuth2 scopes for %s", entry.getKey()).isZero();
                }
            });
        }
    }

    private JsonNode findOperationWithRoleSecurity() {
        Iterator<JsonNode> pathItems = document.get("paths").elements();
        while (pathItems.hasNext()) {
            Iterator<JsonNode> operations = pathItems.next().elements();
            while (operations.hasNext()) {
                JsonNode operation = operations.next();
                JsonNode security = operation.get("security");
                if (security != null && security.toString().contains("\"x-roles\"")) {
                    return operation;
                }
            }
        }
        throw new AssertionError("No operation with role security was generated.");
    }
}
