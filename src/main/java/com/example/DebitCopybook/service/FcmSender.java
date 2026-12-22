package com.example.DebitCopybook.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ServiceAccountCredentials;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;

@Slf4j
@Service
public class FcmSender {

    public enum Result { SENT, INVALID_TOKEN, FAILED }

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();

    @Value("${firebase.service-account-base64:}")
    private String keyBase64;

    private GoogleCredentials credentials;
    private String projectId;

    public synchronized Result send(String token, String title, String body) {
        try {
            init();
            credentials.refreshIfExpired();

            String json = mapper.writeValueAsString(Map.of("message", Map.of(
                    "token", token,
                    "notification", Map.of("title", title, "body", body),
                    "android", Map.of("priority", "HIGH"))));

            HttpRequest request = HttpRequest.newBuilder(URI.create(
                            "https://fcm.googleapis.com/v1/projects/" + projectId + "/messages:send"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + credentials.getAccessToken().getTokenValue())
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) return Result.SENT;
            log.warn("FCM xətası {}: {}", response.statusCode(), response.body());
            return response.statusCode() == 404 && response.body().contains("UNREGISTERED")
                    ? Result.INVALID_TOKEN : Result.FAILED;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.FAILED;
        } catch (Exception e) {
            log.error("Bildiriş göndərilmədi: {}", e.getMessage());
            return Result.FAILED;
        }
    }

    private void init() throws Exception {
        if (credentials != null) return;
        if (keyBase64.isBlank()) {
            throw new IllegalStateException("FIREBASE_SERVICE_ACCOUNT_BASE64 boşdur");
        }
        ServiceAccountCredentials account = ServiceAccountCredentials.fromStream(
                new ByteArrayInputStream(Base64.getDecoder().decode(keyBase64.trim())));
        projectId = account.getProjectId();
        credentials = account.createScoped("https://www.googleapis.com/auth/firebase.messaging");
    }
}
