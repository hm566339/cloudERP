package com.erp.account.modules.salesorder.service;

import com.erp.account.modules.company.entity.Company;
import com.erp.account.modules.company.repository.CompanyRepository;
import com.erp.account.modules.customer.entity.Customer;
import com.erp.account.modules.customer.repository.CustomerRepository;
import com.erp.account.modules.salesorder.dto.event.CrmQuotationConvertedEvent;
import com.erp.account.modules.salesorder.entity.SalesOrder;
import com.erp.account.modules.salesorder.entity.SalesOrderItem;
import com.erp.account.modules.salesorder.entity.SalesOrderStatus;
import com.erp.account.modules.salesorder.repository.SalesOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
@Slf4j
public class CrmQuotationSyncService {

    private final SalesOrderRepository salesOrderRepository;
    private final CustomerRepository customerRepository;
    private final CompanyRepository companyRepository;

    @Transactional
    public Optional<SalesOrder> syncConvertedQuotation(CrmQuotationConvertedEvent event) {
        if (event == null || event.getCompanyId() == null || event.getQuotationId() == null) {
            throw new IllegalArgumentException(
                    "Invalid QUOTATION_CONVERTED_TO_ORDER event: companyId and quotationId are required.");
        }

        UUID companyId = event.getCompanyId();
        UUID quotationId = event.getQuotationId();
        String soNumber = (event.getSoNumber() != null && !event.getSoNumber().isBlank())
                ? event.getSoNumber().trim()
                : "SO-CRM-" + LocalDate.now().getYear() + "-" + String.format("%05d",
                        ThreadLocalRandom.current().nextInt(1, 99999));

        if (salesOrderRepository.existsBySourceQuotationIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId)
                || salesOrderRepository.existsBySoNumberAndCompanyIdAndIsDeletedFalse(soNumber, companyId)) {
            log.info("Skipping duplicate QUOTATION_CONVERTED_TO_ORDER event: quotationId={}, soNumber={}, companyId={}",
                    quotationId, soNumber, companyId);
            return Optional.empty();
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalStateException(
                        "Cannot create SalesOrder from CRM quotation " + quotationId
                                + ": company not found for companyId=" + companyId));

        Customer customer = resolveOrCreateCustomer(company, event.getCustomer(), event.getQuotationNumber());

        String companyStateFallback = (company.getGstin() != null && company.getGstin().length() >= 2)
                ? company.getGstin().substring(0, 2)
                : null;
        String stateCode = sanitizeStateCode(event.getPlaceOfSupplyStateCode(), companyStateFallback);

        SalesOrder salesOrder = SalesOrder.builder()
                .companyId(companyId)
                .soNumber(soNumber)
                .soDate(LocalDate.now())
                .sourceQuotationId(quotationId)
                .sourceQuotationNumber(event.getQuotationNumber())
                .customerId(customer.getId())
                .placeOfSupplyStateCode(stateCode)
                .billingStateCode(stateCode)
                .currency(event.getCurrency() != null && !event.getCurrency().isBlank() ? event.getCurrency() : "INR")
                .exchangeRate(event.getExchangeRate() != null ? event.getExchangeRate() : BigDecimal.ONE)
                .freightCharges(nonNull(event.getFreightCharges()))
                .otherCharges(nonNull(event.getOtherCharges()))
                .termsAndConditions(event.getTermsAndConditions())
                .notes(event.getNotes() != null ? event.getNotes()
                        : ("Auto-created from CRM Quotation " + (event.getQuotationNumber() != null ? event.getQuotationNumber() : quotationId)))
                .status(SalesOrderStatus.DRAFT)
                .build();

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal totalDiscount = BigDecimal.ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;

