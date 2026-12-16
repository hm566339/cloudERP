package com.erp.account.modules.einvoice.repository;

import com.erp.account.modules.einvoice.entity.OrganizationEInvoiceSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrganizationEInvoiceSettingRepository extends JpaRepository<OrganizationEInvoiceSetting, UUID> {

    Optional<OrganizationEInvoiceSetting> findByOrganizationId(UUID organizationId);
}
