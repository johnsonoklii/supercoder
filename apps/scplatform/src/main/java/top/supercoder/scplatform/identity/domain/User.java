package top.supercoder.scplatform.identity.domain;

public record User(
    String id, String email, String displayName, String passwordHash, String createdAt) {}
