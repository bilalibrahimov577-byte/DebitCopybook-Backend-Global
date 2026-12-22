package com.example.DebitCopybook.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DeviceTokenRequestDto {

    @NotBlank
    @Size(max = 512)
    private String token;
}
