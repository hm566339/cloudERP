package com.mark2.hrms.integration.accounting;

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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@Slf4j
public class AccountServiceClient {

    private final RestClient restClient;

    @Value("${app.service-auth.internal-token:mark2-internal-comm-secret-token}")
    private String internalServiceToken;

    public AccountServiceClient(@Value("${account.service.base-url:http://localhost:8080}") String baseUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .build();
    }

    public AccountJournalResult postPayrollJournal(AccountJournalCommand command) {
        try {
            RestClient.RequestBodySpec spec = restClient.post()
                    .uri("/api/account/integration/payroll/journals")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Company-Id", command.getCompanyId().toString());

            if (StringUtils.hasText(internalServiceToken)) {
                spec.header("X-Service-Token", internalServiceToken);
            }
            String correlationId = StringUtils.hasText(command.getCorrelationId())
                    ? command.getCorrelationId()
                    : MDC.get(CorrelationMdcFilter.MDC_CORRELATION_ID);
            if (StringUtils.hasText(correlationId)) {
                spec.header("X-Correlation-Id", correlationId);
            }

            AccountJournalResult.Wrapper wrapper = spec
                    .body(command)
                    .retrieve()
                    .body(AccountJournalResult.Wrapper.class);

            if (wrapper == null || wrapper.getData() == null) {
                throw new BusinessRuleException("Empty response from account-main payroll journal endpoint");
            }
            return wrapper.getData();
        } catch (BusinessRuleException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Failed to post payroll journal to account-main (sourceId={}): {}",
                    command.getSourceId(), ex.getMessage());
            throw new BusinessRuleException("Account service journal posting failed: " + ex.getMessage());
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AccountJournalCommand {
        private UUID companyId;
        private String sourceModule;
        private UUID sourceId;
        private String eventType;
        private String referenceNo;
        private LocalDate voucherDate;
        private String narration;
        private String currencyCode;
        private String idempotencyKey;
        private UUID reversalOfJournalEntryId;
        private BigDecimal totalDebit;
        private BigDecimal totalCredit;
        private String correlationId;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AccountJournalResult {
        private UUID journalEntryId;
        private String status;
        private String voucherNumber;
        private BigDecimal totalDebit;
        private BigDecimal totalCredit;
        private LocalDateTime postedAt;

        @Getter
        @Setter
        @NoArgsConstructor
        @AllArgsConstructor
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class Wrapper {
            private boolean success;
            private String message;
            private AccountJournalResult data;
        }
    }
}
