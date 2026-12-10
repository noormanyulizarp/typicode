package com.ajaib.api.models;

import java.util.Objects;

/**
 * POJO representing a post returned by GET /posts.
 * Uses wrapper Integer types so missing or null numeric fields are never defaulted to 0.
 */
public class Post {

    public static final String FIELD_USER_ID = "userId";
    public static final String FIELD_ID = "id";
    public static final String FIELD_TITLE = "title";
    public static final String FIELD_BODY = "body";

    private Integer userId;
    private Integer id;
    private String title;
    private String body;

    public Post() {
    }

    public Post(Integer userId, Integer id, String title, String body) {
        this.userId = userId;
        this.id = id;
        this.title = title;
        this.body = body;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Post other)) {
            return false;
        }
        return Objects.equals(userId, other.userId)
                && Objects.equals(id, other.id)
                && Objects.equals(title, other.title)
                && Objects.equals(body, other.body);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, id, title, body);
    }

    @Override
    public String toString() {
        return "Post{"
                + FIELD_USER_ID + "=" + userId
                + ", " + FIELD_ID + "=" + id
                + ", " + FIELD_TITLE + "='" + title + '\''
                + ", " + FIELD_BODY + "='" + body + '\''
                + '}';
    }
}
