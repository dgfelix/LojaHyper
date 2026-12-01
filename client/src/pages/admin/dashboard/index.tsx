import { useEffect, useRef, useState } from "react";
import { Toast } from "primereact/toast";
import { Chart } from "primereact/chart";
import { ProgressSpinner } from "primereact/progressspinner";
import DashboardService, {
  type DashboardResponse,
  type OrderStatus,
} from "@/services/dashboard-service";

const STATUS_LABEL: Record<OrderStatus, string> = {
  AGUARDANDO_PAGAMENTO: "Aguardando Pag.",
  PAGO: "Pago",
  EM_SEPARACAO: "Em Separação",
  EM_TRANSPORTE: "Em Transporte",
  ENTREGUE: "Entregue",
  CANCELADO: "Cancelado",
};

const STATUS_COLOR: Record<OrderStatus, string> = {
  AGUARDANDO_PAGAMENTO: "#fbbf24",
  PAGO: "#60a5fa",
  EM_SEPARACAO: "#a78bfa",
  EM_TRANSPORTE: "#38bdf8",
  ENTREGUE: "#4ade80",
  CANCELADO: "#f87171",
};

const STATUS_ICON: Record<OrderStatus, string> = {
  AGUARDANDO_PAGAMENTO: "pi pi-clock",
  PAGO: "pi pi-dollar",
  EM_SEPARACAO: "pi pi-box",
  EM_TRANSPORTE: "pi pi-truck",
  ENTREGUE: "pi pi-check-circle",
  CANCELADO: "pi pi-times-circle",
};

const fmt = (v: number) =>
  v.toLocaleString("pt-BR", { style: "currency", currency: "BRL" });

export const AdminDashboardPage = () => {
  const [data, setData] = useState<DashboardResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const toast = useRef<Toast>(null);

  useEffect(() => {
    (async () => {
      setLoading(true);
      try {
        const snap = await DashboardService.snapshot(12);
        setData(snap);
      } catch (err: any) {
        toast.current?.show({
          severity: "error",
          summary: "Erro",
          detail:
            err?.response?.data?.message || "Não foi possível carregar o dashboard.",
          life: 4000,
        });
      } finally {
        setLoading(false);
      }
    })();
  }, []);

  const totalOrders = data?.totalsByStatus.reduce((s, t) => s + t.count, 0) ?? 0;
  const totalRevenue =
    data?.revenueByMonth.reduce((s, m) => s + m.total, 0) ?? 0;

  const chartData = data
    ? {
        labels: data.revenueByMonth.map((m) => m.label),
        datasets: [
          {
            label: "Vendas (R$)",
            data: data.revenueByMonth.map((m) => m.total),
            borderColor: "#3b82f6",
            backgroundColor: "rgba(59,130,246,0.18)",
            fill: true,
            tension: 0.35,
            pointRadius: 4,
            pointHoverRadius: 6,
            pointBackgroundColor: "#3b82f6",
          },
        ],
      }
    : null;

  const chartOptions = {
    maintainAspectRatio: false,
    responsive: true,
    plugins: {
      legend: { labels: { color: "#d1d5db" } },
    },
    scales: {
      x: {
        ticks: { color: "#9ca3af" },
        grid: { color: "rgba(255,255,255,0.05)" },
      },
      y: {
        ticks: {
          color: "#9ca3af",
          callback: (v: any) =>
            typeof v === "number"
              ? v.toLocaleString("pt-BR", { notation: "compact" })
              : v,
        },
        grid: { color: "rgba(255,255,255,0.05)" },
      },
    },
  };

  return (
    <div style={{ background: "#111827", minHeight: "100vh", paddingTop: "80px", paddingBottom: "64px" }}>
      <Toast ref={toast} />

      <div style={{ maxWidth: "1100px", margin: "0 auto", padding: "32px 24px" }}>
        {/* Cabeçalho */}
        <div style={{ marginBottom: "32px" }}>
          <h1 style={{ color: "#f3f4f6", fontSize: "26px", fontWeight: 700, margin: 0 }}>
            <i className="pi pi-chart-bar" style={{ marginRight: "10px", color: "#3b82f6" }} />
            Painel Administrativo
          </h1>
          <div style={{ height: "3px", width: "40px", background: "#3b82f6", borderRadius: "2px", marginTop: "8px" }} />
          <p style={{ color: "#6b7280", fontSize: "13px", margin: "8px 0 0" }}>
            Totalizadores de pedidos e vendas dos últimos 12 meses
          </p>
        </div>

        {loading && (
          <div style={{ display: "flex", justifyContent: "center", padding: "80px 0" }}>
            <ProgressSpinner style={{ width: "48px", height: "48px" }} strokeWidth="4" />
          </div>
        )}

        {!loading && data && (
          <>
            {/* 2 cards de destaque */}
            <div style={{ display: "grid", gridTemplateColumns: "repeat(2, 1fr)", gap: "12px", marginBottom: "16px" }}>
              <SummaryCard
                icon="pi pi-list"
                color="#60a5fa"
                label="Total de pedidos"
                value={String(totalOrders)}
              />
              <SummaryCard
                icon="pi pi-wallet"
                color="#4ade80"
                label={`Faturamento ${data.revenueByMonth.length}m`}
                value={fmt(totalRevenue)}
              />
            </div>

            {/* 6 cards por status */}
            <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(170px, 1fr))", gap: "12px", marginBottom: "24px" }}>
              {data.totalsByStatus.map((s) => (
                <StatusCard
                  key={s.status}
                  icon={STATUS_ICON[s.status]}
                  color={STATUS_COLOR[s.status]}
                  label={STATUS_LABEL[s.status]}
                  count={s.count}
                />
              ))}
            </div>

            {/* Gráfico */}
            <div style={{
              background: "#1f2937",
              border: "1px solid #374151",
              borderRadius: "14px",
              padding: "20px 24px",
            }}>
              <h3 style={{ color: "#f3f4f6", fontSize: "16px", fontWeight: 600, margin: "0 0 12px" }}>
                <i className="pi pi-chart-line" style={{ color: "#3b82f6", marginRight: "8px" }} />
                Valor vendido por mês
              </h3>
              <div style={{ height: "320px" }}>
                {chartData && <Chart type="line" data={chartData} options={chartOptions} />}
              </div>
            </div>
          </>
        )}
      </div>
    </div>
  );
};

