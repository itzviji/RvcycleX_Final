package com.revcyclexbackend.dto.response;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Data
public class DashboardResponse {

    // ── Summary Cards ──────────────────────────────────────────────────────────
    private BigDecimal totalBilledAmount;
    private BigDecimal totalInsurancePayments;
    private BigDecimal totalPatientPayments;
    private BigDecimal totalAdjustments;

    private long totalClaims;
    private long draftClaims;
    private long approvedClaims;
    private long deniedClaims;
    private long processedClaims;       // PAYMENT_PROCESSED

    private double denialRate;          // percentage

    // ── Pie Chart: Payment Distribution ───────────────────────────────────────
    // Ready to plug into any frontend chart library (Chart.js, Recharts, etc.)
    private PieChartData paymentPieChart;

    // ── Bar Chart: Denial Rate by Reason Code ──────────────────────────────────
    private BarChartData denialByReasonChart;

    // ── Bar Chart: Denial Rate by Category ────────────────────────────────────
    private BarChartData denialByCategoryChart;

    // ── Bar Chart: Claim Status Overview ──────────────────────────────────────
    private BarChartData claimStatusChart;

    // ── Inner chart types ──────────────────────────────────────────────────────

    @Data
    public static class PieChartData {
        private List<String> labels;          // ["Insurance Payment", "Patient Payment", "Adjustment"]
        private List<BigDecimal> values;       // [76.00, 0.00, 19.00]
        private List<Double> percentages;      // [80.0, 0.0, 20.0]
        private BigDecimal total;              // 95.00
    }

    @Data
    public static class BarChartData {
        private String title;
        private List<String> labels;          // x-axis
        private List<Long> values;            // y-axis (counts)
    }
}
