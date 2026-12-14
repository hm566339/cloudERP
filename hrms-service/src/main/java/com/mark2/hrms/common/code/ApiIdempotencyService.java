package com.mark2.hrms.common.code;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mark2.hrms.common.web.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
@Slf4j
public class ApiIdempotencyService {

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    @Transactional
    public <T> ApiResponse<T> execute(
            UUID companyId,
            String idempotencyKey,
            String endpoint,
            Class<T> responseType,
            Supplier<ApiResponse<T>> action) {
        if (!StringUtils.hasText(idempotencyKey)) {
            return action.get();
        }
        String trimmedKey = idempotencyKey.trim();
        Optional<ApiResponse<T>> cached = findExisting(companyId, trimmedKey, endpoint, responseType);
        if (cached.isPresent()) {
            log.info("Returning cached idempotent response for companyId={}, endpoint={}, key={}",
                    companyId, endpoint, trimmedKey);
            return cached.get();
        }

        ApiResponse<T> result = action.get();
        saveRecord(companyId, trimmedKey, endpoint, result);
        return result;
    }

    private <T> Optional<ApiResponse<T>> findExisting(
            UUID companyId, String key, String endpoint, Class<T> responseType) {
        String sql = """
                SELECT response_body::text AS body
                  FROM hrms_api_idempotency
                 WHERE company_id = :companyId
                   AND idempotency_key = :key
                   AND endpoint = :endpoint
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("companyId", companyId)
                .addValue("key", key)
                .addValue("endpoint", endpoint);

        String json = jdbc.query(sql, params, rs -> rs.next() ? rs.getString("body") : null);
        if (json == null) {
            return Optional.empty();
        }
        try {
            ApiResponse<Object> raw = objectMapper.readValue(json, new TypeReference<>() {});
            T convertedData = raw.getData() != null
                    ? objectMapper.convertValue(raw.getData(), responseType)
                    : null;
            return Optional.of(ApiResponse.<T>builder()
                    .success(raw.isSuccess())
                    .message(raw.getMessage())
                    .data(convertedData)
                    .status(raw.getStatus())
                    .timestamp(raw.getTimestamp())
                    .build());
        } catch (Exception ex) {
            log.warn("Failed to deserialize cached idempotency response for key={}: {}", key, ex.getMessage());
            return Optional.empty();
        }
    }

    private <T> void saveRecord(UUID companyId, String key, String endpoint, ApiResponse<T> response) {
        try {
            String json = objectMapper.writeValueAsString(response);
            String sql = """
                    INSERT INTO hrms_api_idempotency (company_id, idempotency_key, endpoint, response_status, response_body)
                    VALUES (:companyId, :key, :endpoint, :status, CAST(:body AS jsonb))
                    ON CONFLICT (company_id, idempotency_key, endpoint) DO NOTHING
                    """;
            MapSqlParameterSource params = new MapSqlParameterSource()
                    .addValue("companyId", companyId)
                    .addValue("key", key)
                    .addValue("endpoint", endpoint)
                    .addValue("status", response.getStatus())
                    .addValue("body", json);
            jdbc.update(sql, params);
        } catch (Exception ex) {
            log.warn("Failed to store idempotency record for key={}: {}", key, ex.getMessage());
        }
    }
}
