package com.erp.account.modules.salesorder.dto.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class CrmQuotationConvertedEvent {

    private String eventType;
    private UUID companyId;
    private UUID quotationId;
    private String quotationNumber;
    private String quotationDate;
    private String validUntil;
    private UUID salesOrderId;
    private String soNumber;
    private String currency;
    private BigDecimal exchangeRate;
    private String placeOfSupplyStateCode;
    private BigDecimal subtotal;
    private BigDecimal discountAmount;
    private BigDecimal taxAmount;
    private BigDecimal freightCharges;
    private BigDecimal otherCharges;
    private BigDecimal totalAmount;
    private String termsAndConditions;
    private String notes;
    private CustomerPayload customer;

    @Builder.Default
    private List<ItemPayload> items = new ArrayList<>();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CustomerPayload {
        private UUID accountId;
        private String accountName;
        private String gstin;
        private String pan;
        private String email;
        private String phone;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ItemPayload {
        private Integer itemOrder;
        private UUID productId;
        private String productCode;
        private String productName;
        private String hsnSacCode;
        private String description;
        private BigDecimal quantity;
        private String uom;
        private BigDecimal unitPrice;
        private BigDecimal discountPct;
        private BigDecimal discountAmount;
        private BigDecimal taxableAmount;
        private BigDecimal cgstRate;
        private BigDecimal cgstAmount;
        private BigDecimal sgstRate;
        private BigDecimal sgstAmount;
        private BigDecimal igstRate;
        private BigDecimal igstAmount;
        private BigDecimal cessRate;
        private BigDecimal cessAmount;
        private BigDecimal totalAmount;
    }
}
