package com.example.DebitCopybook.controller;

import com.example.DebitCopybook.dao.entity.UserEntity;
import com.example.DebitCopybook.model.request.DeviceTokenRequestDto;
import com.example.DebitCopybook.service.DeviceTokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RequiredArgsConstructor
@RestController
@RequestMapping("api/v1/device-tokens")
@Tag(name = "Cihaz Tokeni Controller", description = "Bildiriş üçün telefon tokenləri")
public class DeviceTokenController {

    private final DeviceTokenService deviceTokenService;

    @Operation(summary = "Telefon tokenini qeydiyyata al")
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<Void> register(@AuthenticationPrincipal UserEntity user,
                                         @Valid @RequestBody DeviceTokenRequestDto dto) {
        deviceTokenService.register(user.getId(), dto.getToken());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Telefon tokenini sil (çıxış zamanı)")
    @PostMapping("/remove")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<Void> remove(@AuthenticationPrincipal UserEntity user,
                                       @Valid @RequestBody DeviceTokenRequestDto dto) {
        deviceTokenService.remove(user.getId(), dto.getToken());
        return ResponseEntity.noContent().build();
    }
}