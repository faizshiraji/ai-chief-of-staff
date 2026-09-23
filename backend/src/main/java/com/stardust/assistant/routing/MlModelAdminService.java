package com.stardust.assistant.routing;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class MlModelAdminService {

    private final MlModelRepository mlModelRepository;
    private final com.stardust.assistant.notification.NotificationService notificationService;

    @Value("${routing.ml.url:http://ml-sidecar:8091}")
    private String mlUrl;

    @Value("${routing.retrain.enabled:false}")
    private boolean retrainEnabled;

    @Value("${ML_TRAIN_TOKEN:}")
    private String trainToken;

    @Transactional
    public MlModel activate(String version) {
        MlModel model = mlModelRepository.findByVersion(version)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "model not found"));
        List<MlModel> all = mlModelRepository.findAll();
        for (MlModel m : all) {
            boolean on = m.getVersion().equals(version);
            if (m.isActive() != on) {
                m.setActive(on);
                mlModelRepository.save(m);
            }
        }
        model.setActive(true);
        return mlModelRepository.save(model);
    }

    public String triggerTrain() {
        try {
            OkHttpClient http = new OkHttpClient.Builder()
                .callTimeout(30, TimeUnit.MINUTES)
                .readTimeout(30, TimeUnit.MINUTES)
                .build();
            Request.Builder b = new Request.Builder()
                .url(trim(mlUrl) + "/train")
                .post(RequestBody.create("{}", MediaType.parse("application/json")));
            if (trainToken != null && !trainToken.isBlank()) {
                b.addHeader("X-Admin-Token", trainToken);
            }
            try (Response resp = http.newCall(b.build()).execute()) {
                String body = resp.body() != null ? resp.body().string() : "";
                if (!resp.isSuccessful()) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "train failed: " + body);
                }
                return body;
            }
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, e.getMessage());
        }
    }

    @Scheduled(cron = "${routing.retrain.cron:0 30 3 1 * *}")
    public void monthlyRetrain() {
        if (!retrainEnabled) return;
        try {
            String result = triggerTrain();
            log.info("Monthly ML retrain finished: {}", result);
            // Activation only if new model beats active — evaluated in sidecar metrics;
            // keep inactive by default; ops activates via admin endpoint after review.
            notificationService.sendCostAlert(
                "ML monthly retrain complete",
                "New model trained (active=false). Review metrics then POST /api/admin/ml-models/{version}/activate");
        } catch (Exception e) {
            log.warn("Monthly ML retrain failed: {}", e.toString());
            notificationService.sendCostAlert("ML monthly retrain failed", e.getMessage());
        }
    }

    private static String trim(String url) {
        if (url == null) return "";
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
