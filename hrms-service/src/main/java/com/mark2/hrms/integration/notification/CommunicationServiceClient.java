package com.mark2.hrms.integration.notification;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.mark2.hrms.common.logging.CorrelationMdcFilter;
import com.mark2.hrms.common.web.BusinessRuleException;
import org.slf4j.MDC;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
public class CommunicationServiceClient {

    private final RestClient restClient;

    @Value("${app.service-auth.internal-token:mark2-internal-comm-secret-token}")
    private String internalServiceToken;

    public CommunicationServiceClient(@Value("${communication.service.base-url:http://localhost:8084}") String baseUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .build();
    }

    public EmailDispatchResult sendEmail(SendEmailCommand command) {
        try {
            RestClient.RequestBodySpec spec = restClient.post()
                    .uri("/api/communication/v1/messages/email")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Company-Id", command.getCompanyId().toString());
            if (StringUtils.hasText(internalServiceToken)) {
                spec.header("X-Service-Token", internalServiceToken);
            }
            String correlationId = MDC.get(CorrelationMdcFilter.MDC_CORRELATION_ID);
            if (StringUtils.hasText(correlationId)) {
                spec.header(CorrelationMdcFilter.HEADER_CORRELATION_ID, correlationId);
            }
            return spec.body(command).retrieve().body(EmailDispatchResult.class);
        } catch (Exception ex) {
            log.error("Failed to dispatch email via communication-service to {}: {}",
                    command.getRecipient(), ex.getMessage());
            throw new BusinessRuleException("Communication email dispatch failed: " + ex.getMessage());
        }
    }

    public void postChatEvent(ChatEventCommand command) {
        try {
            RestClient.RequestBodySpec spec = restClient.post()
                    .uri("/api/communication/v1/chat/events")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Company-Id", command.getCompanyId().toString());
            if (StringUtils.hasText(internalServiceToken)) {
                spec.header("X-Service-Token", internalServiceToken);
            }
            String correlationId = MDC.get(CorrelationMdcFilter.MDC_CORRELATION_ID);
            if (StringUtils.hasText(correlationId)) {
                spec.header(CorrelationMdcFilter.HEADER_CORRELATION_ID, correlationId);
            }
            spec.body(command).retrieve().toBodilessEntity();
        } catch (Exception ex) {
            log.error("Failed to post chat event via communication-service: {}", ex.getMessage());
            throw new BusinessRuleException("Communication chat dispatch failed: " + ex.getMessage());
        }
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class SendEmailCommand {
        private UUID companyId;
        private String templateCode;
        private String recipient;
        private String subject;
        private String htmlContent;
        private String plainTextContent;
        private Map<String, Object> templateData;
        private String idempotencyKey;
        @Builder.Default
        private Boolean async = false;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class EmailDispatchResult {
        private UUID notificationRequestId;
        private String status;
        private String message;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class ChatEventCommand {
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
}
