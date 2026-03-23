package com.revcyclexbackend.service;

import com.revcyclexbackend.dto.response.DashboardResponse;
import com.revcyclexbackend.dto.response.DashboardResponse.BarChartData;
import com.revcyclexbackend.dto.response.DashboardResponse.PieChartData;
import com.revcyclexbackend.repository.ClaimRepository;
import com.revcyclexbackend.repository.DenialRepository;
import com.revcyclexbackend.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final ClaimRepository claimRepository;
    private final PaymentRepository paymentRepository;
    private final DenialRepository denialRepository;

    @Transactional(readOnly = true)
    public DashboardResponse getDashboard() {
        DashboardResponse dash = new DashboardResponse();

        // ── Summary Cards ────────────────────────────────────────────────────

        BigDecimal totalBilled = claimRepository.findByIsDeletedFalse().stream()
                .filter(c -> c.getTotalBilledAmount() != null)
                .map(c -> c.getTotalBilledAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        dash.setTotalBilledAmount(totalBilled);

        BigDecimal insurancePaid = paymentRepository.sumInsurancePayments();
        BigDecimal patientPaid   = paymentRepository.sumPatientPayments();
        BigDecimal adjustments   = paymentRepository.sumAdjustments();

        dash.setTotalInsurancePayments(insurancePaid);
        dash.setTotalPatientPayments(patientPaid);
        dash.setTotalAdjustments(adjustments);

        long total     = claimRepository.countTotal();
        long draft     = claimRepository.countByStatus("DRAFT");
        long approved  = claimRepository.countByStatus("APPROVED");
        long denied    = claimRepository.countByStatus("DENIED");
        long processed = claimRepository.countByStatus("PAYMENT_PROCESSED");

        dash.setTotalClaims(total);
        dash.setDraftClaims(draft);
        dash.setApprovedClaims(approved);
        dash.setDeniedClaims(denied);
        dash.setProcessedClaims(processed);
        dash.setDenialRate(total > 0 ? round2((double) denied / total * 100) : 0.0);

        // ── Pie Chart: Payment Distribution ──────────────────────────────────
        dash.setPaymentPieChart(buildPaymentPieChart(insurancePaid, patientPaid, adjustments));

        // ── Bar Chart: Denials by Reason Code ────────────────────────────────
        dash.setDenialByReasonChart(buildBarChart(
                "Denials by Reason Code",
                denialRepository.countByReasonCode()));

        // ── Bar Chart: Denials by Category ───────────────────────────────────
        dash.setDenialByCategoryChart(buildBarChart(
                "Denials by Category",
                denialRepository.countByCategory()));

        // ── Bar Chart: Claim Status Overview ─────────────────────────────────
        BarChartData statusChart = new BarChartData();
        statusChart.setTitle("Claim Status Overview");
        statusChart.setLabels(List.of("DRAFT", "APPROVED", "DENIED", "PAYMENT_PROCESSED"));
        statusChart.setValues(List.of(draft, approved, denied, processed));
        dash.setClaimStatusChart(statusChart);

        return dash;
    }

    // ── Separate chart endpoints ──────────────────────────────────────────────

    @Transactional(readOnly = true)
    public PieChartData getPaymentPieChart() {
        return buildPaymentPieChart(
                paymentRepository.sumInsurancePayments(),
                paymentRepository.sumPatientPayments(),
                paymentRepository.sumAdjustments());
    }

    @Transactional(readOnly = true)
    public BarChartData getDenialBarChart() {
        return buildBarChart("Denials by Reason Code", denialRepository.countByReasonCode());
    }

    @Transactional(readOnly = true)
    public BarChartData getDenialByCategoryChart() {
        return buildBarChart("Denials by Category", denialRepository.countByCategory());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private PieChartData buildPaymentPieChart(BigDecimal insurance, BigDecimal patient, BigDecimal adjustment) {
        BigDecimal ins  = insurance   != null ? insurance   : BigDecimal.ZERO;
        BigDecimal pat  = patient     != null ? patient     : BigDecimal.ZERO;
        BigDecimal adj  = adjustment  != null ? adjustment  : BigDecimal.ZERO;
        BigDecimal total = ins.add(pat).add(adj);

        List<Double> percentages = new ArrayList<>();
        if (total.compareTo(BigDecimal.ZERO) > 0) {
            percentages.add(round2(ins.divide(total, 4, RoundingMode.HALF_UP).doubleValue() * 100));
            percentages.add(round2(pat.divide(total, 4, RoundingMode.HALF_UP).doubleValue() * 100));
            percentages.add(round2(adj.divide(total, 4, RoundingMode.HALF_UP).doubleValue() * 100));
        } else {
            percentages.addAll(List.of(0.0, 0.0, 0.0));
        }

        PieChartData chart = new PieChartData();
        chart.setLabels(List.of("Insurance Payment", "Patient Payment", "Adjustment (Write-off)"));
        chart.setValues(List.of(ins, pat, adj));
        chart.setPercentages(percentages);
        chart.setTotal(total);
        return chart;
    }

    private BarChartData buildBarChart(String title, List<Object[]> rows) {
        List<String> labels = new ArrayList<>();
        List<Long> values   = new ArrayList<>();
        for (Object[] row : rows) {
            labels.add(row[0] != null ? (String) row[0] : "UNKNOWN");
            values.add((Long) row[1]);
        }
        BarChartData chart = new BarChartData();
        chart.setTitle(title);
        chart.setLabels(labels);
        chart.setValues(values);
        return chart;
    }

    private double round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
