package com.ajaib.api.tests;

import com.ajaib.api.assertions.PostsAssertions;
import com.ajaib.api.clients.PostsClient;
import com.ajaib.api.config.TestGroups;
import com.ajaib.api.listeners.RetryAnalyzer;
import com.ajaib.api.listeners.RetryListener;
import com.ajaib.api.models.Post;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;
import org.testng.internal.annotations.DisabledRetryAnalyzer;
import org.testng.internal.annotations.TestAnnotation;

import java.util.ArrayList;
import java.util.List;

/**
 * Offline negative and edge-case validation suite (EC-01 to EC-19) verifying strict parsing,
 * schema enforcement, SoftAssert diagnostics, business-rule checks, and RetryAnalyzer bounds.
 */
public class PostsEdgeCaseTest {

    private static final String DP_MALFORMED_PAYLOADS = "malformedOrUnparseablePayloads";
    private static final String DP_INVALID_FIELD_PAYLOADS = "invalidFieldPayloads";

    private static final String TOKEN_USER_ID = "'" + Post.FIELD_USER_ID + "'";
    private static final String TOKEN_ID = "'" + Post.FIELD_ID + "'";
    private static final String TOKEN_TITLE = "'" + Post.FIELD_TITLE + "'";
    private static final String TOKEN_BODY = "'" + Post.FIELD_BODY + "'";

    private static final String VALID_TITLE_JSON = "\"valid title\"";
    private static final String VALID_BODY_JSON = "\"valid body\"";
    private static final String SAMPLE_TITLE = "Duplicate Title";
    private static final String SAMPLE_BODY = "Duplicate Body";

    private static final int STANDARD_USER_COUNT = 10;
    private static final int EXPECTED_POSTS_PER_USER = 10;
    private static final int BELOW_MIN_USER_COUNT = 9;
    private static final int TARGET_USER_ID = 1;
    private static final int EXTRA_POST_USER_ID = 2;
    private static final int EXTRA_POST_ID = 101;
    private static final int CORRUPTED_RECORD_INDEX = 42;
    private static final int CORRUPTED_RECORD_USER_ID = 5;
    private static final int FIRST_RECORD_INDEX = 0;

    private PostsClient postsClient;

    @BeforeClass(alwaysRun = true)
    public void setUp() {
        this.postsClient = new PostsClient();
    }

    @DataProvider(name = DP_MALFORMED_PAYLOADS)
    public Object[][] malformedOrUnparseablePayloads() {
        return new Object[][]{
                {"EC-01: Malformed JSON with empty value on id (\"id\": ,)", postArrayJson("1", "", VALID_TITLE_JSON, VALID_BODY_JSON)},
                {"EC-02a: Malformed JSON with empty value on body (\"body\": )", postArrayJson("1", "1", VALID_TITLE_JSON, "")},
                {"EC-02b: Malformed JSON with empty value on title (\"title\": ,)", postArrayJson("1", "1", "", VALID_BODY_JSON)},
                {"EC-02c: Malformed JSON with empty value on userId (\"userId\": ,)", postArrayJson("", "1", VALID_TITLE_JSON, VALID_BODY_JSON)},
                {"EC-04a: Empty string for integer id (\"id\": \"\")", postArrayJson("1", "\"\"", VALID_TITLE_JSON, VALID_BODY_JSON)},
                {"EC-04b: Stringified integer for id (\"id\": \"1\")", postArrayJson("1", "\"1\"", VALID_TITLE_JSON, VALID_BODY_JSON)},
                {"EC-04c: Non-numeric string for userId (\"userId\": \"abc\")", postArrayJson("\"abc\"", "1", VALID_TITLE_JSON, VALID_BODY_JSON)},
                {"EC-14a: Completely empty HTTP response body (\"\")", ""},
                {"EC-14b: Whitespace-only HTTP response body", "   \n\t  "}
        };
    }

