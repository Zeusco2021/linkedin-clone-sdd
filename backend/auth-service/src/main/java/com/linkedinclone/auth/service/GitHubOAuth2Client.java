package com.linkedinclone.auth.service;

import com.linkedinclone.auth.config.OAuth2Config;
import com.linkedinclone.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class GitHubOAuth2Client {

    private static final String TOKEN_URL    = "https://github.com/login/oauth/access_token";
    private static final String USERINFO_URL = "https://api.github.com/user";

    private final OAuth2Config oAuth2Config;
    private final RestTemplate oAuth2RestTemplate;

    /**
     * Exchanges an authorization code for a GitHub access token.
     */
    public String exchangeCodeForToken(String code, String redirectUri) {
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("code", code);
        params.add("client_id", oAuth2Config.getGithub().getClientId());
        params.add("client_secret", oAuth2Config.getGithub().getClientSecret());
        params.add("redirect_uri", redirectUri);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));

        try {
            ResponseEntity<Map> response = oAuth2RestTemplate.exchange(
                    TOKEN_URL,
                    HttpMethod.POST,
                    new HttpEntity<>(params, headers),
                    Map.class
            );
            Map<?, ?> body = response.getBody();
            if (body == null || !body.containsKey("access_token")) {
                throw new BusinessException("GitHub did not return an access token",
                        "OAUTH2_TOKEN_ERROR", HttpStatus.BAD_GATEWAY);
            }
            return (String) body.get("access_token");
        } catch (RestClientException e) {
            log.error("Failed to exchange GitHub authorization code", e);
            throw new BusinessException("Failed to exchange GitHub authorization code",
                    "OAUTH2_TOKEN_ERROR", HttpStatus.BAD_GATEWAY);
        }
    }

    /**
     * Fetches the authenticated user's profile from GitHub.
     */
    public OAuth2UserInfo getUserInfo(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.set("X-GitHub-Api-Version", "2022-11-28");

        try {
            ResponseEntity<Map> response = oAuth2RestTemplate.exchange(
                    USERINFO_URL,
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    Map.class
            );
            Map<?, ?> body = response.getBody();
            if (body == null) {
                throw new BusinessException("Empty response from GitHub userinfo",
                        "OAUTH2_USERINFO_ERROR", HttpStatus.BAD_GATEWAY);
            }
            // GitHub may return null email if the user has it private
            String email = (String) body.get("email");
            if (email == null || email.isBlank()) {
                throw new BusinessException("GitHub account has no public email. Please make your email public or use another login method.",
                        "OAUTH2_NO_EMAIL", HttpStatus.BAD_REQUEST);
            }
            String name = (String) body.getOrDefault("name", body.get("login"));
            return new OAuth2UserInfo(
                    String.valueOf(body.get("id")),
                    email,
                    name,
                    (String) body.get("avatar_url")
            );
        } catch (RestClientException e) {
            log.error("Failed to fetch GitHub user info", e);
            throw new BusinessException("Failed to fetch GitHub user info",
                    "OAUTH2_USERINFO_ERROR", HttpStatus.BAD_GATEWAY);
        }
    }
}
