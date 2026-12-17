package com.erp.account.modules.salesorder.listener;

import com.erp.account.modules.salesorder.dto.event.CrmQuotationConvertedEvent;
import com.erp.account.modules.salesorder.service.CrmQuotationSyncService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
@RequiredArgsConstructor
@Slf4j
public class CrmQuotationConvertedListener {

    private final CrmQuotationSyncService crmQuotationSyncService;
    private final ObjectMapper objectMapper;

    @RabbitListener(
            queues = "${erp.crm.rabbitmq.quotation-converted-queue:erp.account.crm.quotation.converted.queue}",
            containerFactory = "crmSyncRabbitListenerContainerFactory"
    )
    public void handleQuotationConverted(Message message) {
        String rawBody = message != null && message.getBody() != null
                ? new String(message.getBody(), StandardCharsets.UTF_8)
                : "";
        try {
            CrmQuotationConvertedEvent event = objectMapper.readValue(rawBody, CrmQuotationConvertedEvent.class);
            log.info("Received QUOTATION_CONVERTED_TO_ORDER event: quotationId={}, soNumber={}, companyId={}",
                    event.getQuotationId(), event.getSoNumber(), event.getCompanyId());
            crmQuotationSyncService.syncConvertedQuotation(event);
        } catch (Exception e) {
            log.error("Failed to process QUOTATION_CONVERTED_TO_ORDER message [body={}]: {}",
                    rawBody, e.getMessage(), e);
            throw new IllegalStateException("Failed to process QUOTATION_CONVERTED_TO_ORDER event", e);
        }
    }
}
