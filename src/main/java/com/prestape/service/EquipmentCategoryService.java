package com.prestape.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.prestape.config.ReportProperties;
import com.prestape.constants.CategoryConstants;
import com.prestape.dto.common.PageResponse;
import com.prestape.dto.common.PaginationRequest;
import com.prestape.dto.common.SelectOption;
import com.prestape.dto.request.category.create.CreateCategoryRequest;
import com.prestape.dto.request.category.update.UpdateCategoryRequest;
import com.prestape.dto.response.EquipmentCategoryListResponse;
import com.prestape.entity.EquipmentCategory;
import com.prestape.exception.custom.BusinessException;
import com.prestape.exception.custom.ConflictException;
import com.prestape.exception.custom.ResourceNotFoundException;
import com.prestape.repository.EquipmentCategoryRepository;
import com.prestape.repository.EquipmentRepository;
import com.prestape.specifications.EquipmentCategorySpecifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.prestape.util.TextUtils;
import org.springframework.util.StringUtils;

/**
 * Categorías de equipos. Los nombres son únicos y no se elimina una categoría en uso.
 */
@Service
public class EquipmentCategoryService {

    private static final Logger log = LoggerFactory.getLogger(EquipmentCategoryService.class);

    private final EquipmentCategoryRepository categoryRepository;
    private final EquipmentRepository equipmentRepository;
    private final ReportProperties reportProperties;

    public EquipmentCategoryService(
            EquipmentCategoryRepository categoryRepository,
            EquipmentRepository equipmentRepository,
            ReportProperties reportProperties
    ) {
        this.categoryRepository = categoryRepository;
        this.equipmentRepository = equipmentRepository;
        this.reportProperties = reportProperties;
    }

    /**
     * Lista categorías paginadas con la cantidad de equipos de cada una.
     *
     * @param pagination página (desde 1), tamaño y búsqueda
     * @return página de categorías
     */
    @Transactional(readOnly = true)
    public PageResponse<EquipmentCategoryListResponse> list(PaginationRequest pagination) {
        Page<EquipmentCategory> categories = categoryRepository.findAll(
                buildSpecification(pagination.search()), pagination.toPageable(CategoryConstants.DEFAULT_SORT));

        Map<Long, Long> countByCategoryId = countEquipmentByCategory(categories.map(EquipmentCategory::getId).toList());

        return PageResponse.from(categories.map(c ->
                EquipmentCategoryListResponse.from(c, countByCategoryId.getOrDefault(c.getId(), 0L))));
    }

    /**
     * Obtiene todas las categorías filtradas para el reporte Excel.
     *
     * <p>Rechaza la exportación si el resultado supera {@code app.report.max-rows}
     * ({@code REPORT_MAX_ROWS}) para no generar archivos que agoten la memoria.</p>
     *
     * @param search texto de búsqueda opcional
     * @return categorías a exportar
     */
    @Transactional(readOnly = true)
    public List<EquipmentCategoryListResponse> listForExport(String search) {
        Specification<EquipmentCategory> spec = buildSpecification(search);

        int maxRows = reportProperties.maxRows();
        if (categoryRepository.count(spec) > maxRows) {
            throw new BusinessException(
                    "La exportación supera las " + maxRows + " filas. Aplica más filtros");
        }

        List<EquipmentCategory> categories = categoryRepository.findAll(spec, CategoryConstants.DEFAULT_SORT);
        Map<Long, Long> countByCategoryId = countEquipmentByCategory(categories.stream().map(EquipmentCategory::getId).toList());

        return categories.stream()
                .map(c -> EquipmentCategoryListResponse.from(c, countByCategoryId.getOrDefault(c.getId(), 0L)))
                .toList();
    }

    /**
     * Categorías como opciones para selectores.
     *
     * @return opciones ordenadas por nombre
     */
    @Transactional(readOnly = true)
    public List<SelectOption> options() {
        return categoryRepository.findAll(CategoryConstants.DEFAULT_SORT).stream()
                .map(category -> new SelectOption(category.getId(), category.getName(), category.getDescription()))
                .toList();
    }

    /**
     * Actualiza una categoría validando que el nombre siga siendo único.
     *
     * @param id categoría a modificar
     * @param request nuevos datos
     */
    @Transactional
    public void create(CreateCategoryRequest request) {
        String name = request.name().trim();

        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Ya existe una categoría con ese nombre");
        }

        EquipmentCategory category = new EquipmentCategory();
        category.setName(name);
        category.setDescription(TextUtils.trimToNull(request.description()));

        EquipmentCategory saved = categoryRepository.save(category);
        log.info("Categoría creada: categoryId={}", saved.getId());
    }

    @Transactional
    public void update(Long id, UpdateCategoryRequest request) {
        EquipmentCategory category = findCategory(id);
        String name = request.name().trim();

        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("Ya existe una categoría con ese nombre");
        }

        category.setName(name);
        category.setDescription(TextUtils.trimToNull(request.description()));
        log.info("Categoría actualizada: categoryId={}", id);
    }

    /**
     * Elimina una categoría si no tiene equipos asociados.
     *
     * @param id categoría a eliminar
     */
    @Transactional
    public void delete(Long id) {
        EquipmentCategory category = findCategory(id);

        long equipmentCount = equipmentRepository.countByCategoryId(id);
        if (equipmentCount > 0) {
            throw new BusinessException(
                    "No se puede eliminar la categoría porque tiene " + equipmentCount + " equipos asociados");
        }

        categoryRepository.delete(category);
        log.info("Categoría eliminada: categoryId={}", id);
    }

    private Specification<EquipmentCategory> buildSpecification(String search) {
        return StringUtils.hasText(search)
                ? EquipmentCategorySpecifications.matchesSearch(search.trim())
                : Specification.unrestricted();
    }

    private EquipmentCategory findCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada"));
    }

    private Map<Long, Long> countEquipmentByCategory(List<Long> categoryIds) {
        if (categoryIds.isEmpty()) {
            return Map.of();
        }
        return equipmentRepository.countByCategoryIds(categoryIds).stream()
                .collect(Collectors.toMap(
                        EquipmentRepository.CategoryCount::getCategoryId,
                        EquipmentRepository.CategoryCount::getTotal));
    }
}
