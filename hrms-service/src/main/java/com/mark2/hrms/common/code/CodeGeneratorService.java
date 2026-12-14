package com.mark2.hrms.common.code;

import com.mark2.hrms.common.web.ConflictException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;

@Service
@Slf4j
public class CodeGeneratorService {

    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Z0-9][A-Z0-9_-]{1,59}$");
    private static final int MAX_AUTO_RETRY_ATTEMPTS = 5;

    private final NamedParameterJdbcTemplate jdbc;
    private final TransactionTemplate requiresNewTxTemplate;

    public CodeGeneratorService(NamedParameterJdbcTemplate jdbc, PlatformTransactionManager transactionManager) {
        this.jdbc = jdbc;
        this.requiresNewTxTemplate = new TransactionTemplate(transactionManager);
        this.requiresNewTxTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * Non-mutating preview of the next auto-generated code for UI forms.
     * Does not increment the sequence counter.
     */
    public String previewNextCode(UUID companyId, CodeEntityType type, String scopeHint) {
        String scope = resolveScopeKey(type, scopeHint);
        String sql = """
                SELECT current_value
                  FROM code_sequences
                 WHERE company_id = :companyId
                   AND entity_type = :entityType
                   AND scope_key = :scopeKey
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("companyId", companyId)
                .addValue("entityType", type.name())
                .addValue("scopeKey", scope);

        Long current = jdbc.query(sql, params, rs -> rs.next() ? rs.getLong("current_value") : 0L);
        return formatCode(type, scope, (current == null ? 0L : current) + 1L);
    }

    /**
     * Atomically allocates the next sequence number using PostgreSQL ON CONFLICT DO UPDATE RETURNING.
     * Must be invoked inside an active transaction.
     */
    public String allocateNextCode(UUID companyId, CodeEntityType type, String scopeHint) {
        String scope = resolveScopeKey(type, scopeHint);
        String sql = """
                INSERT INTO code_sequences (company_id, entity_type, scope_key, current_value)
                VALUES (:companyId, :entityType, :scopeKey, 1)
                ON CONFLICT (company_id, entity_type, scope_key)
                DO UPDATE SET
                    current_value = code_sequences.current_value + 1,
                    updated_at = NOW()
                RETURNING current_value
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("companyId", companyId)
                .addValue("entityType", type.name())
                .addValue("scopeKey", scope);

        Long nextSeq = requiresNewTxTemplate.execute(
                status -> jdbc.queryForObject(sql, params, Long.class));
        return formatCode(type, scope, nextSeq != null ? nextSeq : 1L);
    }

    public boolean shouldAutoGenerate(String requestedCode, Boolean autoGenerateFlag) {
        return Boolean.TRUE.equals(autoGenerateFlag) || requestedCode == null || requestedCode.isBlank();
    }

    public String resolveCodeForCreate(
            UUID companyId,
            CodeEntityType type,
            String requestedCode,
            Boolean autoGenerateFlag,
            String scopeHint) {
        if (shouldAutoGenerate(requestedCode, autoGenerateFlag)) {
            return allocateNextCode(companyId, type, scopeHint);
        }
        return normalizeAndValidateCustomCode(requestedCode);
    }

    public String normalizeAndValidateCustomCode(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new IllegalArgumentException("Code cannot be blank when auto-generation is disabled.");
        }
        String normalized = rawCode.trim().toUpperCase();
        if (!CODE_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "Code must be 2-60 characters using only A-Z, 0-9, '-' or '_', and cannot start with '-' or '_'.");
        }
        return normalized;
    }

    /**
     * Executes an insert inside an isolated REQUIRES_NEW transaction so a unique constraint collision (23505)
     * from a previously entered manual code can safely bump the sequence and retry without
     * marking the outer transaction rollback-only.
     */
    public <T> T executeWithSavepointRetry(boolean autoGenerated, String entityLabel, Supplier<T> attemptSupplier) {
        int attempts = autoGenerated ? MAX_AUTO_RETRY_ATTEMPTS : 1;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                return requiresNewTxTemplate.execute(status -> attemptSupplier.get());
            } catch (DataIntegrityViolationException ex) {
                if (!isCodeUniqueViolation(ex)) {
                    throw ex;
                }
                if (autoGenerated && attempt < attempts) {
                    log.warn("Auto-generated {} code collided on attempt {}/{}; bumping sequence.",
                            entityLabel, attempt, attempts);
                    continue;
                }
                throw new ConflictException(entityLabel + " code already exists.");
            }
        }
        throw new ConflictException("Unable to allocate unique " + entityLabel + " code after retries.");
    }

    private boolean isCodeUniqueViolation(DataIntegrityViolationException ex) {
        Throwable root = ex.getMostSpecificCause();
        String msg = (root != null && root.getMessage() != null ? root.getMessage() : ex.getMessage());
        String lower = msg != null ? msg.toLowerCase(Locale.ROOT) : "";
        if (lower.contains("_email") || lower.contains("fk_")) {
            return false;
        }
        if (root instanceof SQLException sqlEx && sqlEx.getSQLState() != null) {
            return "23505".equals(sqlEx.getSQLState());
        }
        return lower.contains("duplicate key") || lower.contains("unique");
    }

    private String resolveScopeKey(CodeEntityType type, String scopeHint) {
        return switch (type) {
            case BRANCH -> {
                String cleaned = scopeHint == null
                        ? ""
                        : scopeHint.replaceAll("[^a-zA-Z0-9]", "").toUpperCase();
                yield cleaned.isEmpty() ? "GEN" : cleaned.substring(0, Math.min(3, cleaned.length()));
            }
            case EMPLOYEE, EMPLOYEE_LOAN -> String.valueOf(YearMonth.now(ZoneOffset.UTC).getYear());
            case PAYROLL_RUN -> YearMonth.now(ZoneOffset.UTC).toString();
            case PAYSLIP -> {
                YearMonth ym = YearMonth.now(ZoneOffset.UTC);
                yield String.format("%d%02d", ym.getYear(), ym.getMonthValue());
            }
            default -> "DEFAULT";
        };
    }

    private String formatCode(CodeEntityType type, String scope, long seq) {
        return switch (type) {
            case BRANCH -> "GEN".equals(scope)
                    ? String.format("BR-%04d", seq)
                    : String.format("BR-%s-%03d", scope, seq);
            case DEPARTMENT -> String.format("DEPT-%03d", seq);
            case DESIGNATION -> String.format("DESG-%03d", seq);
            case SHIFT -> String.format("SHF-%03d", seq);
            case EMPLOYEE -> String.format("EMP-%s-%05d", scope, seq);
            case LEAVE_POLICY -> String.format("LP-%03d", seq);
            case LEAVE_TYPE -> String.format("LT-%03d", seq);
            case SALARY_COMPONENT -> String.format("SC-%03d", seq);
            case SALARY_STRUCTURE -> String.format("SS-%03d", seq);
            case EMPLOYEE_LOAN -> String.format("LN-%s-%04d", scope, seq);
            case PAYSLIP -> String.format("PS-%s-%05d", scope, seq);
            case PAYROLL_RUN -> String.format("PR-%s-%02d", scope, seq);
            case FACE_CAMERA -> String.format("CAM-%03d", seq);
            case BIOMETRIC_DEVICE -> String.format("BIO-%03d", seq);
            case COST_CENTER -> String.format("CC-%03d", seq);
        };
    }
}
