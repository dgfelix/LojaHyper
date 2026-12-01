import { api } from "@/lib/axios";

export type OrderStatus =
  | "AGUARDANDO_PAGAMENTO"
  | "PAGO"
  | "EM_SEPARACAO"
  | "EM_TRANSPORTE"
  | "ENTREGUE"
  | "CANCELADO";

export interface StatusTotal {
  status: OrderStatus;
  count: number;
}

export interface MonthRevenue {
  year: number;
  month: number;
  label: string;
  total: number;
}

export interface DashboardResponse {
  totalsByStatus: StatusTotal[];
  revenueByMonth: MonthRevenue[];
}

const snapshot = async (months = 12): Promise<DashboardResponse> => {
  const { data } = await api.get<DashboardResponse>("/admin/dashboard", {
    params: { months },
  });
  return data;
};

const DashboardService = { snapshot };
export default DashboardService;
