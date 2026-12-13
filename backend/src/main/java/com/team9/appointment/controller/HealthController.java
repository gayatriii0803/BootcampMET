package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, String>>> healthCheck() {
        Map<String, String> payload = Map.of(
                "project", "TEAM 9 - Smart Appointment and Queue Management",
                "status", "UP",
                "module", "Module 1 - Project Setup & Database Entities"
        );
        return ResponseEntity.ok(ApiResponse.ok("Backend is running", payload));
    }
}
