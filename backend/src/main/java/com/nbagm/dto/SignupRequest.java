package com.nbagm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignupRequest(
        @NotBlank
        @Pattern(regexp = "^[A-Za-z0-9_]{4,20}$", message = "영문, 숫자, _ 로 4~20자여야 합니다.")
        String username,

        @NotBlank
        @Size(min = 8, max = 64, message = "8~64자여야 합니다.")
        String password
) {}
