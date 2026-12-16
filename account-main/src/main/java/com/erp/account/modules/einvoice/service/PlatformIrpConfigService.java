package com.erp.account.modules.einvoice.service;

import com.erp.account.modules.einvoice.dto.*;
import com.erp.account.modules.einvoice.entity.PlatformIrpConfigAuditLog;

import java.util.List;

public interface PlatformIrpConfigService {

    PlatformIrpConfigResponseDto getConfig(String environment);

    PlatformIrpConfigResponseDto saveOrUpdateConfig(String environment, PlatformIrpConfigRequestDto request);

    PlatformIrpConfigResponseDto rotateCredentials(String environment, PlatformIrpRotateRequestDto request);

    PlatformIrpConfigResponseDto updateApprovalStatus(String environment, PlatformIrpApprovalRequestDto request);

    List<PlatformIrpConfigAuditLog> getAuditLogs(String environment);

    /**
     * Resolves decrypted runtime configuration exclusively from database.
     * Fails closed when missing, inactive, unapproved, or master key is unconfigured.
     */
    PlatformIrpResolvedConfig resolveActiveRuntimeConfig(String environment);
}
