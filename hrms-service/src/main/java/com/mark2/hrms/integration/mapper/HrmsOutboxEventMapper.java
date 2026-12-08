package com.mark2.hrms.integration.mapper;

import com.mark2.hrms.integration.dto.request.HrmsOutboxEventRequest;
import com.mark2.hrms.integration.dto.response.HrmsOutboxEventResponse;
import com.mark2.hrms.integration.entity.HrmsOutboxEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Builder;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE, builder = @Builder(disableBuilder = true))
public interface HrmsOutboxEventMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "companyId", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    HrmsOutboxEvent toEntity(HrmsOutboxEventRequest request);

    HrmsOutboxEventResponse toResponse(HrmsOutboxEvent entity);
}
