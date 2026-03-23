package com.revcyclexbackend.controller;

import com.revcyclexbackend.dto.request.CreateUserRequest;
import com.revcyclexbackend.dto.response.ApiResponse;
import com.revcyclexbackend.dto.response.UserResponse;
import com.revcyclexbackend.entity.AuditLog;
import com.revcyclexbackend.entity.Payer;
import com.revcyclexbackend.service.AuditLogService;
import com.revcyclexbackend.service.PayerService;
import com.revcyclexbackend.service.UserService;
import com.revcyclexbackend.util.SecurityHelper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminController {

    private final UserService userService;
    private final PayerService payerService;
    private final AuditLogService auditLogService;
    private final SecurityHelper securityHelper;

    @PostMapping("/users")
    public ResponseEntity<ApiResponse<UserResponse>> createUser(@Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.ok(ApiResponse.success("User created",
                userService.createUser(request, securityHelper.getCurrentUserId())));
    }

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<List<UserResponse>>> getAllUsers() {
        return ResponseEntity.ok(ApiResponse.success(userService.getAllUsers()));
    }

    @GetMapping("/users/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> getUser(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(userService.getUserById(id)));
    }

    @PatchMapping("/users/{id}/toggle-active")
    public ResponseEntity<ApiResponse<UserResponse>> toggleUserActive(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("User status updated",
                userService.toggleUserActive(id, securityHelper.getCurrentUserId())));
    }

    @GetMapping("/users/role/{roleName}")
    public ResponseEntity<ApiResponse<List<UserResponse>>> getUsersByRole(@PathVariable String roleName) {
        return ResponseEntity.ok(ApiResponse.success(userService.getUsersByRole(roleName)));
    }

    @GetMapping("/payers")
    public ResponseEntity<ApiResponse<List<Payer>>> getAllPayers() {
        return ResponseEntity.ok(ApiResponse.success(payerService.getAllPayers()));
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<ApiResponse<List<AuditLog>>> getRecentAuditLogs(
            @RequestParam(defaultValue = "100") int limit) {
        return ResponseEntity.ok(ApiResponse.success(auditLogService.getRecentLogs(limit)));
    }

    @GetMapping("/audit-logs/entity/{type}/{id}")
    public ResponseEntity<ApiResponse<List<AuditLog>>> getAuditByEntity(
            @PathVariable String type, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(auditLogService.getLogsByEntity(type, id)));
    }
}
