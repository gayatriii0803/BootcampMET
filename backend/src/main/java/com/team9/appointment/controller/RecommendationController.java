package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.dto.slot.SlotRecommendationDto;
import com.team9.appointment.service.RecommendationService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<SlotRecommendationDto>>> getRecommendations(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate preferredDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime preferredTime,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) Long providerId,
            @RequestParam(required = false) Long branchId,
            @RequestParam(defaultValue = "6") int limit
    ) {
        List<SlotRecommendationDto> recs = recommendationService.getRecommendations(
                preferredDate,
                preferredTime,
                department,
                providerId,
                branchId,
                limit
        );
        return ResponseEntity.ok(ApiResponse.ok("Smart slot recommendations generated", recs));
    }
}
