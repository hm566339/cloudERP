package com.erp.account.modules.einvoice.repository;

import com.erp.account.modules.einvoice.entity.IrpGstinAuthorization;
import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface IrpGstinAuthorizationRepository extends JpaRepository<IrpGstinAuthorization, UUID> {

    Optional<IrpGstinAuthorization> findByCompanyIdAndGstRegistrationIdAndProviderAndEnvironment(
            UUID companyId,
            UUID gstRegistrationId,
            EInvoiceProviderType provider,
            String environment
    );

    List<IrpGstinAuthorization> findAllByCompanyIdAndEnvironment(UUID companyId, String environment);
}
