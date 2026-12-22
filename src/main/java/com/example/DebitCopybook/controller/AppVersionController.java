package com.example.DebitCopybook.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/app")
@CrossOrigin(origins = "*")
public class AppVersionController {

    // Məcburi yenilənmə üçün minimum build nömrəsi.
    // Bundan aşağı versiyalar yeniləmə səhifəsinə düşür.
    private static final int MIN_VERSION = 41;
//ne deyir
    @GetMapping("/min-version")
    public ResponseEntity<Map<String, Integer>> getMinVersion() {
        return ResponseEntity.ok(Map.of("minVersion", MIN_VERSION));
    }
}