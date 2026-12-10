package com.ajaib.api.assertions;

import com.ajaib.api.config.ApiConfig;
import com.ajaib.api.models.Post;
import io.restassured.module.jsv.JsonSchemaValidator;
import io.restassured.response.Response;
import org.hamcrest.MatcherAssert;
import org.testng.Assert;
import org.testng.asserts.SoftAssert;

import java.net.HttpURLConnection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Reusable TestNG assertion helpers for /posts API contract, duplication,
 * per-user post count, distinct user count, and JSON Schema checks.
 */
public final class PostsAssertions {

    public static final String POSTS_SCHEMA_PATH = "schemas/posts-schema.json";

    private static final String JSON_CONTENT_TYPE = "application/json";
    private static final int MIN_VALID_ID = 1;
    private static final int MIN_MULTIPLE_POSTS = 2;

    private PostsAssertions() {
    }

    public static void assertHttpOkJson(Response response) {
        Assert.assertNotNull(response, "HTTP response must not be null");
        Assert.assertEquals(
                response.getStatusCode(),
                HttpURLConnection.HTTP_OK,
                "Expected HTTP 200 OK from " + ApiConfig.POSTS_PATH + " endpoint"
        );
        String contentType = response.getContentType();
        Assert.assertTrue(
                contentType != null && contentType.toLowerCase(Locale.ROOT).contains(JSON_CONTENT_TYPE),
                "Expected Content-Type to contain " + JSON_CONTENT_TYPE + ", but found: " + contentType
        );
        Assert.assertTrue(
                isNonBlank(response.asString()),
                "Expected non-empty HTTP response body"
        );
    }

    public static void assertMatchesPostsSchema(Response response) {
        assertHttpOkJson(response);
        response.then()
                .assertThat()
                .body(JsonSchemaValidator.matchesJsonSchemaInClasspath(POSTS_SCHEMA_PATH));
    }

    public static void assertMatchesPostsSchema(String rawJson) {
        Assert.assertTrue(isNonBlank(rawJson), "Raw JSON payload must not be null or empty");
        MatcherAssert.assertThat(
                "JSON payload does not match strict " + POSTS_SCHEMA_PATH,
                rawJson,
                JsonSchemaValidator.matchesJsonSchemaInClasspath(POSTS_SCHEMA_PATH)
        );
    }

    public static void assertAllPostsHaveValidRequiredFields(List<Post> posts) {
        assertNonEmptyPosts(posts, "Posts list");

        SoftAssert softAssert = new SoftAssert();
        for (int i = 0; i < posts.size(); i++) {
            Post post = posts.get(i);
            String prefix = "record[" + i + "]";
            if (post == null) {
                softAssert.fail(prefix + " must not be null");
                continue;
            }

            String context = prefix + " (" + Post.FIELD_USER_ID + "=" + post.getUserId()
                    + ", " + Post.FIELD_ID + "=" + post.getId() + ")";

            softAssert.assertTrue(
                    isPositive(post.getUserId()),
                    context + ": '" + Post.FIELD_USER_ID + "' must be non-null and >= " + MIN_VALID_ID
                            + ", but found " + post.getUserId()
            );
            softAssert.assertTrue(
                    isPositive(post.getId()),
                    context + ": '" + Post.FIELD_ID + "' must be non-null and >= " + MIN_VALID_ID
                            + ", but found " + post.getId()
            );
            softAssert.assertTrue(
                    isNonBlank(post.getTitle()),
                    context + ": '" + Post.FIELD_TITLE + "' must be non-null and non-blank, but found '"
                            + post.getTitle() + "'"
            );
            softAssert.assertTrue(
                    isNonBlank(post.getBody()),
                    context + ": '" + Post.FIELD_BODY + "' must be non-null and non-blank, but found '"
                            + post.getBody() + "'"
            );
        }
        softAssert.assertAll();
    }

    public static void assertUserDuplicationRules(List<Post> allPosts, int targetUserId) {
        assertNonEmptyPosts(allPosts, "Posts list");

        List<Post> userPosts = filterByUserId(allPosts, targetUserId);
        String userPrefix = "[" + Post.FIELD_USER_ID + "=" + targetUserId + "] ";

        Assert.assertFalse(
                userPosts.isEmpty(),
                userPrefix + "Expected posts for user, but found none"
        );

        SoftAssert softAssert = new SoftAssert();
        softAssert.assertTrue(
                userPosts.size() >= MIN_MULTIPLE_POSTS,
                userPrefix + "Expected at least " + MIN_MULTIPLE_POSTS + " posts, but found " + userPosts.size()
        );
        assertNoDuplicates(softAssert, userPosts, Post::getId, "'" + Post.FIELD_ID + "'", userPrefix);
        assertNoDuplicates(softAssert, userPosts, Post::getTitle, "'" + Post.FIELD_TITLE + "'", userPrefix);
        assertNoDuplicates(softAssert, userPosts, Post::getBody, "'" + Post.FIELD_BODY + "'", userPrefix);
        assertNoDuplicates(softAssert, userPosts, Function.identity(), "full Post records", userPrefix);
        softAssert.assertAll();
    }

