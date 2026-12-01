package com.erp.communication.chat.dto;

import lombok.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuotationEventDto {
    private UUID companyId;
    private UUID channelId;
    private String channelName;
    private UUID senderId;
    private String senderName;
    private String eventType; // "QUOTATION_REQUEST", "QUOTATION_READY", "QUOTATION_CREATED", "QUOTATION_SUBMITTED"
    private UUID referenceId;
    private String content;
    private Map<String, Object> metadata;
    private List<UUID> notifyUserIds;
    private Boolean notifyChannelMembers;
    private Boolean sendBellNotification;
    private String notificationTitle;
    private String notificationMessage;
}