    @Test(
            groups = {TestGroups.EDGE_CASE},
            dataProvider = DP_MALFORMED_PAYLOADS,
            description = "EC-01, EC-02, EC-04, EC-14: Verify malformed JSON, invalid scalar types, and empty bodies are rejected"
    )
    public void verifyMalformedOrUnparseablePayloadsAreRejected(String caseName, String rawJson) {
        IllegalArgumentException parseError = Assert.expectThrows(
                IllegalArgumentException.class,
                () -> postsClient.parsePostsStrict(rawJson)
        );
        SoftAssert softAssert = new SoftAssert();
        softAssert.assertNotNull(parseError.getMessage(), caseName + " -> expected descriptive parse error");
        Throwable schemaError = Assert.expectThrows(
                Throwable.class,
                () -> PostsAssertions.assertMatchesPostsSchema(rawJson)
        );
        softAssert.assertNotNull(schemaError, caseName + " -> expected JSON schema rejection");
        softAssert.assertAll();
    }

    @DataProvider(name = DP_INVALID_FIELD_PAYLOADS)
    public Object[][] invalidFieldPayloads() {
        return new Object[][]{
                {"EC-03: Null id", postArrayJson("1", "null", VALID_TITLE_JSON, VALID_BODY_JSON), new String[]{TOKEN_ID}},
                {"EC-05: Non-positive userId (0) and id (-1)", postArrayJson("0", "-1", VALID_TITLE_JSON, VALID_BODY_JSON), new String[]{TOKEN_USER_ID, TOKEN_ID}},
                {"EC-06a: Empty body string (\"\")", postArrayJson("1", "1", VALID_TITLE_JSON, "\"\""), new String[]{TOKEN_BODY}},
                {"EC-06b: Whitespace-only body", postArrayJson("1", "1", VALID_TITLE_JSON, "\"   \\n\\t  \""), new String[]{TOKEN_BODY}},
                {"EC-07: Null body", postArrayJson("1", "1", VALID_TITLE_JSON, "null"), new String[]{TOKEN_BODY}},
                {"EC-08a: Whitespace-only title", postArrayJson("1", "1", "\"   \"", VALID_BODY_JSON), new String[]{TOKEN_TITLE}},
                {"EC-08b: Empty title string (\"\")", postArrayJson("1", "1", "\"\"", VALID_BODY_JSON), new String[]{TOKEN_TITLE}},
                {"EC-08c: Null title", postArrayJson("1", "1", "null", VALID_BODY_JSON), new String[]{TOKEN_TITLE}},
                {"EC-09: Missing userId key", "[{\"id\": 1, \"title\": \"valid title\", \"body\": \"valid body\"}]", new String[]{TOKEN_USER_ID}},
                {"EC-10: Missing required id and body keys", "[{\"userId\": 1, \"title\": \"valid title\"}]", new String[]{TOKEN_ID, TOKEN_BODY}},
                {"EC-11: All fields empty or null in a record", postArrayJson("null", "null", "\"\"", "\"\""), new String[]{TOKEN_USER_ID, TOKEN_ID, TOKEN_TITLE, TOKEN_BODY}},
                {"EC-12: Empty JSON object record ([{}])", "[{}]", new String[]{TOKEN_USER_ID, TOKEN_ID, TOKEN_TITLE, TOKEN_BODY}},
                {"EC-13: Empty JSON response array ([])", "[]", new String[]{"must not be empty"}}
        };
    }

    @Test(
            groups = {TestGroups.EDGE_CASE},
            dataProvider = DP_INVALID_FIELD_PAYLOADS,
            description = "EC-03, EC-05 to EC-13: Verify empty, null, whitespace, missing, and non-positive fields fail both field and schema checks"
    )
    public void verifyInvalidOrEmptyFieldPayloadsFailValidation(
            String caseName,
            String rawJson,
            String[] expectedFailureTokens
    ) {
        List<Post> parsedPosts = postsClient.parsePostsStrict(rawJson);

        assertAssertionErrorContains(
                caseName,
                () -> PostsAssertions.assertAllPostsHaveValidRequiredFields(parsedPosts),
                expectedFailureTokens
        );
        Assert.expectThrows(AssertionError.class, () -> PostsAssertions.assertMatchesPostsSchema(rawJson));
    }

