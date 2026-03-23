package com.revcyclexbackend.controller;

import com.revcyclexbackend.dto.response.ApiResponse;
import com.revcyclexbackend.dto.response.DashboardResponse;
import com.revcyclexbackend.dto.response.DashboardResponse.BarChartData;
import com.revcyclexbackend.dto.response.DashboardResponse.PieChartData;
import com.revcyclexbackend.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
@PreAuthorize("hasAnyRole('ADMIN', 'FRONT_DESK', 'MEDICAL_CODER', 'BILLER', 'DENIAL_ANALYST', 'PAYMENT_POSTER')")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    // Full dashboard — all summary cards + all charts in one call
    @GetMapping
    public ResponseEntity<ApiResponse<DashboardResponse>> getDashboard() {
        return ResponseEntity.ok(ApiResponse.success(dashboardService.getDashboard()));
    }

    // Pie chart — Insurance vs Patient vs Adjustment payment split
    @GetMapping("/payment-pie-chart")
    public ResponseEntity<ApiResponse<PieChartData>> getPaymentPieChart() {
        return ResponseEntity.ok(ApiResponse.success(
                "Payment distribution pie chart", dashboardService.getPaymentPieChart()));
    }

    // Bar chart — Denial count grouped by reason code
    @GetMapping("/denial-by-reason-chart")
    public ResponseEntity<ApiResponse<BarChartData>> getDenialByReasonChart() {
        return ResponseEntity.ok(ApiResponse.success(
                "Denial rate by reason code", dashboardService.getDenialBarChart()));
    }

    // Bar chart — Denial count grouped by category
    @GetMapping("/denial-by-category-chart")
    public ResponseEntity<ApiResponse<BarChartData>> getDenialByCategoryChart() {
        return ResponseEntity.ok(ApiResponse.success(
                "Denial rate by category", dashboardService.getDenialByCategoryChart()));
    }
}
