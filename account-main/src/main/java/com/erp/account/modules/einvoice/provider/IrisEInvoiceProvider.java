package com.erp.account.modules.einvoice.provider;

import com.erp.account.modules.einvoice.entity.CompanyEInvoiceConfig;
import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import com.erp.account.modules.einvoice.provider.dto.EInvoiceCancelResult;
import com.erp.account.modules.einvoice.provider.dto.EInvoiceCanonicalPayload;
import com.erp.account.modules.einvoice.provider.dto.EInvoiceProviderResult;
import org.springframework.stereotype.Component;

/**
 * Phase 2 skeleton for IRIS_IRP EInvoiceProvider.
 * Live IRIS IRP HTTP calls are intentionally NOT implemented in Phase 2.
 */
@Component
public class IrisEInvoiceProvider implements EInvoiceProvider {

    @Override
    public EInvoiceProviderType getProviderType() {
        return EInvoiceProviderType.IRIS_IRP;
    }

    @Override
    public EInvoiceProviderResult generateIrn(CompanyEInvoiceConfig config, EInvoiceCanonicalPayload payload) {
        return EInvoiceProviderResult.failure(
                "IRIS_PROVIDER_NOT_IMPLEMENTED",
                "IRIS_IRP live IRN generation is not implemented yet.",
                false,
                false,
                "{}",
                "Not implemented",
                0L
        );
    }

    @Override
    public EInvoiceCancelResult cancelIrn(CompanyEInvoiceConfig config, String irn, String cancelReason, String remarks) {
        return EInvoiceCancelResult.builder()
                .success(false)
                .errorCode("IRIS_PROVIDER_NOT_IMPLEMENTED")
                .errorMessage("IRIS_IRP live IRN cancellation is not implemented yet.")
                .rawRequest("{}")
                .rawResponse("Not implemented")
                .executionDurationMs(0L)
                .build();
    }

    @Override
    public EInvoiceProviderResult getIrnDetails(CompanyEInvoiceConfig config, String irn) {
        return EInvoiceProviderResult.failure(
                "IRIS_PROVIDER_NOT_IMPLEMENTED",
                "IRIS_IRP live IRN reconciliation is not implemented yet.",
                false,
                false,
                "{}",
                "Not implemented",
                0L
        );
    }
}
