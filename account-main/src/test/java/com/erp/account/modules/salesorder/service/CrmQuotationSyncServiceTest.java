package com.erp.account.modules.salesorder.service;

import com.erp.account.modules.company.entity.Company;
import com.erp.account.modules.company.repository.CompanyRepository;
import com.erp.account.modules.customer.entity.Customer;
import com.erp.account.modules.customer.repository.CustomerRepository;
import com.erp.account.modules.salesorder.dto.event.CrmQuotationConvertedEvent;
import com.erp.account.modules.salesorder.entity.SalesOrder;
import com.erp.account.modules.salesorder.entity.SalesOrderStatus;
import com.erp.account.modules.salesorder.repository.SalesOrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CrmQuotationSyncServiceTest {

    @Mock
    private SalesOrderRepository salesOrderRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CompanyRepository companyRepository;

    @InjectMocks
    private CrmQuotationSyncService syncService;

    @Test
    void syncConvertedQuotation_createsCustomerAndDraftSalesOrderWithItems() {
        UUID companyId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();

        Company company = Company.builder().id(companyId).gstin("27AABCU9603R1ZM").build();
        when(salesOrderRepository.existsBySourceQuotationIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId))
                .thenReturn(false);
        when(salesOrderRepository.existsBySoNumberAndCompanyIdAndIsDeletedFalse("SO-2026-00123", companyId))
                .thenReturn(false);
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(customerRepository.findByCompanyId(companyId)).thenReturn(List.of());
        when(customerRepository.existsByCustomerCodeAndCompany_Id(any(), eq(companyId))).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> {
            Customer c = inv.getArgument(0);
            c.setId(customerId);
            return c;
        });
        when(salesOrderRepository.save(any(SalesOrder.class))).thenAnswer(inv -> {
            SalesOrder so = inv.getArgument(0);
            so.setId(UUID.randomUUID());
            return so;
        });

        CrmQuotationConvertedEvent event = CrmQuotationConvertedEvent.builder()
                .eventType("QUOTATION_CONVERTED_TO_ORDER")
                .companyId(companyId)
                .quotationId(quotationId)
                .quotationNumber("QT-2026-00045")
                .soNumber("SO-2026-00123")
                .currency("INR")
                .placeOfSupplyStateCode("27")
                .customer(CrmQuotationConvertedEvent.CustomerPayload.builder()
                        .accountName("Acme Steel Pvt Ltd")
                        .gstin("27AABCU9603R1ZM")
                        .email("buyer@acmesteel.in")
                        .build())
                .items(List.of(
                        CrmQuotationConvertedEvent.ItemPayload.builder()
                                .productName("Industrial Lathe")
                                .quantity(new BigDecimal("2"))
                                .uom("NOS")
                                .unitPrice(new BigDecimal("50000"))
                                .discountPct(new BigDecimal("10"))
                                .cgstRate(new BigDecimal("9"))
                                .sgstRate(new BigDecimal("9"))
                                .build()
                ))
                .build();

        Optional<SalesOrder> result = syncService.syncConvertedQuotation(event);

        assertThat(result).isPresent();
        ArgumentCaptor<SalesOrder> captor = ArgumentCaptor.forClass(SalesOrder.class);
        verify(salesOrderRepository).save(captor.capture());

        SalesOrder saved = captor.getValue();
        assertThat(saved.getStatus()).isEqualTo(SalesOrderStatus.DRAFT);
        assertThat(saved.getSoNumber()).isEqualTo("SO-2026-00123");
        assertThat(saved.getSourceQuotationId()).isEqualTo(quotationId);
        assertThat(saved.getSourceQuotationNumber()).isEqualTo("QT-2026-00045");
        assertThat(saved.getCustomerId()).isEqualTo(customerId);
        assertThat(saved.getItems()).hasSize(1);
        assertThat(saved.getSubtotal()).isEqualByComparingTo("90000.0000");
        assertThat(saved.getTaxAmount()).isEqualByComparingTo("16200.0000");
        assertThat(saved.getTotalAmount()).isEqualByComparingTo("106200.0000");
    }

    @Test
    void syncConvertedQuotation_skipsDuplicateQuotationIdIdempotently() {
        UUID companyId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();

        when(salesOrderRepository.existsBySourceQuotationIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId))
                .thenReturn(true);

        CrmQuotationConvertedEvent event = CrmQuotationConvertedEvent.builder()
                .companyId(companyId)
                .quotationId(quotationId)
                .soNumber("SO-2026-00123")
                .build();

        Optional<SalesOrder> result = syncService.syncConvertedQuotation(event);

        assertThat(result).isEmpty();
        verify(salesOrderRepository, never()).save(any());
        verify(customerRepository, never()).save(any());
    }
}