    @Test(
            groups = {TestGroups.EDGE_CASE},
            description = "EC-09 (grouping safety): Verify null/missing userId fails cleanly without NullPointerException"
    )
    public void verifyNullUserIdDoesNotThrowNullPointerExceptionOnGrouping() {
        List<Post> posts = postsClient.parsePostsStrict(
                "[{\"id\": 1, \"title\": \"valid title\", \"body\": \"valid body\"}]"
        );
        String expectedToken = TOKEN_USER_ID + " must be non-null";

        assertAssertionErrorContains(
                "EC-09 exact count check",
                () -> PostsAssertions.assertEachUserHasExactPostCount(posts, EXPECTED_POSTS_PER_USER),
                expectedToken
        );
        assertAssertionErrorContains(
                "EC-09 min users check",
                () -> PostsAssertions.assertMinimumDistinctUsers(posts, STANDARD_USER_COUNT),
                expectedToken
        );
    }

    @Test(
            groups = {TestGroups.EDGE_CASE},
            description = "EC-15: Verify a single bad record mixed among valid records fails and pinpoints the exact offending index"
    )
    public void verifySingleBadRecordAmongValidRecordsPinpointsIndex() {
        List<Post> posts = buildValidDataset(STANDARD_USER_COUNT, EXPECTED_POSTS_PER_USER);
        posts.set(CORRUPTED_RECORD_INDEX, new Post(CORRUPTED_RECORD_USER_ID, null, "valid title 42", ""));

        assertAssertionErrorContains(
                "EC-15 mixed bad record",
                () -> PostsAssertions.assertAllPostsHaveValidRequiredFields(posts),
                "record[" + CORRUPTED_RECORD_INDEX + "]",
                TOKEN_ID,
                TOKEN_BODY
        );
    }

    @Test(
            groups = {TestGroups.EDGE_CASE},
            description = "EC-16: Verify duplicate id, title, body, and full records within userId = 1 are caught and reported"
    )
    public void verifyDuplicatePostsForUserIdOneAreDetected() {
        List<Post> posts = new ArrayList<>();
        posts.add(new Post(TARGET_USER_ID, 1, SAMPLE_TITLE, SAMPLE_BODY));
        posts.add(new Post(TARGET_USER_ID, 1, SAMPLE_TITLE, SAMPLE_BODY));
        posts.add(new Post(TARGET_USER_ID, 2, "Unique Title", "Unique Body"));

        assertAssertionErrorContains(
                "EC-16 duplicate posts",
                () -> PostsAssertions.assertUserDuplicationRules(posts, TARGET_USER_ID),
                "Duplicate " + TOKEN_ID,
                "Duplicate " + TOKEN_TITLE,
                "Duplicate " + TOKEN_BODY,
                "Duplicate full Post records"
        );
    }

    @Test(
            groups = {TestGroups.EDGE_CASE},
            description = "EC-17: Verify users with != 10 posts (9 and 11) are all reported by SoftAssert"
    )
    public void verifyUserWithIncorrectPostCountIsDetected() {
        List<Post> posts = buildValidDataset(STANDARD_USER_COUNT, EXPECTED_POSTS_PER_USER);
        posts.remove(FIRST_RECORD_INDEX);
        posts.add(new Post(EXTRA_POST_USER_ID, EXTRA_POST_ID, "Extra title", "Extra body"));

        assertAssertionErrorContains(
                "EC-17 post count mismatch",
                () -> PostsAssertions.assertEachUserHasExactPostCount(posts, EXPECTED_POSTS_PER_USER),
                "[" + Post.FIELD_USER_ID + "=" + TARGET_USER_ID + "] Expected exactly 10 posts, but found 9",
                "[" + Post.FIELD_USER_ID + "=" + EXTRA_POST_USER_ID + "] Expected exactly 10 posts, but found 11"
        );
    }

