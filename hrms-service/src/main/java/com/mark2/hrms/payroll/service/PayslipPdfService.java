package com.mark2.hrms.payroll.service;

import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.employee.entity.Employee;
import com.mark2.hrms.employee.repository.EmployeeRepository;
import com.mark2.hrms.payroll.entity.PayrollItem;
import com.mark2.hrms.payroll.entity.PayrollItemComponent;
import com.mark2.hrms.payroll.entity.PayrollRun;
import com.mark2.hrms.payroll.entity.Payslip;
import com.mark2.hrms.payroll.repository.PayrollItemComponentRepository;
import com.mark2.hrms.payroll.repository.PayrollItemRepository;
import com.mark2.hrms.payroll.repository.PayrollRunRepository;
import com.mark2.hrms.payroll.repository.PayslipRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PayslipPdfService {

    private final PayslipRepository payslipRepository;
    private final PayrollItemRepository payrollItemRepository;
    private final PayrollRunRepository payrollRunRepository;
    private final PayrollItemComponentRepository componentRepository;
    private final EmployeeRepository employeeRepository;

    @Transactional(readOnly = true)
    public byte[] generatePayslipPdf(UUID payslipId) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Payslip payslip = payslipRepository.findByIdAndCompanyId(payslipId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payslip not found: " + payslipId));

        PayrollItem item = payrollItemRepository.findByIdAndCompanyIdAndIsDeletedFalse(payslip.getPayrollItemId(), companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll item not found: " + payslip.getPayrollItemId()));

        PayrollRun run = payrollRunRepository.findByIdAndCompanyIdAndIsDeletedFalse(item.getPayrollRunId(), companyId)
                .orElse(null);

        Employee employee = employeeRepository.findByIdAndCompanyIdAndIsDeletedFalse(payslip.getEmployeeId(), companyId)
                .orElse(null);

        List<PayrollItemComponent> components = componentRepository
                .findAllByCompanyIdAndPayrollItemId(companyId, item.getId());

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(30, 58, 138));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.DARK_GRAY);
            Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, new Color(30, 58, 138));
            Font labelFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.BLACK);
            Font valueFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);

            Paragraph header = new Paragraph("Mark2 Cloud ERP — Employee Payslip", titleFont);
            header.setSpacingAfter(4f);
            doc.add(header);

            String periodText = String.format("Payslip #: %s   |   Period: %02d/%d   |   Company: %s",
                    payslip.getPayslipNumber(),
                    payslip.getPayrollMonth(),
                    payslip.getPayrollYear(),
                    companyId.toString().substring(0, 8));
            Paragraph sub = new Paragraph(periodText, subFont);
            sub.setSpacingAfter(12f);
            doc.add(sub);

            // Employee & Attendance Info
            PdfPTable infoTable = new PdfPTable(4);
            infoTable.setWidthPercentage(100);
            infoTable.setSpacingAfter(12f);
            addCell(infoTable, "Employee Name", labelFont, true);
            addCell(infoTable, employee != null ? safe(employee.getFullName()) : payslip.getEmployeeId().toString(), valueFont, false);
            addCell(infoTable, "Employee Code", labelFont, true);
            addCell(infoTable, employee != null ? safe(employee.getEmployeeCode()) : "-", valueFont, false);

            addCell(infoTable, "Work Email", labelFont, true);
            addCell(infoTable, employee != null ? safe(employee.getWorkEmail()) : "-", valueFont, false);
            addCell(infoTable, "Run Status", labelFont, true);
            addCell(infoTable, run != null && run.getStatus() != null ? run.getStatus().name() : "-", valueFont, false);

            addCell(infoTable, "Working / Present", labelFont, true);
            addCell(infoTable, fmt(item.getWorkingDays()) + " / " + fmt(item.getPresentDays()), valueFont, false);
            addCell(infoTable, "Paid Leave / LWP", labelFont, true);
            addCell(infoTable, fmt(item.getPaidLeaveDays()) + " / " + fmt(item.getLwpDays()), valueFont, false);
            doc.add(infoTable);

            // Earnings & Components Breakdown
            Paragraph compHeading = new Paragraph("Earnings & Component Breakdown", sectionFont);
            compHeading.setSpacingAfter(6f);
            doc.add(compHeading);

            PdfPTable compTable = new PdfPTable(3);
            compTable.setWidthPercentage(100);
            compTable.setSpacingAfter(12f);
            addCell(compTable, "Component", labelFont, true);
            addCell(compTable, "Type", labelFont, true);
            addCell(compTable, "Amount", labelFont, true);

            if (components.isEmpty()) {
                addCell(compTable, "Gross Earnings", valueFont, false);
                addCell(compTable, "EARNING", valueFont, false);
                addCell(compTable, fmt(item.getGrossEarnings()), valueFont, false);
            } else {
                for (PayrollItemComponent c : components) {
                    addCell(compTable, c.getComponentName() + " (" + c.getComponentCode() + ")", valueFont, false);
                    addCell(compTable, c.getComponentType().name(), valueFont, false);
                    addCell(compTable, fmt(c.getAmount()), valueFont, false);
                }
            }
            if (item.getArrearsPay() != null && item.getArrearsPay().compareTo(BigDecimal.ZERO) > 0) {
                addCell(compTable, "Arrears Pay", valueFont, false);
                addCell(compTable, "EARNING", valueFont, false);
                addCell(compTable, fmt(item.getArrearsPay()), valueFont, false);
            }
            doc.add(compTable);

            // Statutory & Recoveries
            Paragraph statHeading = new Paragraph("Statutory Deductions, Contributions & Recoveries", sectionFont);
            statHeading.setSpacingAfter(6f);
            doc.add(statHeading);

            PdfPTable statTable = new PdfPTable(4);
            statTable.setWidthPercentage(100);
            statTable.setSpacingAfter(12f);
            addCell(statTable, "PF (Employee)", labelFont, true);
            addCell(statTable, fmt(item.getPfDeduction()), valueFont, false);
            addCell(statTable, "PF (Employer)", labelFont, true);
            addCell(statTable, fmt(item.getEmployerPfContribution()), valueFont, false);

            addCell(statTable, "ESI (Employee)", labelFont, true);
            addCell(statTable, fmt(item.getEsiDeduction()), valueFont, false);
            addCell(statTable, "ESI (Employer)", labelFont, true);
            addCell(statTable, fmt(item.getEmployerEsiContribution()), valueFont, false);

            addCell(statTable, "Professional Tax", labelFont, true);
            addCell(statTable, fmt(item.getPtDeduction()), valueFont, false);
            addCell(statTable, "TDS", labelFont, true);
            addCell(statTable, fmt(item.getTdsDeduction()), valueFont, false);

            addCell(statTable, "LWF (Employee)", labelFont, true);
            addCell(statTable, fmt(item.getLwfEmployeeDeduction()), valueFont, false);
            addCell(statTable, "Gratuity Accrual", labelFont, true);
            addCell(statTable, fmt(item.getGratuityAccrual()), valueFont, false);

            addCell(statTable, "LWP Deduction", labelFont, true);
            addCell(statTable, fmt(item.getLwpDeduction()), valueFont, false);
            addCell(statTable, "Advance Recovery", labelFont, true);
            addCell(statTable, fmt(item.getAdvanceDeduction()), valueFont, false);

            addCell(statTable, "Loan EMI", labelFont, true);
            addCell(statTable, fmt(item.getLoanDeduction()), valueFont, false);
            addCell(statTable, "Other Deductions", labelFont, true);
            addCell(statTable, fmt(item.getOtherDeductions()), valueFont, false);
            doc.add(statTable);

            // Net Pay Summary
            PdfPTable summaryTable = new PdfPTable(3);
            summaryTable.setWidthPercentage(100);
            addCell(summaryTable, "Gross Earnings: " + fmt(item.getGrossEarnings()), labelFont, true);
            addCell(summaryTable, "Total Deductions: " + fmt(item.getTotalDeductions()), labelFont, true);
            addCell(summaryTable, "Net Pay: " + fmt(item.getNetPay()), labelFont, true);
            doc.add(summaryTable);

            doc.close();
            byte[] pdfBytes = baos.toByteArray();
            log.info("Generated payslip PDF: companyId={}, payslipId={}, sizeBytes={}",
                    companyId, payslipId, pdfBytes.length);
            return pdfBytes;
        } catch (Exception ex) {
            log.error("Failed to generate payslip PDF: companyId={}, payslipId={}, error={}",
                    companyId, payslipId, ex.getMessage());
            throw new IllegalStateException("Failed to generate payslip PDF", ex);
        }
    }

    private void addCell(PdfPTable table, String text, Font font, boolean shaded) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "-", font));
        cell.setPadding(6f);
        if (shaded) {
            cell.setBackgroundColor(new Color(241, 245, 249));
        }
        table.addCell(cell);
    }

    private String fmt(BigDecimal val) {
        return val != null ? val.toPlainString() : "0.00";
    }

    private String safe(String val) {
        return val != null ? val : "-";
    }
}
