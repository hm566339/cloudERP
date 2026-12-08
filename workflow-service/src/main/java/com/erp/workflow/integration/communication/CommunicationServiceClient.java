package com.erp.workflow.integration.communication;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Non-blocking HTTP client to dispatch Company Chat messages and Bell Notifications
 * from workflow-service (Workflow Approvals & Automation Studio) to communication-service.
 */
@Component
@Slf4j
public class CommunicationServiceClient {

    private final RestClient restClient;

    @Value("${services.communication.url:${COMMUNICATION_SERVICE_URL:http://localhost:8084}}")
    private String communicationServiceUrl;

    @Value("${app.service-auth.internal-token:${COMM_SERVICE_TOKEN:mark2-internal-comm-secret-token}}")
    private String serviceToken;

    public CommunicationServiceClient() {
        this.restClient = RestClient.builder().build();
    }

    @Autowired
    public CommunicationServiceClient(@Autowired(required = false) RestClient restClient) {
        this.restClient = restClient != null ? restClient : RestClient.builder().build();
    }

    public void setCommunicationServiceUrl(String communicationServiceUrl) {
        this.communicationServiceUrl = communicationServiceUrl;
    }

    public void setServiceToken(String serviceToken) {
        this.serviceToken = serviceToken;
    }

    public boolean postChatEvent(UUID companyId,
                                 String channelName,
                                 UUID senderId,
                                 String senderName,
                                 String eventType,
                                 UUID referenceId,
                                 String content,
                                 List<UUID> notifyUserIds,
                                 Boolean notifyChannelMembers,
                                 Boolean sendBellNotification,
                                 String notificationTitle,
                                 String notificationMessage,
                                 Map<String, Object> metadata) {
        if (companyId == null || !StringUtils.hasText(communicationServiceUrl)) {
            return false;
        }
        try {
            ChatEventPayload payload = ChatEventPayload.builder()
                    .companyId(companyId)
                    .channelName(StringUtils.hasText(channelName) ? channelName.trim() : "Quotations & Sales")
                    .senderId(senderId)
                    .senderName(StringUtils.hasText(senderName) ? senderName.trim() : "Automation Studio")
                    .eventType(StringUtils.hasText(eventType) ? eventType.trim() : "QUOTATION_REQUEST")
                    .referenceId(referenceId)
                    .content(content)
                    .notifyUserIds(notifyUserIds)
                    .notifyChannelMembers(notifyChannelMembers != null ? notifyChannelMembers : Boolean.TRUE)
                    .sendBellNotification(sendBellNotification != null ? sendBellNotification : Boolean.TRUE)
                    .notificationTitle(notificationTitle)
                    .notificationMessage(notificationMessage)
                    .metadata(metadata)
                    .build();

            restClient.post()
                    .uri(communicationServiceUrl + "/api/communication/v1/chat/events")
                    .header("X-Company-Id", companyId.toString())
                    .header("X-Service-Token", serviceToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (Exception ex) {
            log.warn("Non-blocking failure posting chat event to communication-service: {}", ex.getMessage());
            return false;
        }
    }

    public boolean sendBellNotification(UUID tenantId,
                                        UUID recipientUserId,
                                        String type,
                                        String title,
                                        String message,
                                        UUID referenceId,
                                        String referenceType) {
        if (tenantId == null || recipientUserId == null || !StringUtils.hasText(communicationServiceUrl)) {
            return false;
        }
        try {
            NotificationPayload payload = NotificationPayload.builder()
                    .tenantId(tenantId)
                    .recipientUserId(recipientUserId)
                    .type(StringUtils.hasText(type) ? type : "WORKFLOW")
                    .title(StringUtils.hasText(title) ? title : "Workflow Notification")
                    .message(StringUtils.hasText(message) ? message : title)
                    .referenceId(referenceId)
                    .referenceType(referenceType)
                    .build();

            restClient.post()
                    .uri(communicationServiceUrl + "/api/communication/v1/notifications")
                    .header("X-Company-Id", tenantId.toString())
                    .header("X-Service-Token", serviceToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (Exception ex) {
            log.warn("Non-blocking failure pushing bell notification to communication-service for user {}: {}",
                    recipientUserId, ex.getMessage());
            return false;
        }
    }

    public boolean sendEmail(UUID companyId,
                             String recipient,
                             String templateCode,
                             String subject,
                             String htmlContent,
                             Map<String, Object> templateData,
                             String idempotencyKey) {
        if (companyId == null || !StringUtils.hasText(recipient) || !StringUtils.hasText(communicationServiceUrl)) {
            return false;
        }
        try {
            EmailPayload payload = EmailPayload.builder()
                    .companyId(companyId)
                    .recipient(recipient.trim())
                    .templateCode(StringUtils.hasText(templateCode) ? templateCode.trim() : "CUSTOM")
                    .subject(subject)
                    .htmlContent(htmlContent)
                    .plainTextContent(htmlContent)
                    .templateData(templateData != null ? templateData : Map.of())
                    .idempotencyKey(idempotencyKey)
                    .async(Boolean.FALSE)
                    .build();

            restClient.post()
                    .uri(communicationServiceUrl + "/api/communication/v1/messages/email")
                    .header("X-Company-Id", companyId.toString())
                    .header("X-Service-Token", serviceToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (Exception ex) {
            log.warn("Non-blocking failure dispatching email via communication-service to {}: {}",
                    recipient, ex.getMessage());
            return false;
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatEventPayload {
        private UUID companyId;
        private String channelName;
        private UUID senderId;
        private String senderName;
        private String eventType;
        private UUID referenceId;
        private String content;
        private List<UUID> notifyUserIds;
        private Boolean notifyChannelMembers;
        private Boolean sendBellNotification;
        private String notificationTitle;
        private String notificationMessage;
        private Map<String, Object> metadata;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EmailPayload {
        private UUID companyId;
        private String templateCode;
        private String recipient;
        private String subject;
        private String htmlContent;
        private String plainTextContent;
        private Map<String, Object> templateData;
        private String idempotencyKey;
        private Boolean async;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NotificationPayload {
        private UUID tenantId;
        private UUID recipientUserId;
        private String type;
        private String title;
        private String message;
        private UUID referenceId;
        private String referenceType;
    }
}
