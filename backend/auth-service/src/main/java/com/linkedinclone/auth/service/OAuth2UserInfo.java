package com.linkedinclone.auth.service;

/**
 * Normalized user info returned by any OAuth2 provider.
 */
public record OAuth2UserInfo(
        String providerId,
        String email,
        String name,
        String avatarUrl
) {}
