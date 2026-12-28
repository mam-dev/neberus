package net.oneandone.neberus.print.openapiv3;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MapSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.Scopes;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme.In;
import io.swagger.v3.oas.models.servers.Server;
import java.util.LinkedHashMap;
import net.oneandone.neberus.NeberusModule;
import net.oneandone.neberus.Options;
import net.oneandone.neberus.model.CookieSameSite;
import net.oneandone.neberus.model.SecurityIn;
import net.oneandone.neberus.model.SecurityScheme;
import net.oneandone.neberus.parse.RestClassData;
import net.oneandone.neberus.parse.RestMethodData;
import net.oneandone.neberus.parse.RestUsecaseData;
import net.oneandone.neberus.parse.SecurityData;
import net.oneandone.neberus.print.AsciiDocPrinter;
import net.oneandone.neberus.print.DocPrinter;
import net.oneandone.neberus.print.MarkdownPrinter;
import net.oneandone.neberus.shortcode.ShortCodeExpander;
import org.apache.commons.lang3.StringUtils;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static net.oneandone.neberus.util.JavaDocUtils.asElement;
import static net.oneandone.neberus.util.JavaDocUtils.containedFieldNamesAreNotAvailableOrPackageExcluded;
import static net.oneandone.neberus.util.JavaDocUtils.getEnumValuesAsList;
import static net.oneandone.neberus.util.JavaDocUtils.getExtendedCollectionType;
import static net.oneandone.neberus.util.JavaDocUtils.getExtendedMapType;
import static net.oneandone.neberus.util.JavaDocUtils.getOpenApiTypeString;
import static net.oneandone.neberus.util.JavaDocUtils.getQualifiedName;
import static net.oneandone.neberus.util.JavaDocUtils.getSimpleTypeName;
import static net.oneandone.neberus.util.JavaDocUtils.isCollectionType;
import static net.oneandone.neberus.util.JavaDocUtils.isEnum;
import static net.oneandone.neberus.util.JavaDocUtils.isMapType;
import static net.oneandone.neberus.util.JavaDocUtils.typeCantBeDocumented;

@SuppressWarnings("PMD.TooManyStaticImports")
public class OpenApiV3JsonPrinter extends DocPrinter {

    private final ObjectMapper mapper;
    private final MarkdownPrinter markdownPrinter = new MarkdownPrinter();
    private final AsciiDocPrinter asciiDocPrinter = new AsciiDocPrinter();
    private Map<RestMethodData, String> operationIds = Map.of();

    public OpenApiV3JsonPrinter(List<NeberusModule> modules, ShortCodeExpander expander, Options options) {
        super(modules, expander, options);
        mapper = new ObjectMapper();
        mapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
        mapper.enable(SerializationFeature.WRITE_ENUMS_USING_TO_STRING);
    }

    @Override
    public void printRestClassFile(RestClassData restClassData, List<RestClassData> allRestClasses,
            List<RestUsecaseData> restUsecases) {
        //noop
    }

    @Override
    public void printIndexFile(List<RestClassData> restClasses, List<RestUsecaseData> restUsecases,
            SecurityData securityData, String packageDoc) {

        operationIds = createOperationIds(restClasses);
        OpenAPI openAPI = new OpenAPI();

        Components components = new Components();

        addSecuritySchemes(securityData, components);

        openAPI.openapi("3.2.0")
                .info(getInfo(packageDoc))
                .paths(getPaths(restClasses, restUsecases, components))
                .components(components)
                .servers(getServers());

        openAPI.addExtension("x-resources-metadata", getResourcesMetadata(restClasses));
        openAPI.addExtension("x-usecases", getUsecasesExtension(restUsecases));

        try {
            // the frontend consumes the model format with nested "extensions", openApi.json must not contain it
            ObjectNode frontendDocument = (ObjectNode) mapper.valueToTree(openAPI);
            ObjectNode document = frontendDocument.deepCopy();
            removeNonSpecModelProperties(document);
            String jsonString = mapper.writeValueAsString(document);

            saveToFile(jsonString, options.outputDirectory + options.docBasePath, "openApi.json");

            String frontendJson = mapper.writeValueAsString(frontendDocument);
            String escapedJsonString = frontendJson.replaceAll("\\\\", "\\\\\\\\").replaceAll("`", "\\\\`");
            String jsonVar = "var openApiJsonString = `" + escapedJsonString + "`;";
            saveToFile(jsonVar, options.outputDirectory + options.docBasePath, "openApi.js");
        } catch (JsonProcessingException e) {
            System.out.println(e);
        }
    }

    private void removeNonSpecModelProperties(JsonNode node) {
        if (node.isObject()) {
            ObjectNode object = (ObjectNode) node;
            JsonNode extensions = object.get("extensions");
            if (extensions != null && extensions.isObject()) {
                extensions.fields().forEachRemaining(extension ->
                        object.set(extension.getKey(), extension.getValue().deepCopy()));
            }
            object.remove(List.of("extensions", "types", "valueSetFlag", "exampleSetFlag"));
            object.elements().forEachRemaining(this::removeNonSpecModelProperties);
        } else if (node.isArray()) {
            node.elements().forEachRemaining(this::removeNonSpecModelProperties);
        }
    }

