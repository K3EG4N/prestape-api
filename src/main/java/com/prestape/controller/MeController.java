package com.prestape.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.prestape.dto.CustomUserDetails;
import com.prestape.dto.common.ApiResponse;
import com.prestape.dto.request.me.ChangePasswordRequest;
import com.prestape.dto.request.me.UpdateProfileRequest;
import com.prestape.dto.request.person.create.CreatePersonRequest;
import com.prestape.dto.response.MeResponse;
import com.prestape.dto.response.PersonSummaryResponse;
import com.prestape.service.UserService;

import jakarta.validation.Valid;

/**
 * Datos del usuario autenticado ({@code /api/me}).
 *
 * <p>Siempre opera sobre el usuario del token, nunca sobre un identificador recibido.</p>
 */
@RestController
@RequestMapping("/api/me")
public class MeController {

    private final UserService userService;

    public MeController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Devuelve la cuenta, roles y perfil del usuario autenticado.
     *
     * @param user usuario autenticado
     * @return datos de la sesión actual
     */
    @GetMapping
    public ApiResponse<MeResponse> me(@AuthenticationPrincipal CustomUserDetails user) {
        return ApiResponse.ok(userService.getMe(user.getId()));
    }

    /**
     * Completa los datos personales obligatorios tras el registro. Hasta hacerlo,
     * {@link com.prestape.security.IncompleteProfileFilter} bloquea el resto de la API.
     *
     * @param user usuario autenticado
     * @param request DNI, nombres, apellidos y celular
     */
    @PostMapping("/profile")
    public ApiResponse<Void> completeProfile(@AuthenticationPrincipal CustomUserDetails user,
                                             @Valid @RequestBody CreatePersonRequest request) {
        userService.completeProfile(user.getId(), request);
        return ApiResponse.success("Perfil completado correctamente");
    }

    @GetMapping("/profile")
    public ApiResponse<PersonSummaryResponse> profile(@AuthenticationPrincipal CustomUserDetails user) {
        return ApiResponse.ok(userService.getMyProfile(user.getId()));
    }

    @PutMapping("/profile")
    public ApiResponse<Void> updateProfile(@AuthenticationPrincipal CustomUserDetails user,
                                           @Valid @RequestBody UpdateProfileRequest request) {
        userService.updateMyProfile(user.getId(), request);
        return ApiResponse.success("Perfil actualizado correctamente");
    }

    @PutMapping("/password")
    public ApiResponse<Void> changePassword(@AuthenticationPrincipal CustomUserDetails user,
                                            @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(user.getId(), request);
        return ApiResponse.success("Contraseña actualizada correctamente");
    }
}
