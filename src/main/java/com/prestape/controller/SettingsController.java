package com.prestape.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import com.prestape.dto.CustomUserDetails;
import com.prestape.dto.common.ApiResponse;
import com.prestape.dto.request.settings.UpdateSettingsRequest;
import com.prestape.dto.response.SettingsResponse;
import com.prestape.service.SettingsService;

import jakarta.validation.Valid;

/**
 * Configuración operativa del laboratorio ({@code /api/settings}): horario de atención,
 * reglas de préstamo y límites por rol. Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
 */
@RestController
@RequestMapping("/api/settings")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
public class SettingsController {

    private final SettingsService settingsService;

    public SettingsController(SettingsService settingsService) {
        this.settingsService = settingsService;
    }

    /**
     * Devuelve la configuración vigente.
     *
     * @return reglas, horario y límites por rol
     */
    @GetMapping
    public ApiResponse<SettingsResponse> get() {
        return ApiResponse.ok(settingsService.get());
    }

    /**
     * Reemplaza la configuración. El horario debe cubrir cada día de la semana una
     * sola vez y abrir al menos un día.
     *
     * @param request nueva configuración
     * @param currentUser responsable del cambio (queda en el log)
     */
    @PutMapping
    public ApiResponse<Void> update(
            @Valid @RequestBody UpdateSettingsRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        settingsService.update(request, currentUser);
        return ApiResponse.success("Configuración actualizada correctamente");
    }
}