    private void addSecuritySchemes(SecurityData securityData, Components components) {
        if (securityData.securitySchemes != null) {

            if (securityData.securitySchemes.description != null) {
                components.addExtension("x-security-schemes-description", expand(securityData.securitySchemes.description));
            }

            // basic
            if (securityData.securitySchemes.basic != null) {
                io.swagger.v3.oas.models.security.SecurityScheme securityScheme = new io.swagger.v3.oas.models.security.SecurityScheme();
                securityScheme.type(io.swagger.v3.oas.models.security.SecurityScheme.Type.HTTP);
                securityScheme.scheme("Basic");
                securityScheme.description(expand(securityData.securitySchemes.basic.description()));
                if (securityData.securitySchemes.basic.title() != null) {
                    securityScheme.addExtension("x-title", expand(securityData.securitySchemes.basic.title()));
                }
                components.addSecuritySchemes(SecurityScheme.BASIC.typeName, securityScheme);
            }

            // bearer
            if (securityData.securitySchemes.bearer != null) {
                io.swagger.v3.oas.models.security.SecurityScheme securityScheme = new io.swagger.v3.oas.models.security.SecurityScheme();
                securityScheme.type(io.swagger.v3.oas.models.security.SecurityScheme.Type.HTTP);
                securityScheme.scheme("Bearer");
                securityScheme.description(expand(securityData.securitySchemes.bearer.description()));
                if (securityData.securitySchemes.bearer.title() != null) {
                    securityScheme.addExtension("x-title", expand(securityData.securitySchemes.bearer.title()));
                }
                components.addSecuritySchemes(SecurityScheme.BEARER.typeName, securityScheme);
            }

            // apiKey
            if (securityData.securitySchemes.apiKey != null) {
                io.swagger.v3.oas.models.security.SecurityScheme securityScheme = new io.swagger.v3.oas.models.security.SecurityScheme();
                securityScheme.type(io.swagger.v3.oas.models.security.SecurityScheme.Type.APIKEY);
                securityScheme.description(expand(securityData.securitySchemes.apiKey.description()));
                securityScheme.in(In.valueOf(securityData.securitySchemes.apiKey.in().name()));
                securityScheme.name(securityData.securitySchemes.apiKey.name());
                if (securityData.securitySchemes.apiKey.title() != null) {
                    securityScheme.addExtension("x-title", expand(securityData.securitySchemes.apiKey.title()));
                }
                components.addSecuritySchemes(SecurityScheme.API_KEY.typeName, securityScheme);
            }

            // oAuth2
            if (securityData.securitySchemes.oAuth2 != null) {
                io.swagger.v3.oas.models.security.SecurityScheme securityScheme = new io.swagger.v3.oas.models.security.SecurityScheme();
                securityScheme.type(io.swagger.v3.oas.models.security.SecurityScheme.Type.OAUTH2);
                securityScheme.description(expand(securityData.securitySchemes.oAuth2.description()));
                OAuthFlows flows = new OAuthFlows();
                securityData.securitySchemes.oAuth2.flows().forEach(flowData -> {
                    OAuthFlow flow = new OAuthFlow();
                    Scopes scopes = new Scopes();
                    scopes.putAll(flowData.scopes());
                    flow.authorizationUrl(flowData.authorizationUrl())
                            .tokenUrl(flowData.tokenUrl())
                            .refreshUrl(flowData.refreshUrl())
                            .scopes(scopes);
                    switch (flowData.type()) {
                        case "IMPLICIT" -> flows.implicit(flow);
                        case "PASSWORD" -> flows.password(flow);
                        case "CLIENT_CREDENTIALS" -> flows.clientCredentials(flow);
                        case "AUTHORIZATION_CODE" -> flows.authorizationCode(flow);
                        default -> throw new IllegalArgumentException("Unsupported OAuth2 flow: " + flowData.type());
                    }
                });
                securityScheme.flows(flows);
                if (securityData.securitySchemes.oAuth2.title() != null) {
                    securityScheme.addExtension("x-title", expand(securityData.securitySchemes.oAuth2.title()));
                }
                components.addSecuritySchemes(SecurityScheme.OAUTH2.typeName, securityScheme);
            }

            // openId
            if (securityData.securitySchemes.openId != null) {
                io.swagger.v3.oas.models.security.SecurityScheme securityScheme = new io.swagger.v3.oas.models.security.SecurityScheme();
                securityScheme.type(io.swagger.v3.oas.models.security.SecurityScheme.Type.OPENIDCONNECT);
                securityScheme.openIdConnectUrl(securityData.securitySchemes.openId.openIdConnectUrl());
                securityScheme.description(expand(securityData.securitySchemes.openId.description()));
                if (securityData.securitySchemes.openId.title() != null) {
                    securityScheme.addExtension("x-title", expand(securityData.securitySchemes.openId.title()));
                }
                components.addSecuritySchemes(SecurityScheme.OPEN_ID.typeName, securityScheme);
            }

            // mutualTLS
            if (securityData.securitySchemes.mutualTLS != null) {
                io.swagger.v3.oas.models.security.SecurityScheme securityScheme = new io.swagger.v3.oas.models.security.SecurityScheme();
                securityScheme.type(io.swagger.v3.oas.models.security.SecurityScheme.Type.MUTUALTLS);
                securityScheme.description(expand(securityData.securitySchemes.mutualTLS.description()));
                if (securityData.securitySchemes.mutualTLS.title() != null) {
                    securityScheme.addExtension("x-title", expand(securityData.securitySchemes.mutualTLS.title()));
                }
                components.addSecuritySchemes(SecurityScheme.MUTUAL_TLS.typeName, securityScheme);
            }

            // custom
            if (securityData.securitySchemes.custom != null) {
                securityData.securitySchemes.custom.forEach(customEntry -> {
                    io.swagger.v3.oas.models.security.SecurityScheme securityScheme = new io.swagger.v3.oas.models.security.SecurityScheme();
                    securityScheme.description(expand(customEntry.description()));
                    if (customEntry.title() != null) {
                        securityScheme.addExtension("x-title", expand(customEntry.title()));
                    }
                    if (customEntry.in() != SecurityIn.UNDEFINED && StringUtils.isNotBlank(customEntry.name())) {
                        securityScheme.type(io.swagger.v3.oas.models.security.SecurityScheme.Type.APIKEY);
                        securityScheme.in(In.valueOf(customEntry.in().name()));
                        securityScheme.name(customEntry.name());
                        if (StringUtils.isNotBlank(customEntry.scheme())) {
                            securityScheme.addExtension("x-custom-scheme", customEntry.scheme());
                        }
                    } else {
                        if (customEntry.in() != SecurityIn.UNDEFINED) {
                            throw new IllegalArgumentException("Custom API key security scheme '" + customEntry.type()
                                    + "' requires a non-blank name.");
                        }
                        if (StringUtils.isBlank(customEntry.scheme())) {
                            throw new IllegalArgumentException("Custom HTTP security scheme '" + customEntry.type()
                                    + "' requires a scheme.");
                        }
                        if (!customEntry.scheme().matches("[!#$%&'*+.^_`|~0-9A-Za-z-]+")) {
                            throw new IllegalArgumentException("Custom HTTP security scheme '" + customEntry.type()
                                    + "' has an invalid HTTP authentication scheme token.");
                        }
                        securityScheme.type(io.swagger.v3.oas.models.security.SecurityScheme.Type.HTTP);
                        securityScheme.scheme(customEntry.scheme());
                    }
                    securityScheme.addExtension("x-custom-type-attributes", customEntry.attributes());
                    components.addSecuritySchemes(customEntry.type(), securityScheme);
                });
            }

            if (securityData.securitySchemes.roles != null) {

                io.swagger.v3.oas.models.security.SecurityScheme securityScheme = new io.swagger.v3.oas.models.security.SecurityScheme();
                securityScheme.type(io.swagger.v3.oas.models.security.SecurityScheme.Type.HTTP);
                securityScheme.scheme("roles");
                securityScheme.description(expand(securityData.securitySchemes.roles.description()));
                if (securityData.securitySchemes.roles.title() != null) {
                    securityScheme.addExtension("x-title", expand(securityData.securitySchemes.roles.title()));
                }

                if (securityData.securitySchemes.roles.roles() != null) {
                    var roles = securityData.securitySchemes.roles.roles().stream()
                            .map(role -> {
                                var roleMap = new HashMap<String, String>();
                                roleMap.put("name", role.name());

                                if (role.description() != null) {
                                    roleMap.put("description", expand(role.description()));
                                }

                                return roleMap;
                            }).toList();

                    securityScheme.addExtension("x-defined-roles", roles);
                }

                components.addSecuritySchemes(SecurityScheme.ROLES.typeName, securityScheme);
            }

        }
    }

