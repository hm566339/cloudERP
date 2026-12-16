package com.erp.account.modules.einvoice.repository;

import com.erp.account.modules.einvoice.entity.PlatformIrpProviderConfig;
import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PlatformIrpProviderConfigRepository extends JpaRepository<PlatformIrpProviderConfig, UUID> {

    Optional<PlatformIrpProviderConfig> findByProviderAndEnvironment(EInvoiceProviderType provider, String environment);

    Optional<PlatformIrpProviderConfig> findByProviderAndEnvironmentAndIsActiveTrue(EInvoiceProviderType provider, String environment);
}
