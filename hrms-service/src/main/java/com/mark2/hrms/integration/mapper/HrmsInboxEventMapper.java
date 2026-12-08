package com.mark2.hrms.integration.mapper;

import com.mark2.hrms.integration.dto.request.HrmsInboxEventRequest;
import com.mark2.hrms.integration.dto.response.HrmsInboxEventResponse;
import com.mark2.hrms.integration.entity.HrmsInboxEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Builder;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE, builder = @Builder(disableBuilder = true))
public interface HrmsInboxEventMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "companyId", ignore = true)
    @Mapping(target = "receivedAt", ignore = true)
    HrmsInboxEvent toEntity(HrmsInboxEventRequest request);

    HrmsInboxEventResponse toResponse(HrmsInboxEvent entity);
}
