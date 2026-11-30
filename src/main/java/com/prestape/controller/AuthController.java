package com.prestape.controller;

import com.prestape.dto.common.ApiResponse;
import com.prestape.dto.request.LoginRequest;
import com.prestape.dto.request.RegisterRequest;
import com.prestape.dto.response.LoginResponse;
import com.prestape.dto.response.RegisterResponse;
import com.prestape.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints públicos de autenticación ({@code /api/auth}).
 *
 * <p>Son las únicas rutas de negocio accesibles sin token. Están protegidas por
 * {@link com.prestape.security.AuthRateLimitFilter} (límite por IP) y, en el login,
 * por {@link com.prestape.security.LoginAttemptService} (bloqueo por email).</p>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService _authService;

    public AuthController(AuthService authService) {
        _authService = authService;
    }

    /**
     * Inicia sesión con email y contraseña.
     *
     * @param request credenciales del usuario
     * @return token JWT firmado para enviar en la cabecera {@code Authorization: Bearer}
     */
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok("Acceso correcto",_authService.login(request));
    }

    /**
     * Registra una cuenta de estudiante o docente e inicia su sesión.
     *
     * <p>El rol se deriva del tipo de usuario; nunca se aceptan roles de gestión desde este endpoint.
     * La cuenta queda con el perfil pendiente hasta completar {@code POST /api/me/profile}.</p>
     *
     * @param request tipo de usuario, email y contraseña (política: 8–72 caracteres, mayúscula, minúscula y número)
     * @return token JWT de la nueva cuenta
     */
    @PostMapping("/register")
    public ApiResponse<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok("Usuario creado correctamente",_authService.register(request));
    }
}
