package com.stardust.assistant.notification;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.Notification;
import com.stardust.assistant.settings.fcm.FcmSettings;
import com.stardust.assistant.settings.fcm.FcmSettingsRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
@Slf4j
public class FcmPushService {

    private final DeviceTokenRepository deviceTokenRepository;
    private final FcmSettingsRepository fcmSettingsRepository;

    @Value("${firebase.credentials.path:classpath:firebase-service-account.json}")
    private Resource credentialsResource;

    private volatile boolean initialized;

    public FcmPushService(DeviceTokenRepository deviceTokenRepository,
                          FcmSettingsRepository fcmSettingsRepository) {
        this.deviceTokenRepository = deviceTokenRepository;
        this.fcmSettingsRepository = fcmSettingsRepository;
    }

    @PostConstruct
    void init() {
        fcmSettingsRepository.findById(1L).ifPresent(this::reloadFromSettings);
        if (!initialized) {
            initFromClasspathFile();
        }
    }

    public boolean reloadFromSettings(FcmSettings settings) {
        if (settings == null || !settings.isEnabled()) {
            initialized = false;
            return false;
        }
        if (settings.getServiceAccountJson() == null || settings.getServiceAccountJson().isBlank()) {
            initialized = false;
            return false;
        }
        try {
            byte[] bytes = settings.getServiceAccountJson().getBytes(StandardCharsets.UTF_8);
            return initFromStream(new ByteArrayInputStream(bytes), "database");
        } catch (Exception e) {
            log.warn("FCM reload from settings failed: {}", e.getMessage());
            initialized = false;
            return false;
        }
    }

    private void initFromClasspathFile() {
        try {
            if (!credentialsResource.exists()) {
                log.warn("Firebase credentials not found at {} — configure FCM in Connections page",
                    credentialsResource);
                return;
            }
            try (InputStream stream = credentialsResource.getInputStream()) {
                initFromStream(stream, "classpath");
            }
        } catch (Exception e) {
            log.warn("Firebase FCM init failed: {} — web push disabled", e.getMessage());
        }
    }

    private boolean initFromStream(InputStream stream, String source) throws Exception {
        FirebaseOptions options = FirebaseOptions.builder()
            .setCredentials(GoogleCredentials.fromStream(stream))
            .build();
        synchronized (FcmPushService.class) {
            if (!FirebaseApp.getApps().isEmpty()) {
                FirebaseApp.getInstance().delete();
            }
            FirebaseApp.initializeApp(options);
        }
        initialized = true;
        log.info("Firebase FCM initialized from {}", source);
        return true;
    }

    public boolean isAvailable() {
        return initialized;
    }

    public void sendToAllDevices(String title, String body) {
        if (!initialized) {
            log.debug("FCM not initialized — skipping push");
            return;
        }

        List<DeviceToken> tokens = deviceTokenRepository.findByActiveTrue();
        for (DeviceToken dt : tokens) {
            sendToToken(dt.getToken(), title, body);
        }
    }

    public void sendToToken(String token, String title, String body) {
        if (!initialized || token == null || token.isBlank()) return;

        try {
            Message message = Message.builder()
                .setToken(token)
                .setNotification(Notification.builder().setTitle(title).setBody(body).build())
                .build();
            FirebaseMessaging.getInstance().send(message);
            deviceTokenRepository.findByToken(token).ifPresent(dt -> {
                dt.setLastUsedAt(java.time.LocalDateTime.now());
                deviceTokenRepository.save(dt);
            });
            log.info("FCM push sent: {}", title);
        } catch (Exception e) {
            log.warn("FCM push failed for token {}: {}", token.substring(0, Math.min(12, token.length())), e.getMessage());
        }
    }
}
