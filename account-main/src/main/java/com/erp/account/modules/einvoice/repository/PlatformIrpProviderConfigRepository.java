package com.erp.account.modules.einvoice.repository;

import com.erp.account.modules.einvoice.entity.PlatformIrpProviderConfig;
import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PlatformIrpProviderConfigRepository extends JpaRepository<PlatformIrpProviderConfig, UUID> {

    Optional<PlatformIrpProviderConfig> findByProviderAndEnvironment(EInvoiceProviderType provider, String environment);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PlatformIrpProviderConfig> findWithLockByProviderAndEnvironment(EInvoiceProviderType provider, String environment);

    Optional<PlatformIrpProviderConfig> findByProviderAndEnvironmentAndIsActiveTrue(EInvoiceProviderType provider, String environment);
}