    @Test(
            groups = {TestGroups.EDGE_CASE},
            description = "EC-18: Verify fewer than 10 distinct users fails minimum-users assertion"
    )
    public void verifyFewerThanMinimumDistinctUsersIsDetected() {
        List<Post> posts = buildValidDataset(BELOW_MIN_USER_COUNT, EXPECTED_POSTS_PER_USER);

        assertAssertionErrorContains(
                "EC-18 fewer than min users",
                () -> PostsAssertions.assertMinimumDistinctUsers(posts, STANDARD_USER_COUNT),
                "at least " + STANDARD_USER_COUNT + " distinct users, but found " + BELOW_MIN_USER_COUNT
        );
    }

    @Test(
            groups = {TestGroups.EDGE_CASE},
            description = "EC-19: Verify RetryAnalyzer retries max 3 times immediately and RetryListener targets regression tests only"
    )
    public void verifyRetryAnalyzerMaxRetriesAndListenerScope() {
        RetryAnalyzer analyzer = new RetryAnalyzer();
        SoftAssert softAssert = new SoftAssert();

        for (int attempt = 1; attempt <= RetryAnalyzer.MAX_RETRY_COUNT; attempt++) {
            softAssert.assertTrue(analyzer.retry(null), "Expected retry #" + attempt + " to return true");
        }
        softAssert.assertFalse(analyzer.retry(null), "Expected retry to stop after MAX_RETRY_COUNT");
        softAssert.assertEquals(analyzer.getRetryCount(), RetryAnalyzer.MAX_RETRY_COUNT, "Unexpected retry count");

        RetryListener listener = new RetryListener();

        TestAnnotation regressionAnnotation = new TestAnnotation();
        regressionAnnotation.setGroups(new String[]{TestGroups.REGRESSION});
        regressionAnnotation.setRetryAnalyzer(DisabledRetryAnalyzer.class);
        listener.transform(regressionAnnotation, PostsApiTest.class, null, null);
        softAssert.assertEquals(
                regressionAnnotation.getRetryAnalyzerClass(),
                RetryAnalyzer.class,
                "Expected RetryListener to attach RetryAnalyzer to regression tests"
        );

        TestAnnotation edgeCaseAnnotation = new TestAnnotation();
        edgeCaseAnnotation.setGroups(new String[]{TestGroups.EDGE_CASE});
        listener.transform(edgeCaseAnnotation, PostsEdgeCaseTest.class, null, null);
        softAssert.assertNotEquals(
                edgeCaseAnnotation.getRetryAnalyzerClass(),
                RetryAnalyzer.class,
                "Expected RetryListener not to attach RetryAnalyzer to offline edge-case tests"
        );

        softAssert.assertAll();
    }

    private static void assertAssertionErrorContains(
            String context,
            Assert.ThrowingRunnable action,
            String... expectedTokens
    ) {
        AssertionError error = Assert.expectThrows(AssertionError.class, action);
        String message = error.getMessage();
        SoftAssert softAssert = new SoftAssert();
        for (String token : expectedTokens) {
            softAssert.assertTrue(
                    message != null && message.contains(token),
                    context + " -> expected failure message to contain [" + token + "], but was:\n" + message
            );
        }
        softAssert.assertAll();
    }

    private static String postArrayJson(String userId, String id, String title, String body) {
        return "[{\"" + Post.FIELD_USER_ID + "\": " + userId
                + ", \"" + Post.FIELD_ID + "\": " + id
                + ", \"" + Post.FIELD_TITLE + "\": " + title
                + ", \"" + Post.FIELD_BODY + "\": " + body + "}]";
    }

    private static List<Post> buildValidDataset(int userCount, int postsPerUser) {
        List<Post> posts = new ArrayList<>();
        int nextId = 1;
        for (int userId = 1; userId <= userCount; userId++) {
            for (int postIndex = 1; postIndex <= postsPerUser; postIndex++) {
                posts.add(new Post(
                        userId,
                        nextId,
                        "Title " + nextId + " for user " + userId,
                        "Body line 1 for post " + nextId + "\nBody line 2"
                ));
                nextId++;
            }
        }
        return posts;
    }
}