interface SummaryProps {
  icon: string;
  color: string;
  label: string;
  value: string;
}
const SummaryCard = ({ icon, color, label, value }: SummaryProps) => (
  <div style={{
    background: "#1f2937",
    border: "1px solid #374151",
    borderRadius: "14px",
    padding: "22px 20px",
    textAlign: "center",
  }}>
    <i className={icon} style={{ fontSize: "22px", color, display: "block", marginBottom: "10px" }} />
    <span style={{ fontSize: "10px", fontWeight: 700, color, textTransform: "uppercase", letterSpacing: "0.08em", display: "block", marginBottom: "6px" }}>
      {label}
    </span>
    <p style={{ color: "#f3f4f6", fontSize: "20px", fontWeight: 800, margin: 0 }}>{value}</p>
  </div>
);

interface StatusProps {
  icon: string;
  color: string;
  label: string;
  count: number;
}
const StatusCard = ({ icon, color, label, count }: StatusProps) => (
  <div style={{
    background: "#1f2937",
    border: "1px solid #374151",
    borderRadius: "12px",
    padding: "16px 14px",
    display: "flex",
    alignItems: "center",
    gap: "12px",
  }}>
    <div style={{
      background: `${color}20`,
      border: `1px solid ${color}44`,
      borderRadius: "10px",
      width: "40px",
      height: "40px",
      display: "flex",
      alignItems: "center",
      justifyContent: "center",
      flexShrink: 0,
    }}>
      <i className={icon} style={{ color, fontSize: "16px" }} />
    </div>
    <div style={{ minWidth: 0, flex: 1 }}>
      <span style={{ fontSize: "10px", fontWeight: 700, color: "#9ca3af", textTransform: "uppercase", letterSpacing: "0.06em", display: "block" }}>
        {label}
      </span>
      <p style={{ color: "#f3f4f6", fontSize: "18px", fontWeight: 800, margin: "2px 0 0" }}>{count}</p>
    </div>
  </div>
);

export default AdminDashboardPage;
