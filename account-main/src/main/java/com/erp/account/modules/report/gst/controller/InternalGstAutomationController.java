package com.erp.account.modules.report.gst.controller;

import com.erp.account.common.dto.response.ApiResponse;
import com.erp.account.modules.report.gst.dto.GstReportFilterDto;
import com.erp.account.modules.report.gst.dto.GstSummaryDto;
import com.erp.account.modules.report.gst.facade.GstReportFacade;
import com.erp.account.modules.report.gst.gstr2b.entity.Gstr2bReconciliation;
import com.erp.account.modules.report.gst.gstr2b.repository.Gstr2bReconciliationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Internal service-to-service endpoint for workflow-service GST compliance automations.
 * Secured by {@code AuthenticationFilter} via {@code X-Internal-Service-Token} and {@code X-Company-Id}.
 */
@RestController
@RequestMapping("/api/account/internal/gst")
@RequiredArgsConstructor
@Slf4j
public class InternalGstAutomationController {

    private final GstReportFacade gstReportFacade;
    private final Gstr2bReconciliationRepository gstr2bReconciliationRepository;

    @GetMapping("/compliance-summary")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getComplianceSummary(
            @RequestHeader("X-Company-Id") UUID companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {

        YearMonth currentMonth = YearMonth.now();
        LocalDate effectiveFrom = fromDate != null ? fromDate : currentMonth.atDay(1);
        LocalDate effectiveTo = toDate != null ? toDate : currentMonth.atEndOfMonth();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("companyId", companyId.toString());
        result.put("periodFrom", effectiveFrom.toString());
        result.put("periodTo", effectiveTo.toString());
        result.put("gstPeriod", currentMonth.toString());

        try {
            GstReportFilterDto filter = new GstReportFilterDto();
            filter.setCompanyId(companyId);
            filter.setFromDate(effectiveFrom);
            filter.setToDate(effectiveTo);
            GstSummaryDto summary = gstReportFacade.getGstSummary(filter);

            BigDecimal taxableAmount = summary.getTaxableAmount() != null ? summary.getTaxableAmount() : BigDecimal.ZERO;
            BigDecimal outputGst = summary.getOutputGst() != null ? summary.getOutputGst() : BigDecimal.ZERO;
            BigDecimal availableItc = summary.getAvailableItc() != null ? summary.getAvailableItc() : BigDecimal.ZERO;
            BigDecimal netLiability = summary.getNetGstLiability() != null ? summary.getNetGstLiability() : BigDecimal.ZERO;

            result.put("taxableAmount", taxableAmount);
            result.put("cgst", summary.getCgst() != null ? summary.getCgst() : BigDecimal.ZERO);
            result.put("sgst", summary.getSgst() != null ? summary.getSgst() : BigDecimal.ZERO);
            result.put("igst", summary.getIgst() != null ? summary.getIgst() : BigDecimal.ZERO);
            result.put("cess", summary.getCess() != null ? summary.getCess() : BigDecimal.ZERO);
            result.put("outputGst", outputGst);
            result.put("inputGst", summary.getInputGst() != null ? summary.getInputGst() : BigDecimal.ZERO);
            result.put("availableItc", availableItc);
            result.put("utilizedItc", summary.getUtilizedItc() != null ? summary.getUtilizedItc() : BigDecimal.ZERO);
            result.put("netGstPayable", netLiability);
            result.put("zeroRatedSupply", summary.getZeroRatedSupply() != null ? summary.getZeroRatedSupply() : BigDecimal.ZERO);
            result.put("gstr1Ready", taxableAmount.compareTo(BigDecimal.ZERO) > 0 || outputGst.compareTo(BigDecimal.ZERO) > 0);
            result.put("gstr3bReady", true);

            if (summary.getSummary() != null) {
                result.put("companyName", summary.getSummary().getCompanyName());
                result.put("gstin", summary.getSummary().getGstin());
                result.put("financialYear", summary.getSummary().getFinancialYear());
            }
        } catch (Exception ex) {
            log.warn("Could not compute full GST summary for company {}: {}", companyId, ex.getMessage());
            result.put("taxableAmount", BigDecimal.ZERO);
            result.put("outputGst", BigDecimal.ZERO);
            result.put("availableItc", BigDecimal.ZERO);
            result.put("netGstPayable", BigDecimal.ZERO);
            result.put("gstr1Ready", false);
            result.put("gstr3bReady", false);
            result.put("summaryWarning", ex.getMessage());
        }

        try {
            List<Gstr2bReconciliation> reconHistory =
                    gstr2bReconciliationRepository.findByCompanyIdOrderByReconciliationDateDesc(companyId);
            result.put("gstr2bReconciliationCount", reconHistory.size());
            if (!reconHistory.isEmpty()) {
                Gstr2bReconciliation latest = reconHistory.get(0);
                result.put("latestGstr2bReconciledAt", latest.getReconciliationDate() != null ? latest.getReconciliationDate().toString() : null);
                result.put("latestGstr2bStatus", latest.getMatchStatus() != null ? latest.getMatchStatus() : "COMPLETED");
            } else {
                result.put("latestGstr2bStatus", "PENDING");
            }
        } catch (Exception ex) {
            log.warn("Could not fetch GSTR-2B reconciliation history for company {}: {}", companyId, ex.getMessage());
            result.put("latestGstr2bStatus", "UNKNOWN");
        }

        return ResponseEntity.ok(ApiResponse.success(result, "GST compliance summary retrieved"));
    }
}
