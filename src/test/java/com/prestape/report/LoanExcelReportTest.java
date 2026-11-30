package com.prestape.report;

import static com.prestape.report.ExcelTestSupport.headers;
import static com.prestape.report.ExcelTestSupport.open;
import static com.prestape.report.ExcelTestSupport.value;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.prestape.dto.response.LoanListResponse;
import com.prestape.dto.response.LoanListResponse.ItemInfo;
import com.prestape.dto.response.LoanListResponse.KitInfo;
import com.prestape.dto.response.LoanListResponse.RequesterInfo;
import com.prestape.entity.enums.EquipmentCondition;
import com.prestape.report.configuration.ReportFileConfiguration;

@DisplayName("Reporte Excel de préstamos")
class LoanExcelReportTest {

    private final LoanExcelReport report = new LoanExcelReport(ExcelTestSupport.writer());

    private static final Instant RECOJO = Instant.parse("2026-11-10T13:00:00Z");
    private static final Instant DEVOLUCION = Instant.parse("2026-11-12T22:30:00Z");

    private static LoanListResponse prestamo(String status, KitInfo kit, List<ItemInfo> items) {
        return new LoanListResponse(1L, "PR-0001", new RequesterInfo("Juan Espinoza", "U24315349"), kit, items,
                RECOJO, RECOJO, DEVOLUCION, null, "Supervisor Uno", null, null, "Admin Uno",
                "Uso en laboratorio", status, Instant.parse("2026-11-09T15:00:00Z"));
    }

    private static ItemInfo item(String code, EquipmentCondition recojo, EquipmentCondition devolucion) {
        return new ItemInfo(1L, code, "Equipo " + code, EquipmentCondition.GOOD, recojo, devolucion);
    }

    @Test
    @DisplayName("Genera la hoja Préstamos con columnas del préstamo, de los equipos y de la entrega")
    void hojaYEncabezados() throws IOException {
        ReportFileConfiguration file = report.generate(List.of());

        assertThat(file.filename()).startsWith("reporte_prestamos_").endsWith(".xlsx");
        try (Workbook workbook = open(file)) {
            assertThat(headers(workbook.getSheet("Préstamos"))).containsExactly(
                    "N°", "Código", "Estado", "Solicitante", "Código solicitante", "Kit", "Cantidad de equipos",
                    "Código equipo", "Nombre equipo", "Estado recojo", "Estado devolución",
                    "Recojo programado", "Recojo registrado", "Entregado por", "Devolución programada",
                    "Devolución registrada", "Recibido por", "Fecha de cancelación", "Registrado por",
                    "Observaciones", "Fecha de registro");
        }
    }

    @Test
    @DisplayName("Escribe una fila por equipo prestado y combina las celdas del préstamo")
    void unaFilaPorEquipo() throws IOException {
        LoanListResponse loan = prestamo("ACTIVE", new KitInfo("KIT-001", "Kit de electrónica"), List.of(
                item("EQ-0001", EquipmentCondition.GOOD, null),
                item("EQ-0002", EquipmentCondition.WORN, null)));

        try (Workbook workbook = open(report.generate(List.of(loan)))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(sheet.getLastRowNum()).isEqualTo(2);

            assertThat(value(sheet, 1, "Código")).isEqualTo("PR-0001");
            assertThat(value(sheet, 1, "Estado")).isEqualTo("En curso");
            assertThat(value(sheet, 1, "Solicitante")).isEqualTo("Juan Espinoza");
            assertThat(value(sheet, 1, "Código solicitante")).isEqualTo("U24315349");
            assertThat(value(sheet, 1, "Kit")).isEqualTo("Kit de electrónica");
            assertThat(value(sheet, 1, "Cantidad de equipos")).isEqualTo(2.0);

            assertThat(value(sheet, 1, "Código equipo")).isEqualTo("EQ-0001");
            assertThat(value(sheet, 1, "Estado recojo")).isEqualTo("Bueno");
            assertThat(value(sheet, 2, "Código equipo")).isEqualTo("EQ-0002");
            assertThat(value(sheet, 2, "Nombre equipo")).isEqualTo("Equipo EQ-0002");
            assertThat(value(sheet, 2, "Estado recojo")).isEqualTo("Desgastado");
            assertThat(value(sheet, 2, "Estado devolución")).isEqualTo("");

            // 7 columnas del préstamo (N° incluido) + 10 de entrega se combinan en dos filas
            assertThat(sheet.getNumMergedRegions()).isEqualTo(17);
            assertThat(sheet.getMergedRegions()).extracting(CellRangeAddress::formatAsString)
                    .contains("A2:A3", "B2:B3", "G2:G3", "L2:L3", "U2:U3")
                    .doesNotContain("H2:H3", "K2:K3");
        }
    }