    private List<Server> getServers() {
        List<Server> servers = new ArrayList<>();

        options.apiHosts.forEach(host -> {
            String[] split = host.trim().split("\\[");

            Server server = new Server();

            String url = split[0];

            if (url.endsWith("/")) {
                url = url.substring(0, url.length() - 1);
            }

            if (!options.apiBasePath.isBlank()) {
                String basePath = options.apiBasePath;
                String divider = basePath.startsWith("/") ? "" : "/";
                if (basePath.endsWith("/")) {
                    basePath = basePath.substring(0, basePath.length() - 1);
                }
                url += divider + basePath;
            }

            server.url(url);

            if (split.length > 1) {
                server.description(split[1].substring(0, split[1].length() - 1));
            }

            servers.add(server);
        });

        return servers;
    }

    private Map<String, Map<String, Object>> getResourcesMetadata(List<RestClassData> restClasses) {
        return restClasses.stream().collect(Collectors.toMap(clazz -> clazz.className, clazz -> {
            HashMap<String, Object> metadata = new HashMap<>();
            metadata.put("description", expand(clazz.description));
            metadata.put("shortDescription", expand(clazz.shortDescription));
            metadata.put("label", clazz.label);
            if (clazz.order != null) {
                metadata.put("x-order", clazz.order);
            }
            return metadata;
        }));
    }

    private String expand(String description) {
        if (StringUtils.isBlank(description)) {
            return description;
        }

        String htmlDescription;

        switch (options.markup) {
            case MARKDOWN:
                htmlDescription = markdownPrinter.print(description);
                break;
            case ASCIIDOC:
                htmlDescription = asciiDocPrinter.print(description);
                break;
            case HTML:
            default:
                htmlDescription = description;
                break;
        }

        String htmlReplacedDescription = htmlDescription.replaceAll("[^<br>](\n\n)", "$0<br>");

        return expander.expand(htmlReplacedDescription);
    }

    private Paths getPaths(List<RestClassData> restClasses, List<RestUsecaseData> restUsecases, Components components) {
        Paths paths = new Paths();

        restClasses.forEach(restClassData -> addRestClass(restClassData, restUsecases, paths, restClasses, components));
        return paths;
    }

    private Info getInfo(String packageDoc) {
        Info info = new Info();

        info.description(expand(packageDoc))
                .title(options.apiTitle)
                .version(options.apiVersion);

        info.addExtension("x-generated-at", Instant.now().toString());
        info.addExtension("x-generated-by", "https://github.com/1and1/neberus");
        info.addExtension("x-generated-by-version", getClass().getPackage().getImplementationVersion());

        return info;
    }

    private HashMap<String, Object> getUsecasesExtension(List<RestUsecaseData> restUsecases) {

        if (restUsecases.isEmpty()) {
            return null;
        }

        HashMap<String, Object> usecaseOverview = new HashMap<>();
        restUsecases.forEach(restUsecaseData -> {

            usecaseOverview.put("description", expand(restUsecaseData.description));

            Map<String, Object> usecases = new HashMap<>();
            usecaseOverview.put("usecases", usecases);

            restUsecaseData.usecases.forEach(usecaseData -> {

                HashMap<String, Object> usecase = new HashMap<>();
                usecases.put(usecaseData.id, usecase);

                usecase.put("name", usecaseData.name);
                usecase.put("description", expand(usecaseData.description));

                LinkedList<Object> methods = new LinkedList<>();
                usecase.put("methods", methods);


                usecaseData.methods.forEach(usecaseMethodData -> {
                    HashMap<String, Object> method = new HashMap<>();
                    methods.add(method);

                    method.put("path", usecaseMethodData.path);
                    method.put("httpMethod", usecaseMethodData.httpMethod);
                    method.put("description", expand(usecaseMethodData.description));

                    Map<String, HashMap<String, String>> params = toStringMap(usecaseMethodData.parameters);
                    method.put("parameters", params);

                    Map<String, HashMap<String, String>> requestBody = toStringMap(usecaseMethodData.requestBody);
                    method.put("requestBody", requestBody);

                    Map<String, HashMap<String, String>> responseBody = toStringMap(usecaseMethodData.responseBody);
                    method.put("responseBody", responseBody);

                    RestMethodData linkedMethod = usecaseMethodData.linkedMethod;
                    if (linkedMethod != null) {
                        HashMap<String, String> linkedMethodMap = getLinkedMethodMap(linkedMethod);
                        method.put("linkedMethod", linkedMethodMap);
                    }

                });
            });


        });

        return usecaseOverview;
    }

    private HashMap<String, String> getLinkedMethodMap(RestMethodData linkedMethod) {
        HashMap<String, String> linkedMethodMap = new HashMap<>();
        linkedMethodMap.put("operationId", getOperationId(linkedMethod));
        linkedMethodMap.put("resource", linkedMethod.containingClass.className);
        linkedMethodMap.put("label", linkedMethod.methodData.label);
        linkedMethodMap.put("httpMethod", linkedMethod.methodData.httpMethod);
        return linkedMethodMap;
    }

    private String getOperationId(RestMethodData linkedMethod) {
        return operationIds.getOrDefault(linkedMethod, getBaseOperationId(linkedMethod));
    }

    private Map<RestMethodData, String> createOperationIds(List<RestClassData> restClasses) {
        List<RestMethodData> methods = restClasses.stream().flatMap(restClass -> restClass.methods.stream()).toList();
        Map<String, Long> baseIdCounts = methods.stream()
                .collect(Collectors.groupingBy(this::getBaseOperationId, Collectors.counting()));
        Map<RestMethodData, String> result = new HashMap<>();
        Set<String> assignedIds = new HashSet<>();
        methods.forEach(method -> {
            String baseId = getBaseOperationId(method);
            String suffix = baseIdCounts.get(baseId) == 1 ? "" : "-" + getOperationIdSuffix(method);
            String operationId = baseId + suffix;
            int counter = 1;
            while (!assignedIds.add(operationId)) {
                operationId = baseId + "-" + getOperationIdSuffix(method) + "-" + counter++;
            }
            result.put(method, operationId);
        });
        return result;
    }

    private String getBaseOperationId(RestMethodData method) {
        return method.methodData.httpMethod.toUpperCase() + "-" + method.methodData.label.replaceAll("[^A-Za-z0-9]", "_");
    }

    private String getOperationIdSuffix(RestMethodData method) {
        String methodIdentity = method.methodData.methodDoc == null
                ? method.containingClass.className + ":" + method.methodData.path
                : method.methodData.methodDoc.getEnclosingElement() + ":" + method.methodData.methodDoc;
        methodIdentity += ":" + method.methodData.httpMethod + ":" + method.methodData.path;
        String uniqueSuffix = UUID.nameUUIDFromBytes(methodIdentity.getBytes(StandardCharsets.UTF_8)).toString();
        return uniqueSuffix;
    }

