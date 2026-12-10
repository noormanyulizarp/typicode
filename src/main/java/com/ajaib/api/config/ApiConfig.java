package com.ajaib.api.config;

import io.restassured.builder.RequestSpecBuilder;
import io.restassured.config.HttpClientConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

/**
 * Central API configuration and factory for per-request RestAssured specifications.
 */
public final class ApiConfig {

    public static final String BASE_URI_PROPERTY = "base.uri";
    public static final String DEFAULT_BASE_URI = "https://jsonplaceholder.typicode.com";
    public static final String BASE_URI = System.getProperty(BASE_URI_PROPERTY, DEFAULT_BASE_URI);

    public static final String POSTS_PATH = "/posts";
    public static final String USER_ID_QUERY_PARAM = "userId";

    public static final int CONNECT_TIMEOUT_MS = 5_000;
    public static final int SOCKET_TIMEOUT_MS = 10_000;

    private static final String HTTP_CONNECTION_TIMEOUT_PARAM = "http.connection.timeout";
    private static final String HTTP_SOCKET_TIMEOUT_PARAM = "http.socket.timeout";

    private ApiConfig() {
    }

    public static RequestSpecification getRequestSpec() {
        RestAssuredConfig timeoutConfig = RestAssuredConfig.config()
                .httpClient(HttpClientConfig.httpClientConfig()
                        .setParam(HTTP_CONNECTION_TIMEOUT_PARAM, CONNECT_TIMEOUT_MS)
                        .setParam(HTTP_SOCKET_TIMEOUT_PARAM, SOCKET_TIMEOUT_MS));

        return new RequestSpecBuilder()
                .setBaseUri(BASE_URI)
                .setAccept(ContentType.JSON)
                .setContentType(ContentType.JSON)
                .setConfig(timeoutConfig)
                .build();
    }
}