    @Test
    @DisplayName("Escribe las fechas de recojo y devolución en hora de Lima y las personas que intervinieron")
    void datosDeEntrega() throws IOException {
        LoanListResponse loan = prestamo("ACTIVE", null, List.of(item("EQ-0001", EquipmentCondition.GOOD, null)));

        try (Workbook workbook = open(report.generate(List.of(loan)))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(value(sheet, 1, "Recojo programado")).isEqualTo(LocalDateTime.of(2026, 11, 10, 8, 0));
            assertThat(value(sheet, 1, "Devolución programada")).isEqualTo(LocalDateTime.of(2026, 11, 12, 17, 30));
            assertThat(sheet.getRow(1).getCell(headers(sheet).indexOf("Recojo programado"))
                    .getCellStyle().getDataFormatString()).isEqualTo("dd/mm/yyyy hh:mm");
            assertThat(value(sheet, 1, "Devolución registrada")).isEqualTo("");
            assertThat(value(sheet, 1, "Entregado por")).isEqualTo("Supervisor Uno");
            assertThat(value(sheet, 1, "Registrado por")).isEqualTo("Admin Uno");
            assertThat(value(sheet, 1, "Observaciones")).isEqualTo("Uso en laboratorio");
            assertThat(value(sheet, 1, "Kit")).isEqualTo("");
            assertThat(sheet.getNumMergedRegions()).isZero();
        }
    }

    @Test
    @DisplayName("Registra el estado de devolución de cada equipo devuelto")
    void estadoDeDevolucion() throws IOException {
        LoanListResponse loan = prestamo("RETURNED", null, List.of(
                item("EQ-0001", EquipmentCondition.GOOD, EquipmentCondition.DAMAGED)));

        try (Workbook workbook = open(report.generate(List.of(loan)))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(value(sheet, 1, "Estado")).isEqualTo("Devuelto");
            assertThat(value(sheet, 1, "Estado devolución")).isEqualTo("Dañado");
        }
    }

    @Test
    @DisplayName("Numera correctamente varios préstamos aunque ocupen varias filas")
    void numeracionDeVariosPrestamos() throws IOException {
        List<LoanListResponse> loans = List.of(
                prestamo("PENDING_PICKUP", null, List.of(
                        item("EQ-0001", null, null), item("EQ-0002", null, null), item("EQ-0003", null, null))),
                prestamo("CANCELLED", null, List.of(item("EQ-0004", null, null))));

        try (Workbook workbook = open(report.generate(loans))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(sheet.getLastRowNum()).isEqualTo(4);
            assertThat(value(sheet, 1, 0)).isEqualTo(1.0);
            assertThat(value(sheet, 4, 0)).isEqualTo(2.0);
            assertThat(value(sheet, 1, "Estado")).isEqualTo("Pendiente de recojo");
            assertThat(value(sheet, 4, "Estado")).isEqualTo("Cancelado");
            assertThat(value(sheet, 4, "Código equipo")).isEqualTo("EQ-0004");
        }
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({
            "PENDING_PICKUP, Pendiente de recojo",
            "ACTIVE, En curso",
            "OVERDUE, Vencido",
            "RETURNED, Devuelto",
            "RETURNED_LATE, Devuelto con retraso",
            "CANCELLED, Cancelado"
    })
    @DisplayName("Traduce el estado del préstamo a su etiqueta en español")
    void etiquetasDeEstado(String status, String etiqueta) throws IOException {
        LoanListResponse loan = prestamo(status, null, List.of(item("EQ-0001", null, null)));

        try (Workbook workbook = open(report.generate(List.of(loan)))) {
            assertThat(value(workbook.getSheetAt(0), 1, "Estado")).isEqualTo(etiqueta);
        }
    }
}
