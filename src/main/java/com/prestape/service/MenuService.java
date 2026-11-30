package com.prestape.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.prestape.dto.response.MenuResponse;
import com.prestape.repository.MenuRepository;

/**
 * Menús de navegación del cliente web filtrados por los roles del usuario.
 */
@Service
public class MenuService {
    private final MenuRepository menuRepository;

    public MenuService(MenuRepository menuRepository) {
        this.menuRepository = menuRepository;
    }

    /**
     * Devuelve los menús visibles para los roles de un usuario.
     *
     * @param userId cuenta autenticada
     * @return menús ordenados
     */
    @Transactional(readOnly = true)
    public List<MenuResponse> getMenusByUserId(Long userId) {
        return menuRepository.findVisibleByUserId(userId).stream()
                .map(MenuResponse::from)
                .toList();
    }
}
