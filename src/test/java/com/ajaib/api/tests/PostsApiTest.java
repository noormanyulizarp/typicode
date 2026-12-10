package com.ajaib.api.tests;

import com.ajaib.api.assertions.PostsAssertions;
import com.ajaib.api.clients.PostsClient;
import com.ajaib.api.config.TestGroups;
import com.ajaib.api.models.Post;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.util.List;

/**
 * Live BE API automation tests for JSONPlaceholder /posts (TC-01 to TC-05).
 */
public class PostsApiTest {

    private static final int TARGET_USER_ID = 1;
    private static final int EXPECTED_POSTS_PER_USER = 10;
    private static final int MINIMUM_DISTINCT_USERS = 10;

    private PostsClient postsClient;

    @BeforeClass(alwaysRun = true)
    public void setUp() {
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
        this.postsClient = new PostsClient();
    }

    @Test(
            groups = {TestGroups.SMOKE, TestGroups.REGRESSION},
            description = "TC-01: Verify GET /posts returns HTTP 200 JSON and all posts have non-empty required fields"
    )
    public void verifyAllPostsContainRequiredFields() {
        Response response = postsClient.getAllPostsResponse();
        PostsAssertions.assertHttpOkJson(response);

        List<Post> posts = postsClient.parsePostsStrict(response.asString());
        PostsAssertions.assertAllPostsHaveValidRequiredFields(posts);
    }

    @Test(
            groups = {TestGroups.REGRESSION},
            description = "TC-02: Verify duplication rules for userId = 1, global ID uniqueness, and GET /posts?userId=1 parity"
    )
    public void verifyNoDuplicatePostsForUserIdOne() {
        List<Post> allPosts = postsClient.getAllPosts();
        PostsAssertions.assertUserDuplicationRules(allPosts, TARGET_USER_ID);
        PostsAssertions.assertNoGlobalDuplicateIds(allPosts);

        List<Post> filteredPosts = postsClient.getPostsByUserId(TARGET_USER_ID);
        PostsAssertions.assertFilteredEndpointMatchesFullResponse(allPosts, filteredPosts, TARGET_USER_ID);
        PostsAssertions.assertUserDuplicationRules(filteredPosts, TARGET_USER_ID);
    }

    @Test(
            groups = {TestGroups.REGRESSION},
            description = "TC-03: Verify each user has submitted exactly 10 posts based on userId"
    )
    public void verifyEachUserHasExactlyTenPosts() {
        List<Post> posts = postsClient.getAllPosts();
        PostsAssertions.assertEachUserHasExactPostCount(posts, EXPECTED_POSTS_PER_USER);
    }

    @Test(
            groups = {TestGroups.SMOKE, TestGroups.REGRESSION},
            description = "TC-04: Verify API returns posts for at least 10 distinct users"
    )
    public void verifyMinimumTenUsersReturned() {
        List<Post> posts = postsClient.getAllPosts();
        PostsAssertions.assertMinimumDistinctUsers(posts, MINIMUM_DISTINCT_USERS);
    }

    @Test(
            groups = {TestGroups.SMOKE, TestGroups.REGRESSION},
            description = "TC-05: Verify GET /posts response conforms strictly to posts-schema.json"
    )
    public void verifyPostsResponseMatchesStrictJsonSchema() {
        Response response = postsClient.getAllPostsResponse();
        PostsAssertions.assertMatchesPostsSchema(response);
    }
}
