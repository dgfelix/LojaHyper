package br.edu.utfpr.pb.pw44s.server.controller;

import br.edu.utfpr.pb.pw44s.server.dto.DashboardDTO;
import br.edu.utfpr.pb.pw44s.server.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Painel administrativo (RF04). Acessivel a ADMIN, OPERADOR e VISUALIZADOR. */
@RestController
@RequestMapping("/admin/dashboard")
@PreAuthorize("hasAnyRole('ADMIN','OPERADOR','VISUALIZADOR')")
@Tag(name = "Admin - Dashboard", description = "Totalizadores e vendas por mes (RF04)")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/totals-by-status")
    @Operation(summary = "Quantidade de pedidos por situacao (todos os status, zero quando nao ha)")
    public ResponseEntity<List<DashboardDTO.StatusTotal>> totalsByStatus() {
        return ResponseEntity.ok(dashboardService.totalsByStatus());
    }

    @GetMapping("/revenue-by-month")
    @Operation(summary = "Soma do valor vendido por mes (ultimos N meses, default 12, max 24)")
    public ResponseEntity<List<DashboardDTO.MonthRevenue>> revenueByMonth(
            @RequestParam(defaultValue = "12") int months) {
        return ResponseEntity.ok(dashboardService.revenueByMonth(months));
    }

    @GetMapping
    @Operation(summary = "Snapshot do dashboard: totais + vendas por mes em uma unica chamada")
    public ResponseEntity<DashboardDTO.DashboardResponse> snapshot(
            @RequestParam(defaultValue = "12") int months) {
        return ResponseEntity.ok(dashboardService.snapshot(months));
    }
}
