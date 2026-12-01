package br.edu.utfpr.pb.pw44s.server.service;

import br.edu.utfpr.pb.pw44s.server.dto.DashboardDTO;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import br.edu.utfpr.pb.pw44s.server.repository.OrderRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Agrega os dados do painel administrativo (RF04). */
@Service
public class DashboardService {

    private static final Locale PT_BR = Locale.of("pt", "BR");

    private final OrderRepository orderRepository;

    public DashboardService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    /**
     * Totalizadores por status. Sempre devolve TODOS os status possiveis, com
     * zero quando nao ha pedidos naquela situacao.
     */
    public List<DashboardDTO.StatusTotal> totalsByStatus() {
        Map<OrderStatus, Long> fromDb = new EnumMap<>(OrderStatus.class);
        for (Object[] row : orderRepository.countByStatus()) {
            fromDb.put((OrderStatus) row[0], ((Number) row[1]).longValue());
        }
        List<DashboardDTO.StatusTotal> result = new ArrayList<>(OrderStatus.values().length);
        for (OrderStatus s : OrderStatus.values()) {
            result.add(DashboardDTO.StatusTotal.builder()
                    .status(s)
                    .count(fromDb.getOrDefault(s, 0L))
                    .build());
        }
        return result;
    }

    /**
     * Valor vendido por mes nos ultimos {@code months} meses (default 12).
     * Preenche com zero os meses sem vendas para o grafico ficar continuo.
     */
    public List<DashboardDTO.MonthRevenue> revenueByMonth(int months) {
        int totalMonths = Math.max(1, Math.min(months, 24));
        YearMonth currentMonth = YearMonth.now();
        YearMonth startMonth = currentMonth.minusMonths(totalMonths - 1L);
        LocalDateTime startDate = startMonth.atDay(1).atStartOfDay();

        Map<YearMonth, BigDecimal> fromDb = new HashMap<>();
        for (Object[] row : orderRepository.sumRevenueByMonth(startDate, OrderStatus.CANCELADO)) {
            int year = ((Number) row[0]).intValue();
            int month = ((Number) row[1]).intValue();
            BigDecimal total = row[2] != null ? new BigDecimal(row[2].toString()) : BigDecimal.ZERO;
            fromDb.put(YearMonth.of(year, month), total);
        }

        List<DashboardDTO.MonthRevenue> result = new ArrayList<>(totalMonths);
        YearMonth cursor = startMonth;
        for (int i = 0; i < totalMonths; i++) {
            BigDecimal total = fromDb.getOrDefault(cursor, BigDecimal.ZERO);
            result.add(DashboardDTO.MonthRevenue.builder()
                    .year(cursor.getYear())
                    .month(cursor.getMonthValue())
                    .label(formatLabel(cursor))
                    .total(total)
                    .build());
            cursor = cursor.plusMonths(1);
        }
        return result;
    }

    public DashboardDTO.DashboardResponse snapshot(int months) {
        return DashboardDTO.DashboardResponse.builder()
                .totalsByStatus(totalsByStatus())
                .revenueByMonth(revenueByMonth(months))
                .build();
    }

    private String formatLabel(YearMonth ym) {
        Month m = ym.getMonth();
        String name = m.getDisplayName(TextStyle.SHORT, PT_BR).toLowerCase(PT_BR);
        name = name.replace(".", "");
        return name + "/" + ym.getYear();
    }
}