        if (event.getItems() != null) {
            for (CrmQuotationConvertedEvent.ItemPayload line : event.getItems()) {
                BigDecimal qty = line.getQuantity() != null && line.getQuantity().compareTo(BigDecimal.ZERO) > 0
                        ? line.getQuantity()
                        : BigDecimal.ONE;
                BigDecimal unitPrice = nonNull(line.getUnitPrice());
                BigDecimal discPct = nonNull(line.getDiscountPct());
                BigDecimal cgstRate = nonNull(line.getCgstRate());
                BigDecimal sgstRate = nonNull(line.getSgstRate());
                BigDecimal igstRate = nonNull(line.getIgstRate());
                BigDecimal cessRate = nonNull(line.getCessRate());

                String itemName = (line.getProductName() != null && !line.getProductName().isBlank())
                        ? line.getProductName().trim()
                        : ((line.getDescription() != null && !line.getDescription().isBlank())
                                ? line.getDescription().trim()
                                : "CRM Quotation Item");

                SalesOrderItem item = SalesOrderItem.builder()
                        .companyId(companyId)
                        .itemId(line.getProductId())
                        .itemName(itemName.length() > 255 ? itemName.substring(0, 255) : itemName)
                        .description(line.getDescription())
                        .quantity(qty)
                        .unit(line.getUom() != null && !line.getUom().isBlank() ? line.getUom() : "PCS")
                        .unitPrice(unitPrice)
                        .discountPercent(discPct)
                        .cgstRate(cgstRate)
                        .sgstRate(sgstRate)
                        .igstRate(igstRate)
                        .cessRate(cessRate)
                        .taxAmount(BigDecimal.ZERO)
                        .taxableAmount(BigDecimal.ZERO)
                        .totalAmount(BigDecimal.ZERO)
                        .build();

                item.ensureDerivedAmounts();
                salesOrder.addSalesOrderItem(item);

                subtotal = subtotal.add(nonNull(item.getTaxableAmount()));
                totalDiscount = totalDiscount.add(nonNull(item.getDiscountAmount()));
                totalTax = totalTax.add(nonNull(item.getTaxAmount()));
            }
        }

        if (salesOrder.getItems().isEmpty()) {
            subtotal = nonNull(event.getSubtotal());
            totalDiscount = nonNull(event.getDiscountAmount());
            totalTax = nonNull(event.getTaxAmount());
        }

        BigDecimal totalBeforeRoundOff = subtotal
                .add(totalTax)
                .add(nonNull(salesOrder.getFreightCharges()))
                .add(nonNull(salesOrder.getOtherCharges()))
                .setScale(4, RoundingMode.HALF_UP);

        salesOrder.setSubtotal(subtotal.setScale(4, RoundingMode.HALF_UP));
        salesOrder.setDiscountAmount(totalDiscount.setScale(4, RoundingMode.HALF_UP));
        salesOrder.setTaxAmount(totalTax.setScale(4, RoundingMode.HALF_UP));
        salesOrder.setTotalBeforeRoundOff(totalBeforeRoundOff);
        salesOrder.setRoundOff(BigDecimal.ZERO);
        salesOrder.setTotalAmount(totalBeforeRoundOff);

        SalesOrder saved = salesOrderRepository.save(salesOrder);
        log.info("Created draft SalesOrder [id={}, soNumber={}] from CRM Quotation [id={}, number={}] for companyId={}",
                saved.getId(), saved.getSoNumber(), quotationId, event.getQuotationNumber(), companyId);
        return Optional.of(saved);
    }

    private Customer resolveOrCreateCustomer(
            Company company,
            CrmQuotationConvertedEvent.CustomerPayload payload,
            String quotationNumber) {
        UUID companyId = company.getId();
        List<Customer> existing = customerRepository.findByCompanyId(companyId);

        String gstin = payload != null && payload.getGstin() != null && !payload.getGstin().isBlank()
                ? payload.getGstin().trim()
                : null;
        String email = payload != null && payload.getEmail() != null && !payload.getEmail().isBlank()
                ? payload.getEmail().trim()
                : null;
        String name = payload != null && payload.getAccountName() != null && !payload.getAccountName().isBlank()
                ? payload.getAccountName().trim()
                : ("CRM Customer - " + (quotationNumber != null ? quotationNumber : UUID.randomUUID().toString().substring(0, 8)));

        for (Customer c : existing) {
            if (Boolean.TRUE.equals(c.getIsDeleted())) {
                continue;
            }
            if (gstin != null && gstin.equalsIgnoreCase(c.getGstin())) {
                return c;
            }
            if (email != null && email.equalsIgnoreCase(c.getEmail())) {
                return c;
            }
            if (name.equalsIgnoreCase(c.getCustomerName())) {
                return c;
            }
        }

        String code = "CUST-CRM-" + String.format("%05d", ThreadLocalRandom.current().nextInt(1, 99999));
        while (customerRepository.existsByCustomerCodeAndCompany_Id(code, companyId)) {
            code = "CUST-CRM-" + String.format("%05d", ThreadLocalRandom.current().nextInt(1, 99999));
        }

        Customer created = Customer.builder()
                .company(company)
                .customerCode(code)
                .customerName(name)
                .gstin(gstin)
                .panNo(payload != null ? payload.getPan() : null)
                .email(email)
                .phone(payload != null ? payload.getPhone() : null)
                .isActive(true)
                .build();
        return customerRepository.save(created);
    }

    private static BigDecimal nonNull(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private static String sanitizeStateCode(String preferred, String fallback) {
        String candidate = (preferred != null && !preferred.isBlank()) ? preferred.trim() : fallback;
        if (candidate == null || candidate.isBlank()) {
            return null;
        }
        return candidate.length() > 2 ? candidate.substring(0, 2) : candidate;
    }
}
