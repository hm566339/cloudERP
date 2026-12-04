package com.erp.auth_service.repository;

import com.erp.auth_service.model.EnterpriseInquiry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface EnterpriseInquiryRepository extends JpaRepository<EnterpriseInquiry, UUID> {
}
