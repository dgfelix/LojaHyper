package br.edu.utfpr.pb.pw44s.server.dto;

import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * DTOs do painel administrativo (RF04): totalizadores por status e vendas
 * mensais dos ultimos N meses.
 */
public class DashboardDTO {

    private DashboardDTO() {}

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatusTotal {
        private OrderStatus status;
        private long count;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthRevenue {
        /** Ano com 4 digitos (ex.: 2026). */
        private int year;
        /** Mes 1-12. */
        private int month;
        /** Rotulo pronto para exibicao (ex.: "nov/2026"). */
        private String label;
        /** Soma de valor_final dos pedidos nao cancelados do periodo. */
        private BigDecimal total;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DashboardResponse {
        private List<StatusTotal> totalsByStatus;
        private List<MonthRevenue> revenueByMonth;
    }
}
