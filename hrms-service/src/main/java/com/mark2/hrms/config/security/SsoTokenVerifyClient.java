package com.mark2.hrms.config.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Service
@Slf4j
public class SsoTokenVerifyClient {

    private final RestClient restClient;

    public SsoTokenVerifyClient(@Value("${sso.backend:http://auth-service:8090}") String ssoBackendUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(ssoBackendUrl)
                .build();
    }

    public SsoTokenVerifyResponse verifyToken(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            return null;
        }
        try {
            SsoTokenVerifyResponse.Wrapper wrapper = restClient.post()
                    .uri("/api/sso/token/verify")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(SsoTokenVerifyResponse.Wrapper.class);
            return wrapper != null ? wrapper.getData() : null;
        } catch (HttpClientErrorException.Unauthorized ex) {
            log.warn("SSO token rejected as unauthorized");
            return null;
        } catch (Exception ex) {
            log.warn("SSO token verification failed: {}", ex.getMessage());
            return null;
        }
    }
}
