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
public class GoogleOAuth2Client {

    private static final String TOKEN_URL    = "https://oauth2.googleapis.com/token";
    private static final String USERINFO_URL = "https://www.googleapis.com/oauth2/v3/userinfo";

    private final OAuth2Config oAuth2Config;
    private final RestTemplate oAuth2RestTemplate;

    /**
     * Exchanges an authorization code for a Google access token.
     */
    public String exchangeCodeForToken(String code, String redirectUri) {
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("code", code);
        params.add("client_id", oAuth2Config.getGoogle().getClientId());
        params.add("client_secret", oAuth2Config.getGoogle().getClientSecret());
        params.add("redirect_uri", redirectUri);
        params.add("grant_type", "authorization_code");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        try {
            ResponseEntity<Map> response = oAuth2RestTemplate.exchange(
                    TOKEN_URL,
                    HttpMethod.POST,
                    new HttpEntity<>(params, headers),
                    Map.class
            );
            Map<?, ?> body = response.getBody();
            if (body == null || !body.containsKey("access_token")) {
                throw new BusinessException("Google did not return an access token",
                        "OAUTH2_TOKEN_ERROR", HttpStatus.BAD_GATEWAY);
            }
            return (String) body.get("access_token");
        } catch (RestClientException e) {
            log.error("Failed to exchange Google authorization code", e);
            throw new BusinessException("Failed to exchange Google authorization code",
                    "OAUTH2_TOKEN_ERROR", HttpStatus.BAD_GATEWAY);
        }
    }

    /**
     * Fetches the authenticated user's profile from Google.
     */
    public OAuth2UserInfo getUserInfo(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);

        try {
            ResponseEntity<Map> response = oAuth2RestTemplate.exchange(
                    USERINFO_URL,
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    Map.class
            );
            Map<?, ?> body = response.getBody();
            if (body == null) {
                throw new BusinessException("Empty response from Google userinfo",
                        "OAUTH2_USERINFO_ERROR", HttpStatus.BAD_GATEWAY);
            }
            return new OAuth2UserInfo(
                    (String) body.get("sub"),
                    (String) body.get("email"),
                    (String) body.get("name"),
                    (String) body.get("picture")
            );
        } catch (RestClientException e) {
            log.error("Failed to fetch Google user info", e);
            throw new BusinessException("Failed to fetch Google user info",
                    "OAUTH2_USERINFO_ERROR", HttpStatus.BAD_GATEWAY);
        }
    }
}
