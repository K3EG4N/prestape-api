package com.prestape.report;

import static com.prestape.report.ExcelTestSupport.headers;
import static com.prestape.report.ExcelTestSupport.open;
import static com.prestape.report.ExcelTestSupport.value;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.Instant;
import java.util.List;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.prestape.dto.response.KitListResponse;
import com.prestape.dto.response.KitListResponse.ItemInfo;
import com.prestape.entity.enums.EquipmentAvailability;
import com.prestape.entity.enums.EquipmentCondition;
import com.prestape.entity.enums.KitAvailability;
import com.prestape.report.configuration.ReportFileConfiguration;

@DisplayName("Reporte Excel de kits")
class KitExcelReportTest {

    private final KitExcelReport report = new KitExcelReport(ExcelTestSupport.writer());

    private static final Instant REGISTRO = Instant.parse("2026-10-01T15:00:00Z");

    @Test
    @DisplayName("Genera la hoja Kits con sus encabezados y nombre de archivo")
    void hojaYEncabezados() throws IOException {
        ReportFileConfiguration file = report.generate(List.of());

        assertThat(file.filename()).startsWith("reporte_kits_").endsWith(".xlsx");
        try (Workbook workbook = open(file)) {
            assertThat(headers(workbook.getSheet("Kits"))).containsExactly(
                    "N°", "Código", "Nombre", "Disponibilidad", "Cantidad de equipos", "Equipos",
                    "Descripción", "Fecha de registro");
        }
    }

    @Test
    @DisplayName("Lista los equipos del kit como 'código - nombre' y cuenta la cantidad")
    void equiposDelKit() throws IOException {
        KitListResponse kit = new KitListResponse(1L, "KIT-001", "Kit de electrónica", "Kit básico",
                KitAvailability.AVAILABLE, List.of(
                        new ItemInfo(1L, "EQ-0001", "Multímetro", EquipmentAvailability.AVAILABLE, EquipmentCondition.GOOD),
                        new ItemInfo(2L, "EQ-0002", "Protoboard", EquipmentAvailability.AVAILABLE, EquipmentCondition.GOOD)),
                REGISTRO);

        try (Workbook workbook = open(report.generate(List.of(kit)))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(value(sheet, 1, "Código")).isEqualTo("KIT-001");
            assertThat(value(sheet, 1, "Nombre")).isEqualTo("Kit de electrónica");
            assertThat(value(sheet, 1, "Disponibilidad")).isEqualTo("Disponible");
            assertThat(value(sheet, 1, "Cantidad de equipos")).isEqualTo(2.0);
            assertThat(value(sheet, 1, "Equipos")).isEqualTo("EQ-0001 - Multímetro, EQ-0002 - Protoboard");
            assertThat(value(sheet, 1, "Descripción")).isEqualTo("Kit básico");
        }
    }

    @Test
    @DisplayName("Un kit sin equipos muestra cantidad cero y la etiqueta 'Sin equipos'")
    void kitSinEquipos() throws IOException {
        KitListResponse kit = new KitListResponse(2L, "KIT-002", "Kit vacío", null,
                KitAvailability.EMPTY, List.of(), REGISTRO);

        try (Workbook workbook = open(report.generate(List.of(kit)))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(value(sheet, 1, "Disponibilidad")).isEqualTo("Sin equipos");
            assertThat(value(sheet, 1, "Cantidad de equipos")).isEqualTo(0.0);
            assertThat(value(sheet, 1, "Equipos")).isEqualTo("");
            assertThat(value(sheet, 1, "Descripción")).isEqualTo("");
        }
    }
}
