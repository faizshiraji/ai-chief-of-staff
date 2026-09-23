package com.stardust.assistant.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final FcmPushService fcmPushService;
    private final WhatsAppOutboundService whatsAppOutboundService;

    @Value("${app.notifications.emergency-phone:8801791631664}")
    private String emergencyPhone;

    public void sendEmergencyAlert(String sender, String summary, String reminderLabel) {
        String title = "HIGH urgency: " + (sender != null ? sender : "Unknown");
        String body = summary != null ? summary : "Urgent message requires attention";
        if (reminderLabel != null && !reminderLabel.isBlank()) {
            body = body + " — " + reminderLabel;
        }

        log.info("Emergency alert — {}", title);

        fcmPushService.sendToAllDevices(title, body);
        // WhatsApp auto-send disabled — manual-only outbound policy
    }

    public void sendReminderNotification(String taskTitle, String reminderLabel) {
        String title = "Reminder: " + (reminderLabel != null ? reminderLabel : "Task due");
        String body = taskTitle != null ? taskTitle : "Check your pending task";
        fcmPushService.sendToAllDevices(title, body);
    }

    public void sendCostAlert(String title, String body) {
        log.warn("Cost alert — {}", title);
        fcmPushService.sendToAllDevices(title, body);
    }

    public void sendExchangeAlert(String title, String body) {
        log.warn("Exchange alert — {}", title);
        fcmPushService.sendToAllDevices(title, body);
    }

    public void sendPipelineAlert(String title, String body) {
        log.warn("Pipeline alert — {}", title);
        fcmPushService.sendToAllDevices(title, body);
    }

    public void sendDeliveryFailureAlert(String taskTitle, String detail) {
        String title = "Delivery failed: " + (taskTitle != null ? taskTitle : "Task");
        fcmPushService.sendToAllDevices(title, detail != null ? detail : "WhatsApp delivery failed — retry scheduled");
    }

    public void sendMorningBriefing(String briefingText) {
        String title = "Morning briefing";
        String body = briefingText != null ? briefingText : "Your daily briefing is ready.";
        log.info("Sending morning briefing");

        fcmPushService.sendToAllDevices(title, truncateForPush(body, 500));
        // Morning briefing WhatsApp auto-send disabled — view in app or GET /api/briefing
    }

    private static String truncateForPush(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }

    /** @deprecated Use sendEmergencyAlert */
    @Deprecated
    public void sendUrgentNotification(String sender, String summary, String reminderLabel) {
        sendEmergencyAlert(sender, summary, reminderLabel);
    }
}
