package com.team9.appointment.controller;

import com.team9.appointment.dto.ApiResponse;
import com.team9.appointment.security.CustomUserDetails;
import com.team9.appointment.service.FavoriteService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/favorites")
@PreAuthorize("hasRole('CUSTOMER')")
public class FavoriteController {

    private final FavoriteService favoriteService;

    public FavoriteController(FavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    @GetMapping("/my")
    public ResponseEntity<ApiResponse<List<Long>>> getMyFavorites(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Favorites fetched", favoriteService.getMyFavoriteProviderIds(currentUser.getId()))
        );
    }

    @PostMapping("/{providerId}")
    public ResponseEntity<ApiResponse<Void>> addFavorite(
            @PathVariable Long providerId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        favoriteService.addFavorite(currentUser.getId(), providerId);
        return ResponseEntity.ok(ApiResponse.ok("Provider added to favorites", null));
    }

    @DeleteMapping("/{providerId}")
    public ResponseEntity<ApiResponse<Void>> removeFavorite(
            @PathVariable Long providerId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        favoriteService.removeFavorite(currentUser.getId(), providerId);
        return ResponseEntity.ok(ApiResponse.ok("Provider removed from favorites", null));
    }
}