    public static void assertNoGlobalDuplicateIds(List<Post> allPosts) {
        assertNonEmptyPosts(allPosts, "Posts list");

        SoftAssert softAssert = new SoftAssert();
        assertNoDuplicates(softAssert, allPosts, Post::getId, "'" + Post.FIELD_ID + "'", "[global] ");
        softAssert.assertAll();
    }

    public static void assertFilteredEndpointMatchesFullResponse(
            List<Post> allPosts,
            List<Post> filteredPosts,
            int targetUserId
    ) {
        String endpoint = "GET " + ApiConfig.POSTS_PATH + "?" + ApiConfig.USER_ID_QUERY_PARAM + "=" + targetUserId;
        assertNonEmptyPosts(filteredPosts, endpoint + " response");

        SoftAssert softAssert = new SoftAssert();
        for (int i = 0; i < filteredPosts.size(); i++) {
            softAssert.assertEquals(
                    filteredPosts.get(i).getUserId(),
                    Integer.valueOf(targetUserId),
                    endpoint + " record[" + i + "] had mismatched " + Post.FIELD_USER_ID
            );
        }

        List<Post> expectedSlice = filterByUserId(allPosts, targetUserId);
        softAssert.assertEquals(
                filteredPosts,
                expectedSlice,
                endpoint + " response did not match " + Post.FIELD_USER_ID + "=" + targetUserId
                        + " slice from GET " + ApiConfig.POSTS_PATH
        );
        softAssert.assertAll();
    }

    public static void assertEachUserHasExactPostCount(List<Post> posts, int expectedCount) {
        assertNonEmptyPosts(posts, "Posts list");
        assertAllUserIdsValid(posts);

        Map<Integer, List<Post>> postsByUser = posts.stream()
                .collect(Collectors.groupingBy(Post::getUserId, TreeMap::new, Collectors.toList()));

        Assert.assertFalse(postsByUser.isEmpty(), "Grouped posts by " + Post.FIELD_USER_ID + " must not be empty");

        SoftAssert softAssert = new SoftAssert();
        for (Map.Entry<Integer, List<Post>> entry : postsByUser.entrySet()) {
            int actualCount = entry.getValue().size();
            softAssert.assertEquals(
                    actualCount,
                    expectedCount,
                    "[" + Post.FIELD_USER_ID + "=" + entry.getKey() + "] Expected exactly "
                            + expectedCount + " posts, but found " + actualCount
            );
        }
        softAssert.assertAll();
    }

    public static void assertMinimumDistinctUsers(List<Post> posts, int minUsers) {
        assertNonEmptyPosts(posts, "Posts list");
        assertAllUserIdsValid(posts);

        Set<Integer> distinctUserIds = posts.stream()
                .map(Post::getUserId)
                .collect(Collectors.toCollection(TreeSet::new));

        SoftAssert softAssert = new SoftAssert();
        softAssert.assertTrue(
                distinctUserIds.size() >= minUsers,
                "Expected API to return posts for at least " + minUsers
                        + " distinct users, but found " + distinctUserIds.size()
                        + " (users: " + distinctUserIds + ")"
        );
        softAssert.assertAll();
    }

    private static void assertNonEmptyPosts(List<Post> posts, String label) {
        Assert.assertNotNull(posts, label + " must not be null");
        Assert.assertFalse(posts.isEmpty(), label + " must not be empty");
    }

    private static List<Post> filterByUserId(List<Post> posts, int targetUserId) {
        return posts.stream()
                .filter(Objects::nonNull)
                .filter(post -> Integer.valueOf(targetUserId).equals(post.getUserId()))
                .collect(Collectors.toList());
    }

    private static <T> void assertNoDuplicates(
            SoftAssert softAssert,
            List<Post> posts,
            Function<Post, T> extractor,
            String fieldLabel,
            String contextPrefix
    ) {
        Set<T> duplicates = findDuplicates(posts, extractor);
        softAssert.assertTrue(
                duplicates.isEmpty(),
                contextPrefix + "Duplicate " + fieldLabel + " values found: " + duplicates
        );
    }

    private static void assertAllUserIdsValid(List<Post> posts) {
        SoftAssert softAssert = new SoftAssert();
        for (int i = 0; i < posts.size(); i++) {
            Post post = posts.get(i);
            softAssert.assertNotNull(post, "record[" + i + "] must not be null");
            if (post != null) {
                softAssert.assertTrue(
                        isPositive(post.getUserId()),
                        "record[" + i + "] (" + Post.FIELD_ID + "=" + post.getId() + "): '"
                                + Post.FIELD_USER_ID + "' must be non-null and >= " + MIN_VALID_ID
                                + ", but found " + post.getUserId()
                );
            }
        }
        softAssert.assertAll();
    }

    private static <T> Set<T> findDuplicates(List<Post> posts, Function<Post, T> extractor) {
        Set<T> seen = new HashSet<>();
        Set<T> duplicates = new LinkedHashSet<>();
        for (Post post : posts) {
            T value = extractor.apply(post);
            if (!seen.add(value)) {
                duplicates.add(value);
            }
        }
        return duplicates;
    }

    private static boolean isPositive(Integer value) {
        return value != null && value >= MIN_VALID_ID;
    }

    private static boolean isNonBlank(String value) {
        return value != null && !value.isBlank();
    }
}