    private Map<String, HashMap<String, String>> toStringMap(Map<String, RestUsecaseData.UsecaseValueInfo> valueInfoMap) {
        return valueInfoMap.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> {
            HashMap<String, String> param = new HashMap<>();
            param.put("value", e.getValue().value);
            param.put("valueHint", e.getValue().valueHint);
            return param;
        }));
    }

    private void addRestClass(RestClassData restClassData, List<RestUsecaseData> restUsecases, Paths paths, List<RestClassData> allRestClasses,
            Components components) {
        restClassData.methods.stream().collect(Collectors.groupingBy(e -> e.methodData.path))
                .forEach((path, methods) -> {
                    PathItem pathItem;

                    // path may have already been added by another resource for different httpMethods
                    if (paths.containsKey(path)) {
                        pathItem = paths.get(path);
                    } else {
                        pathItem = new PathItem();
                        paths.addPathItem(path, pathItem);
                    }

                    methods.forEach(method -> {
                        pathItem.operation(PathItem.HttpMethod.valueOf(method.methodData.httpMethod),
                                getOperation(restClassData, restUsecases, method, allRestClasses, components));
                    });
                });
    }

    private Operation getOperation(RestClassData restClassData, List<RestUsecaseData> restUsecases, RestMethodData method, List<RestClassData> allRestClasses,
            Components components) {

        Operation operation = new Operation();
        operation.operationId(getOperationId(method))
                .summary(method.methodData.label)
                .description(expand(method.methodData.description))
                .parameters(getParameterItems(restClassData, method.requestData.parameters, method.methodData, components))
                .deprecated(method.methodData.deprecated)
                .addTagsItem("resource:" + restClassData.className)
                .requestBody(getRequestBody(method.requestData, method.methodData, components))
                .responses(getApiResponses(restClassData, method.responseData, method.methodData, components));

        if (method.methodData.order != null) {
            operation.addExtension("x-order", method.methodData.order);
        }

        if (method.methodData.deprecated) {
            operation.addExtension("x-deprecated-description", expand(method.methodData.deprecatedDescription));
        }

        if (!method.methodData.links.isEmpty()) {
            List<Map<String, String>> linkedMethods = new ArrayList<>();

            for (ExecutableElement link : method.methodData.links) {
                for (RestClassData restClass : allRestClasses) {
                    Optional<RestMethodData> linkedMethod = restClass.methods.stream().filter(m -> m.methodData.methodDoc.equals(link)).findFirst();
                    linkedMethod.ifPresent(restMethodData -> linkedMethods.add(getLinkedMethodMap(restMethodData)));
                }
            }

            operation.addExtension("x-linked-methods", linkedMethods);
        }

        if (method.methodData.printCurl) {
            operation.addExtension("x-curl-enabled", true);
            if (method.methodData.curl != null) {
                operation.addExtension("x-curl-example", method.methodData.curl);
            }
        }

        List<RestUsecaseData.UsecaseData> relatedUsecases = getRelatedUsecases(restUsecases, method);

        if (!relatedUsecases.isEmpty()) {
            List<String> usecaseIds = relatedUsecases.stream().map(usecase -> usecase.id).toList();
            operation.addExtension("x-related-usecases", usecaseIds);
        }

        var securityData = method.accessData;

        if (securityData != null) {
            if (securityData.options() != null) {
                securityData.options().forEach(set -> {

                    SecurityRequirement securityItem = new SecurityRequirement();
                    set.entries().forEach(item -> {
                        if (item.securityScheme() == SecurityScheme.ROLES) {
                            securityItem.addList(item.type(), List.of());
                            if (item.values() != null) {
                                securityItem.addList("x-roles", item.values());
                            }
                        } else if (item.securityScheme() == SecurityScheme.OAUTH2 || item.securityScheme() == SecurityScheme.OPEN_ID) {
                            securityItem.addList(item.type(), item.values() == null ? List.of() : item.values());
                        } else {
                            securityItem.addList(item.type(), List.of());
                        }
                    });

                    if (set.title() != null) {
                        securityItem.addList("x-title", expand(set.title()));
                    }

                    if (set.description() != null) {
                        securityItem.addList("x-description", expand(set.description()));
                    }

                    if (set.deprecated()) {
                        securityItem.addList("x-deprecated", "true");
                    }
                    operation.addSecurityItem(securityItem);
                });
            }

        }

        return operation;
    }

    private ApiResponses getApiResponses(RestClassData restClassData, List<RestMethodData.ResponseData> responseData,
            RestMethodData.MethodData methodData, Components components) {

        ApiResponses apiResponses = new ApiResponses();

        // add common responses
        restClassData.commonResponseData.forEach(response -> {
            ApiResponse apiResponse = getApiResponse(restClassData, methodData, components, response);

            apiResponses.addApiResponse(String.valueOf(response.status.value), apiResponse);
        });

        // add (and possibly overwrite) specific responses
        responseData.forEach(response -> {
            ApiResponse apiResponse = getApiResponse(restClassData, methodData, components, response);

            apiResponses.addApiResponse(String.valueOf(response.status.value), apiResponse);
        });

        if (apiResponses.isEmpty()) {
            apiResponses.addApiResponse("default", new ApiResponse().description("Default response."));
        }

        return apiResponses;
    }

    private ApiResponse getApiResponse(RestClassData restClassData, RestMethodData.MethodData methodData, Components components,
            RestMethodData.ResponseData response) {
        ApiResponse apiResponse = new ApiResponse();

        apiResponse.description(expand(response.description));

        if (!response.entities.isEmpty()) {

            Content content = new Content();
            apiResponse.content(content);

            response.entities.forEach(entity -> {

                MediaType mediaType = new MediaType();
                if (StringUtils.isNotBlank(entity.description)) {
                    mediaType.addExtension("x-description", entity.description);
                }

                RestMethodData.ParameterInfo parameterInfo = new RestMethodData.ParameterInfo();
                parameterInfo.entityClass = entity.entityClass.equals(options.environment.getElementUtils()
                        .getTypeElement("java.lang.Void").asType())
                                            ? null : entity.entityClass;
                parameterInfo.nestedParameters = entity.nestedParameters;

                if (parameterInfo.entityClass != null) {
                    mediaType.schema(toSchema(parameterInfo, entity.entityClass, Collections.emptyMap(),
                            null, methodData, true, components, false));
                }

                if (entity.contentType == null) {
                    System.err.println("Null content type for " + entity);
                }

                content.addMediaType(entity.contentType, mediaType);

                entity.examples.forEach(example -> {
                    Example ex = new Example();
                    ex.value(example.value)
                            .description(expand(example.description));
                    mediaType.addExamples(example.title, ex);
                });

            });
        }

        response.headers.forEach(headerInfo -> {
            Header header = getHeader(headerInfo);

            RestMethodData.HeaderInfo headerDefinition = restClassData.headerDefinitions.get(headerInfo.name);

            if (headerDefinition != null && StringUtils.isBlank(header.getDescription())) {
                header.description(expand(headerDefinition.description));
            }

            apiResponse.addHeaderObject(headerInfo.name, header);
        });

        if (!response.cookies.isEmpty()) {
            apiResponse.addHeaderObject("Set-Cookie", getHeader(restClassData, response.cookies));
        }

        return apiResponse;
    }

    private Header getHeader(RestMethodData.HeaderInfo headerInfo) {
        Header header = new Header();

        header.description(expand(headerInfo.description));
        header.required(headerInfo.isRequired());
        header.deprecated(headerInfo.deprecated);
        header.schema(new StringSchema());

        if (headerInfo.deprecated) {
            header.addExtension("x-deprecated-description", expand(headerInfo.deprecatedDescription));
        }

        if (!headerInfo.allowedValues.isEmpty()) {
            List<Map<String, String>> allowedValueList = new ArrayList<>();
            headerInfo.allowedValues.forEach(allowedValue -> {
                HashMap<String, String> allowedValueMap = new HashMap<>();
                allowedValueMap.put("value", allowedValue.value);
                allowedValueMap.put("valueHint", allowedValue.valueHint);
                allowedValueList.add(allowedValueMap);
            });

            header.addExtension("x-allowed-values", allowedValueList);
        }

        return header;
    }

    private Header getHeader(RestClassData restClassData, List<RestMethodData.CookieInfo> cookies) {
        Header header = new Header();

        ArraySchema schema = new ArraySchema();
        schema.items(new StringSchema());
        header.schema(schema);

        List<Map<String, Object>> cookieDefinitions = new ArrayList<>();
        cookies.forEach(cookieInfo -> {
            Map<String, Object> item = new HashMap<>();
            cookieDefinitions.add(item);

            Map<String, String> options = new HashMap<>();

            RestMethodData.CookieInfo cookieDefinition = restClassData.cookieDefinitions.get(cookieInfo.name);

            if (cookieDefinition != null) {
                if (StringUtils.isNotBlank(cookieDefinition.description)) {
                    item.put("description", expand(cookieDefinition.description));
                }

                collectCookieOptions(options, cookieDefinition);
            }

            item.put("title", cookieInfo.name);
            if (StringUtils.isNotBlank(cookieInfo.description)) {
                item.put("description", expand(cookieInfo.description));
            }
            item.put("required", cookieInfo.isRequired());
            item.put("deprecated", cookieInfo.deprecated);

            collectCookieOptions(options, cookieInfo);

            item.put("x-cookie-options", options);

            if (cookieInfo.deprecated) {
                item.put("x-deprecated-description", expand(cookieInfo.deprecatedDescription));
            }

            if (!cookieInfo.allowedValues.isEmpty()) {
                List<Map<String, String>> allowedValueList = new ArrayList<>();
                cookieInfo.allowedValues.forEach(allowedValue -> {
                    HashMap<String, String> allowedValueMap = new HashMap<>();
                    allowedValueMap.put("value", allowedValue.value);
                    allowedValueMap.put("valueHint", allowedValue.valueHint);
                    allowedValueList.add(allowedValueMap);
                });

                item.put("x-allowed-values", allowedValueList);
            }

        });

        header.addExtension("x-cookies", cookieDefinitions);

        return header;
    }

    private static void collectCookieOptions(Map<String, String> options, RestMethodData.CookieInfo cookieDefinition) {
        if (cookieDefinition.httpOnly != null) {
            options.put("httpOnly", String.valueOf(cookieDefinition.httpOnly));
        }
        if (cookieDefinition.secure != null) {
            options.put("secure", String.valueOf(cookieDefinition.secure));
        }
        if (cookieDefinition.sameSite != CookieSameSite.UNSET) {
            options.put("sameSite", cookieDefinition.sameSite.name());
        }
        if (StringUtils.isNotBlank(cookieDefinition.domain)) {
            options.put("domain", cookieDefinition.domain);
        }
        if (StringUtils.isNotBlank(cookieDefinition.path)) {
            options.put("path", cookieDefinition.path);
        }
        if (StringUtils.isNotBlank(cookieDefinition.maxAge)) {
            options.put("maxAge", cookieDefinition.maxAge);
        }
    }

    private List<RestUsecaseData.UsecaseData> getRelatedUsecases(List<RestUsecaseData> restUsecases, RestMethodData method) {
        return restUsecases.stream()
                .flatMap(u -> u.usecases.stream())
                .filter(usecase -> usecase.methods.stream()
                        .filter(usecaseMethodData -> usecaseMethodData.linkedMethod != null)
                        .anyMatch(usecaseMethodData -> usecaseMethodData.linkedMethod.equals(method)))
                .collect(Collectors.toList());
    }

    private List<Parameter> getParameterItems(RestClassData restClassData, List<RestMethodData.ParameterInfo> parameters,
            RestMethodData.MethodData methodData, Components components) {
        return parameters.stream()
                // body params are store in requestBody
                .filter(param -> param.parameterType != RestMethodData.ParameterType.BODY)
                .map(param -> {
                    Parameter parameter = new Parameter();

                    parameter.name(param.name)
                            .in(param.parameterType.name().toLowerCase())
                            .description(expand(param.description))
                            .deprecated(param.deprecated)
                            .required(param.parameterType == RestMethodData.ParameterType.PATH || param.isRequired())
                            .schema(toSchema(param, param.entityClass, new HashMap<>(), null, methodData, true,
                                    components, true));

                    parameter.addExtension("x-name-escaped", param.name.replaceAll("[^A-Za-z0-9]", "_"));

                    if (param.deprecated) {
                        parameter.addExtension("x-deprecated-description", expand(param.deprecatedDescription));
                    }

                    if (param.parameterType == RestMethodData.ParameterType.HEADER && StringUtils.isBlank(param.description)) {
                        // lookup description form header definition
                        RestMethodData.HeaderInfo headerDefinition = restClassData.headerDefinitions.get(param.name);

                        if (headerDefinition != null) {
                            parameter.description(expand(headerDefinition.description));
                        }
                    }

                    if (!param.allowedValues.isEmpty()) {
                        List<Map<String, String>> allowedValueList = new ArrayList<>();
                        param.allowedValues.forEach(allowedValue -> {
                            HashMap<String, String> allowedValueMap = new HashMap<>();
                            allowedValueMap.put("value", allowedValue.value);
                            allowedValueMap.put("valueHint", allowedValue.valueHint);
                            allowedValueList.add(allowedValueMap);
                        });

                        parameter.addExtension("x-allowed-values", allowedValueList);
                    }

                    return parameter;
                })
                .collect(Collectors.toList());
    }

    private RequestBody getRequestBody(RestMethodData.RequestData requestData, RestMethodData.MethodData methodData,
            Components components) {

        Optional<RestMethodData.Entity> fallbackBodyParam = requestData.entities.stream()
                .filter(param -> StringUtils.isBlank(param.contentType))
                .findFirst();

        Map<String, RestMethodData.Entity> mediaTypesWithEntity = getMediaTypesWithEntity(requestData, fallbackBodyParam);

        if (mediaTypesWithEntity.isEmpty()) {
            return null;
        }

        RequestBody requestBody = new RequestBody();
        requestBody.required(requestData.entities.stream().anyMatch(entity -> entity.required));
        Content content = new Content();
        requestBody.content(content);

        mediaTypesWithEntity.forEach((type, entity) -> {
            MediaType mediaType = new MediaType();

            if (StringUtils.isNotBlank(entity.description)) {
                mediaType.addExtension("x-description", entity.description);
            }

            RestMethodData.ParameterInfo parameterInfo = new RestMethodData.ParameterInfo();
            parameterInfo.entityClass = entity.entityClass;
            parameterInfo.nestedParameters = entity.nestedParameters;

            mediaType.schema(toSchema(parameterInfo, parameterInfo.entityClass, Collections.emptyMap(),
                    null, methodData, true, components, true));

            entity.examples.forEach(example -> {
                Example ex = new Example();
                ex.value(example.value)
                        .description(expand(example.description));
                mediaType.addExamples(example.title, ex);
            });

            content.addMediaType(type, mediaType);
        });

        return requestBody;
    }

    private Map<String, RestMethodData.Entity> getMediaTypesWithEntity(RestMethodData.RequestData requestData,
            Optional<RestMethodData.Entity> fallbackBodyParam) {

        var allMediaTypes = new ArrayList<String>();

        if (requestData.mediaType != null) {
            allMediaTypes.addAll(requestData.mediaType);
        }

        requestData.entities.stream()
                .filter(param -> StringUtils.isNotBlank(param.contentType))
                .forEach(param -> {
                    if (!allMediaTypes.contains(param.contentType)) {
                        allMediaTypes.add(param.contentType);
                    }
                });

        if (allMediaTypes.isEmpty()) {
            return Map.of();
        }

        return allMediaTypes
                .stream().map(mediaType -> {
                    Optional<RestMethodData.Entity> entityForMediaType = requestData.entities.stream()
                            .filter(param -> mediaType.equals(param.contentType))
                            .findFirst();

                    if (entityForMediaType.isEmpty()) {
                        entityForMediaType = fallbackBodyParam;
                    }
                    return new AbstractMap.SimpleEntry<>(mediaType, entityForMediaType);
                })
                .filter(e -> e.getValue().isPresent())
                .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().get(),
                        (a,b) -> a, LinkedHashMap::new));
    }

    private Schema toSchema(RestMethodData.ParameterInfo param, TypeMirror type, Map<String, String> parameterUsecaseValues,
            String parent, RestMethodData.MethodData methodData, boolean skipEnhance, Components components, boolean isRequest) {

        if (isCollectionType(param.entityClass)) {
            return processArrayType(param, param.entityClass, parameterUsecaseValues, parent, methodData, skipEnhance,
                    components, isRequest);
        } else if (isMapType(param.entityClass)) {
            return processMapType(param, param.entityClass, parameterUsecaseValues, parent, methodData, skipEnhance,
                    components, isRequest);
        } else {
            Schema schema = new ObjectSchema();
            schema.description(expand(param.description));
            schema.type(getOpenApiTypeString(param.entityClass, options.environment));
            schema.addExtension("x-java-type", getSimpleTypeName(param.entityClass, options.environment));
            schema.addExtension("x-java-type-required", param.isRequired());
            addConstraints(schema, param);
            addAllowedValues(schema, param);
            schema.deprecated(param.deprecated);
            if (!StringUtils.isBlank(param.deprecatedDescription)) {
                schema.addExtension("x-deprecated-description", expand(param.deprecatedDescription));
            }

            for (RestMethodData.ParameterInfo nestedParam : param.nestedParameters) {

                TypeMirror nestedEntityClass = nestedParam.displayClass != null
                                               ? nestedParam.displayClass
                                               : nestedParam.entityClass;

                if (isCollectionType(nestedEntityClass)) {
                    schema.addProperty(nestedParam.name, processArrayType(nestedParam, nestedEntityClass,
                            parameterUsecaseValues, parent, methodData, skipEnhance, components, isRequest));
                } else if (isMapType(nestedEntityClass)) {
                    schema.addProperty(nestedParam.name, processMapType(nestedParam, nestedEntityClass,
                            parameterUsecaseValues, parent, methodData, skipEnhance, components, isRequest));
                } else if (containedFieldNamesAreNotAvailableOrPackageExcluded(nestedEntityClass, options) // stop at 'arg0' etc. this does not provide useful information
                        || nestedEntityClass.equals(type)) {  // break simple recursive loops
                    schema.addProperty(nestedParam.name, getSimpleSchema(nestedParam, nestedEntityClass));
                } else {
                    schema.addProperty(nestedParam.name, processType(nestedParam, nestedEntityClass, nestedParam.name,
                            parameterUsecaseValues, concat(parent), methodData, skipEnhance, components, isRequest));
                }

                if (isNonNullConstraint(nestedParam)) {
                    schema.addRequiredItem(nestedParam.name);
                }
            }

            schema.addExtension("x-java-type-expandable", schema.getProperties() != null);

            return cacheSchema(param, isRequest, schema, components);
        }
    }

    private Schema cacheSchema(RestMethodData.ParameterInfo param, boolean isRequest, Schema schema, Components components) {
        // schema must be fully generated every time since there could be minor differences, which must prevent reuse

        // look for an actually equal entry
        var existingSchemaKey = Optional.ofNullable(components.getSchemas())
                .flatMap(schemas -> schemas.entrySet().stream()
                        .filter(entry -> entry.getValue().equals(schema))
                        .map(Map.Entry::getKey)
                        .findFirst()
                );

        if (existingSchemaKey.isPresent()) {
            Schema refSchema = new Schema();
            refSchema.$ref("#/components/schemas/" + existingSchemaKey.get());
            return refSchema;
        }

        // else create a new entry, if feasible
        if (!containedFieldNamesAreNotAvailableOrPackageExcluded(param.entityClass, options)) {

            var qualifiedName = (isRequest ? "request-" : "response-") + getQualifiedName(param.entityClass, options.environment);
            var key = qualifiedName.replaceAll("[^A-Za-z0-9._-]", "_");
            var counter = 1;

            while (components.getSchemas() != null && components.getSchemas().containsKey(key)) {
                key = qualifiedName.replaceAll("[^A-Za-z0-9._-]", "_") + "_" + counter++;
            }

            components.addSchemas(key, schema);
            Schema refSchema = new Schema();
            refSchema.$ref("#/components/schemas/" + key);
            return refSchema;
        }

        return schema;
    }

    private Schema processType(RestMethodData.ParameterInfo param, TypeMirror type, String fieldName, Map<String, String> parameterUsecaseValues, String parent,
            RestMethodData.MethodData methodData, boolean skipEnhance, Components components, boolean isRequest) {

        Schema schema = new ObjectSchema();
        schema.type(getOpenApiTypeString(type, options.environment));
        schema.addExtension("x-java-type", getSimpleTypeName(type, options.environment));

        if (param != null) {
            schema.addExtension("x-java-type-required", param.isRequired());
            schema.description(expand(param.description));
            schema.deprecated(param.deprecated);
            if (!StringUtils.isBlank(param.deprecatedDescription)) {
                schema.addExtension("x-deprecated-description", expand(param.deprecatedDescription));
            }
        }
        addConstraints(schema, param);
        addAllowedValues(schema, param);

        if (isDocumentableSimpleType(type, fieldName)) {
            schema = toSchema(param, type, parameterUsecaseValues, concat(parent, fieldName),
                    methodData, skipEnhance, components, isRequest);
        } else if (isMapType(type)) {
            MapSchema mapSchema = processMapType(param, type, parameterUsecaseValues, concat(parent, fieldName),
                    methodData, skipEnhance, components, isRequest);

            if (fieldName != null) {
                schema.addProperty(fieldName, mapSchema);
            } else {
                schema = mapSchema;
            }
        } else if (isCollectionType(type)) {
            ArraySchema arraySchema = processArrayType(param, type, parameterUsecaseValues, concat(parent, fieldName),
                    methodData, skipEnhance, components, isRequest);

            if (fieldName != null) {
                schema.addProperty(fieldName, arraySchema);
            } else {
                throw new IllegalArgumentException("field name is required for array type");
            }

        } else if (fieldName != null) {
            schema = getSimpleSchema(param, type);
        }

        schema.addExtension("x-java-type-expandable", schema.getProperties() != null || schema.getAdditionalProperties() != null);

        return schema;
    }

    private MapSchema processMapType(RestMethodData.ParameterInfo param, TypeMirror type, Map<String, String> parameterUsecaseValues, String parent,
            RestMethodData.MethodData methodData, boolean skipEnhance, Components components, boolean isRequest) {
        MapSchema mapSchema = new MapSchema();
        mapSchema.addExtension("x-java-type", getSimpleTypeName(type, options.environment));
        mapSchema.addExtension("x-java-type-expandable", true);
        if (param != null) {
            mapSchema.addExtension("x-java-type-required", param.isRequired());
            mapSchema.description(expand(param.description));
            mapSchema.deprecated(param.deprecated);
            if (!StringUtils.isBlank(param.deprecatedDescription)) {
                mapSchema.addExtension("x-deprecated-description", expand(param.deprecatedDescription));
            }
        }
        addConstraints(mapSchema, param);
        addAllowedValues(mapSchema, param);

        RestMethodData.ParameterInfo keyType = param != null && !param.nestedParameters.isEmpty()
                                               ? param.nestedParameters.stream().filter(p -> p.name.equals("[key]")).findFirst().get()
                                               : null;

        if (keyType != null) {
            addAllowedMapKeyValues(mapSchema, keyType);
        }

        RestMethodData.ParameterInfo valueType = param != null && !param.nestedParameters.isEmpty()
                                                 ? param.nestedParameters.stream().filter(p -> p.name.equals("[value]")).findFirst().get()
                                                 : null;

        TypeMirror mapType = getExtendedMapType(type, options.environment);
        List<? extends TypeMirror> mapTypeArguments = mapType instanceof DeclaredType declaredType
                ? declaredType.getTypeArguments()
                : List.of();
        TypeMirror valueTypeMirror = valueType != null
                                     ? valueType.entityClass
                                     : mapTypeArguments.size() > 1 ? mapTypeArguments.get(1) : null;

        if (valueTypeMirror == null) {
            mapSchema.additionalProperties(new Schema());
        } else if (isCollectionType(valueTypeMirror)) {
            mapSchema.additionalProperties(processArrayType(valueType, valueTypeMirror, parameterUsecaseValues, parent,
                    methodData, skipEnhance, components, isRequest));
        } else if (valueTypeMirror != null && asElement(valueTypeMirror, options.environment) != null && !valueTypeMirror.getKind().isPrimitive()
                && !getQualifiedName(valueTypeMirror, options.environment).startsWith("java.lang") && !isEnum(valueTypeMirror, options.environment)) {

            mapSchema.additionalProperties(processType(valueType, valueTypeMirror, null, parameterUsecaseValues, parent,
                    methodData, skipEnhance, components, isRequest));
        } else {
            Schema schema = new Schema();
            schema.addExtension("x-java-type", getSimpleTypeName(valueTypeMirror, options.environment));
            schema.addExtension("x-java-type-expandable", !typeCantBeDocumented(valueTypeMirror, options));

            schema.type(getOpenApiTypeString(valueTypeMirror, options.environment));

            if (valueType != null) {
                addConstraints(schema, valueType);
                addAllowedValues(schema, valueType);
            }

            mapSchema.additionalProperties(schema);
        }

        return mapSchema;
    }

    private ArraySchema processArrayType(RestMethodData.ParameterInfo param, TypeMirror type,
            Map<String, String> parameterUsecaseValues, String parent,
            RestMethodData.MethodData methodData, boolean skipEnhance, Components components, boolean isRequest) {

        ArraySchema arraySchema = new ArraySchema();
        arraySchema.addExtension("x-java-type", getSimpleTypeName(type, options.environment));

        if (param != null) {
            arraySchema.addExtension("x-java-type-required", param.isRequired());
            arraySchema.description(expand(param.description));
            arraySchema.deprecated(param.deprecated);
            if (!StringUtils.isBlank(param.deprecatedDescription)) {
                arraySchema.addExtension("x-deprecated-description", expand(param.deprecatedDescription));
            }
        }
        addConstraints(arraySchema, param);
        addAllowedValues(arraySchema, param);

        RestMethodData.ParameterInfo valueType = param != null && !param.nestedParameters.isEmpty()
                                                 ? param.nestedParameters.get(0)
                                                 : null;

        TypeMirror collectionType = type instanceof ArrayType ? type : getExtendedCollectionType(type, options.environment);
        List<? extends TypeMirror> collectionTypeArguments = collectionType instanceof DeclaredType declaredType
                ? declaredType.getTypeArguments()
                : List.of();
        TypeMirror fallbackValue = type instanceof ArrayType
                                   ? ((ArrayType) type).getComponentType()
                                   : collectionTypeArguments.isEmpty() ? null : collectionTypeArguments.get(0);

        TypeMirror valueTypeMirror = valueType != null
                                     ? valueType.entityClass
                                     : fallbackValue;

        if (valueTypeMirror == null) {
            arraySchema.items(new Schema());
        } else if (isCollectionType(valueTypeMirror)) {
            arraySchema.items(processArrayType(valueType, valueTypeMirror, parameterUsecaseValues, parent, methodData,
                    skipEnhance, components, isRequest));
        } else if (isMapType(valueTypeMirror)) {
            arraySchema.items(processMapType(valueType, valueTypeMirror, parameterUsecaseValues, parent, methodData,
                    skipEnhance, components, isRequest));
        } else if (valueType != null && asElement(valueTypeMirror, options.environment) != null && !valueTypeMirror.getKind().isPrimitive()
                && !getQualifiedName(valueTypeMirror, options.environment).startsWith("java.lang") && !isEnum(valueTypeMirror, options.environment)) {
            arraySchema.items(toSchema(valueType, valueTypeMirror, parameterUsecaseValues, parent, methodData,
                    skipEnhance, components, isRequest));
        } else {
            arraySchema.items(getSimpleSchema(valueType, valueTypeMirror));
        }

        arraySchema.addExtension("x-java-type-expandable",
                arraySchema.getItems() != null && valueTypeMirror != null && valueTypeMirror.getKind() != TypeKind.BYTE);

        return arraySchema;
    }

    private Schema getSimpleSchema(RestMethodData.ParameterInfo param, TypeMirror type) {
        Schema schema = new Schema();
        schema.addExtension("x-java-type", getSimpleTypeName(type, options.environment));
        schema.addExtension("x-java-type-expandable", false);
        schema.type(getOpenApiTypeString(type, options.environment));
        if (param != null) {
            schema.addExtension("x-java-type-required", param.isRequired());
            schema.description(expand(param.description));
            schema.deprecated(param.deprecated);
            if (!StringUtils.isBlank(param.deprecatedDescription)) {
                schema.addExtension("x-deprecated-description", expand(param.deprecatedDescription));
            }
        }
        addConstraints(schema, param);
        addAllowedValues(schema, param);

        if (isEnum(type, options.environment)) {
            schema.setEnum(getEnumValuesAsList(type, options.environment).stream().map(ev -> ev.getSimpleName().toString())
                    .collect(Collectors.toList()));
        }


        return schema;
    }

    private void addAllowedValues(Schema schema, RestMethodData.ParameterInfo param) {
        addAllowedValues(schema, param, "x-allowed-values");
    }

    private void addAllowedMapKeyValues(Schema schema, RestMethodData.ParameterInfo param) {
        addAllowedValues(schema, param, "x-allowed-key-values");
    }

    private void addAllowedValues(Schema schema, RestMethodData.ParameterInfo param, String extensionName) {
        if (param == null) {
            return;
        }

        if (!param.allowedValues.isEmpty()) {
            List<Map<String, String>> allowedValueList = new ArrayList<>();
            param.allowedValues.forEach(allowedValue -> {
                HashMap<String, String> allowedValueMap = new HashMap<>();
                allowedValueMap.put("value", allowedValue.value);
                allowedValueMap.put("valueHint", allowedValue.valueHint);
                allowedValueList.add(allowedValueMap);
            });

            schema.addExtension(extensionName, allowedValueList);
        }
    }

    private void addConstraints(Schema schema, RestMethodData.ParameterInfo param) {
        if (param == null || param.constraints == null || param.constraints.isEmpty()) {
            return;
        }

        List<String> patterns = new ArrayList<>();
        param.constraints.forEach((name, constraint) -> {
            switch (name) {
                case "Pattern":
                    Optional.ofNullable(constraint.get("regexp")).ifPresent(patterns::add);
                    break;
                case "Size":
                    if (isMapType(param.entityClass)) {
                        getInteger(constraint, "min").ifPresent(schema::minProperties);
                        getInteger(constraint, "max").ifPresent(schema::maxProperties);
                    } else if (isCollectionType(param.entityClass)) {
                        getInteger(constraint, "min").ifPresent(schema::minItems);
                        getInteger(constraint, "max").ifPresent(schema::maxItems);
                    } else {
                        getInteger(constraint, "min").ifPresent(schema::minLength);
                        getInteger(constraint, "max").ifPresent(schema::maxLength);
                    }
                    break;
                case "NotEmpty":
                    if (isMapType(param.entityClass)) {
                        schema.minProperties(1);
                    } else if (isCollectionType(param.entityClass) || param.entityClass.getKind() == TypeKind.ARRAY) {
                        schema.minItems(1);
                    } else {
                        schema.minLength(1);
                    }
                    break;
                case "NotBlank":
                    patterns.add(".*\\S.*");
                    break;
                case "Email":
                    schema.format("email");
                    break;
                case "AssertTrue":
                    schema.setEnum(List.of(true));
                    break;
                case "AssertFalse":
                    schema.setEnum(List.of(false));
                    break;
                case "DecimalMin":
                    getDecimal(constraint, "value").ifPresent(value -> {
                        if (Boolean.parseBoolean(constraint.getOrDefault("inclusive", "true"))) {
                            schema.minimum(value);
                        } else {
                            schema.minimum(value).exclusiveMinimum(true);
                        }
                    });
                    break;
                case "DecimalMax":
                    getDecimal(constraint, "value").ifPresent(value -> {
                        if (Boolean.parseBoolean(constraint.getOrDefault("inclusive", "true"))) {
                            schema.maximum(value);
                        } else {
                            schema.maximum(value).exclusiveMaximum(true);
                        }
                    });
                    break;
                case "Min":
                    getBigDecimal(constraint, "value").ifPresent(schema::minimum);
                    break;
                case "Max":
                    getBigDecimal(constraint, "value").ifPresent(schema::maximum);
                    break;
                case "Positive":
                    schema.minimum(BigDecimal.ONE);
                    break;
                case "PositiveOrZero":
                    schema.minimum(BigDecimal.ZERO);
                    break;
                case "Negative":
                    schema.maximum(new BigDecimal(-1));
                    break;
                case "NegativeOrZero":
                    schema.maximum(BigDecimal.ZERO);
                    break;
                default:
            }
        });

        if (patterns.size() == 1) {
            schema.pattern(patterns.get(0));
        } else {
            patterns.forEach(pattern -> {
                Schema patternSchema = new Schema();
                patternSchema.pattern(pattern);
                schema.addAllOfItem(patternSchema);
            });
        }

        if (param.constraints.containsKey("NotBlank")) {
            schema.addExtension("x-java-validation-constraints", List.of("NotBlank"));
        }
    }

    private boolean isNonNullConstraint(RestMethodData.ParameterInfo param) {
        return param.constraints != null
                && (param.constraints.containsKey("NotNull")
                || param.constraints.containsKey("NotEmpty")
                || param.constraints.containsKey("NotBlank"));
    }

    private Optional<BigDecimal> getBigDecimal(Map<String, String> map, String key) {
        return getInteger(map, key).map(BigDecimal::valueOf);
    }

    private Optional<BigDecimal> getDecimal(Map<String, String> map, String key) {
        return Optional.ofNullable(map.get(key)).map(BigDecimal::new);
    }

    private Optional<Integer> getInteger(Map<String, String> map, String key) {
        return Optional.ofNullable(map.get(key)).map(Integer::parseInt);
    }

}
