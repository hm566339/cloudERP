package com.mark2.hrms.integration.mapper;

import com.mark2.hrms.integration.dto.request.HrmsAuditLogRequest;
import com.mark2.hrms.integration.dto.response.HrmsAuditLogResponse;
import com.mark2.hrms.integration.entity.HrmsAuditLog;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Builder;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE, builder = @Builder(disableBuilder = true))
public interface HrmsAuditLogMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "companyId", ignore = true)
    @Mapping(target = "performedAt", ignore = true)
    HrmsAuditLog toEntity(HrmsAuditLogRequest request);

    HrmsAuditLogResponse toResponse(HrmsAuditLog entity);
}
