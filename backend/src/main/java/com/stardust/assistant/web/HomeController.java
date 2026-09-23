package com.stardust.assistant.web;

import com.stardust.assistant.ai.DeferredAnalysisService;
import com.stardust.assistant.config.RedisHealthService;
import com.stardust.assistant.connector.exchange.ExchangeSettingsService;
import com.stardust.assistant.connector.jira.JiraSettingsService;
import com.stardust.assistant.notification.FcmPushService;
import com.stardust.assistant.notification.WhatsAppOutboundService;
import com.stardust.assistant.cost.CostTrackingService;
import com.stardust.assistant.settings.claude.ClaudeSettingsService;
import com.stardust.assistant.settings.reliability.ReliabilitySettingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Tag(name = "System", description = "Health and home page")
public class HomeController {

    private final ExchangeSettingsService exchangeSettingsService;
    private final JiraSettingsService jiraSettingsService;
    private final WhatsAppOutboundService whatsAppOutboundService;
    private final FcmPushService fcmPushService;
    private final DeferredAnalysisService deferredAnalysisService;
    private final RedisHealthService redisHealthService;
    private final ClaudeSettingsService claudeSettingsService;
    private final CostTrackingService costTrackingService;
    private final ReliabilitySettingsService reliabilitySettingsService;

    @Value("${app.redis.enabled:false}")
    private boolean redisEnabled;

    @GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
    public String home() {
        boolean connected = exchangeSettingsService.isConnected();
        String account = exchangeSettingsService.getAccountEmail();
        String exchangeStatus = connected
            ? "Connected (" + account + ")"
            : "Not configured — set up in dashboard Connections page";

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8"/>
              <title>AI Chief of Staff</title>
              <style>
                body { font-family: system-ui, sans-serif; max-width: 640px; margin: 48px auto; padding: 0 24px; color: #1a1a1a; }
                h1 { font-size: 1.5rem; margin-bottom: 0.25rem; }
                p.sub { color: #666; margin-top: 0; }
                .status { padding: 12px 16px; border-radius: 8px; margin: 24px 0; background: #f5f5f5; }
                .ok { color: #0a7; } .warn { color: #c60; }
                ul { line-height: 2; padding-left: 1.2rem; }
                a { color: #0066cc; }
                code { background: #eee; padding: 2px 6px; border-radius: 4px; font-size: 0.9em; }
              </style>
            </head>
            <body>
              <h1>AI Chief of Staff</h1>
              <p class="sub">Backend is running.</p>

              <div class="status">
                <strong>Exchange email:</strong>
                <span class="%s">%s</span>
              </div>

              <p><strong>Quick links</strong></p>
              <ul>
                <li><a href="/api/settings/exchange">Exchange settings (JSON)</a></li>
                <li><a href="/api/health">Health check (JSON)</a></li>
                <li><a href="/swagger-ui.html">API documentation (Swagger UI)</a></li>
              </ul>

              <p class="sub">Vue dashboard: run <code>npm run dev</code> in <code>frontend/</code> → <a href="http://localhost:5173">localhost:5173</a></p>
            </body>
            </html>
            """.formatted(connected ? "ok" : "warn", exchangeStatus);
    }

    @GetMapping("/api/health")
    @Operation(summary = "Health check", description = "Returns app status and connector health")
    public Map<String, Object> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "UP");
        body.put("exchangeConnected", exchangeSettingsService.isConnected());
        body.put("exchangeAccount", exchangeSettingsService.getAccountEmail());
        body.put("jiraConnected", jiraSettingsService.isConnected());

        body.put("claudeConfigured", claudeSettingsService.isConfigured());
        body.put("whatsappBridgeReachable", whatsAppOutboundService.isBridgeReachable());
        body.put("whatsappBridgeConnected", whatsAppOutboundService.isBridgeConnected());
        body.put("fcmAvailable", fcmPushService.isAvailable());
        body.put("redisEnabled", redisEnabled);
        body.put("redisConnected", redisHealthService.isConnected());
        body.put("dedupBackend", redisEnabled && redisHealthService.isConnected() ? "redis" : "in-memory");
        body.put("deferredAnalysis", deferredAnalysisService.queueStats());
        body.put("costStats", costTrackingService.stats());
        body.put("reliability", reliabilitySettingsService.getDto());

        return body;
    }
}
