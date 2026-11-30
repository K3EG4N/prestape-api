package com.prestape.dto.request.me;

import com.prestape.constants.SecurityConstants;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "La contraseña actual es obligatoria")
        String currentPassword,

        @NotBlank(message = "La nueva contraseña es obligatoria")
        @Size(min = SecurityConstants.MIN_PASSWORD_LENGTH, max = 72,
                message = "La contraseña debe tener entre " + SecurityConstants.MIN_PASSWORD_LENGTH + " y 72 caracteres")
        String newPassword,

        @NotBlank(message = "La confirmación de contraseña es obligatoria")
        String confirmPassword
) {
}
