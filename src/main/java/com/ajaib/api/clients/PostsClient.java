package com.ajaib.api.clients;

import com.ajaib.api.config.ApiConfig;
import com.ajaib.api.models.Post;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.type.LogicalType;
import io.restassured.RestAssured;
import io.restassured.response.Response;

import java.net.HttpURLConnection;
import java.util.List;

/**
 * API client for JSONPlaceholder /posts with strict JSON parsing that rejects
 * empty bodies, malformed syntax, unknown properties, duplicate keys, and scalar coercions.
 */
public class PostsClient {

    private static final String HTTP_GET = "GET ";
    private static final TypeReference<List<Post>> POST_LIST_TYPE = new TypeReference<List<Post>>() {
    };

    private final ObjectMapper strictObjectMapper;

    public PostsClient() {
        this.strictObjectMapper = createStrictObjectMapper();
    }

    public static ObjectMapper createStrictObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
        mapper.enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        mapper.enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY);

        mapper.coercionConfigFor(LogicalType.Integer)
                .setCoercion(CoercionInputShape.EmptyString, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.String, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail);

        mapper.coercionConfigFor(LogicalType.Textual)
                .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail);

        return mapper;
    }

    public Response getAllPostsResponse() {
        return RestAssured.given()
                .spec(ApiConfig.getRequestSpec())
                .when()
                .get(ApiConfig.POSTS_PATH);
    }

    public Response getPostsByUserIdResponse(int userId) {
        return RestAssured.given()
                .spec(ApiConfig.getRequestSpec())
                .queryParam(ApiConfig.USER_ID_QUERY_PARAM, userId)
                .when()
                .get(ApiConfig.POSTS_PATH);
    }

    public List<Post> parsePostsStrict(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            throw new IllegalArgumentException("Response body must not be null or empty");
        }

        try {
            JsonNode root = strictObjectMapper.readTree(rawJson);
            if (root == null || !root.isArray()) {
                throw new IllegalArgumentException(
                        "Expected a JSON array response, but received: "
                                + (root == null ? "null" : root.getNodeType())
                );
            }
            return strictObjectMapper.readValue(rawJson, POST_LIST_TYPE);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException(
                    "Failed to parse posts JSON payload (malformed JSON or invalid field type): "
                            + e.getOriginalMessage(),
                    e
            );
        }
    }

    public List<Post> getAllPosts() {
        return parseOkResponse(getAllPostsResponse(), HTTP_GET + ApiConfig.POSTS_PATH);
    }

    public List<Post> getPostsByUserId(int userId) {
        String endpoint = HTTP_GET + ApiConfig.POSTS_PATH + "?" + ApiConfig.USER_ID_QUERY_PARAM + "=" + userId;
        return parseOkResponse(getPostsByUserIdResponse(userId), endpoint);
    }

    private List<Post> parseOkResponse(Response response, String endpointLabel) {
        int statusCode = response.getStatusCode();
        if (statusCode != HttpURLConnection.HTTP_OK) {
            throw new IllegalStateException(
                    endpointLabel + " returned unexpected HTTP status " + statusCode
            );
        }
        return parsePostsStrict(response.asString());
    }
}
