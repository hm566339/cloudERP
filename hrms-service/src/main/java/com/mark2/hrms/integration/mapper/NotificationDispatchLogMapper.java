package com.mark2.hrms.integration.mapper;

import com.mark2.hrms.integration.dto.request.NotificationDispatchLogRequest;
import com.mark2.hrms.integration.dto.response.NotificationDispatchLogResponse;
import com.mark2.hrms.integration.entity.NotificationDispatchLog;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Builder;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE, builder = @Builder(disableBuilder = true))
public interface NotificationDispatchLogMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "companyId", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    NotificationDispatchLog toEntity(NotificationDispatchLogRequest request);

    NotificationDispatchLogResponse toResponse(NotificationDispatchLog entity);
}
