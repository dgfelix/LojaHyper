import { api } from "@/lib/axios";
import type { OrderStatus } from "./dashboard-service";

export type AttachmentType = "NOTA_FISCAL" | "COMPROVANTE_PAGAMENTO" | "OUTROS";

export interface Attachment {
  id: number;
  orderId: number;
  type: AttachmentType;
  fileName: string;
  contentType: string;
  sizeBytes: number;
  uploadedByUsername?: string;
  uploadedAt: string;
}

export interface StatusHistoryEntry {
  id: number;
  orderId: number;
  previousStatus: OrderStatus | null;
  newStatus: OrderStatus;
  changedByUsername?: string | null;
  changedByDisplayName?: string | null;
  changedAt: string;
  observacao?: string | null;
}

export interface OrderDetail {
  id: number;
  date: string;
  status: OrderStatus;
  codigoRastreio?: string | null;
  formaPgto: string;
  valorInicial: number;
  desconto: number;
  valorFinal: number;
  clienteUsername: string;
  clienteDisplayName: string;
  clienteEmail?: string | null;
  address?: {
    id: number;
    city: string;
    street: string;
    cep: string;
  } | null;
  itens: {
    id: number;
    productId: number;
    productName: string;
    price: number;
    quantity: number;
  }[];
  attachments: Attachment[];
  history: StatusHistoryEntry[];
}

export interface OrderSummary {
  id: number;
  date: string;
  status: OrderStatus;
  clienteUsername: string;
  clienteDisplayName: string;
  valorFinal: number;
  codigoRastreio?: string | null;
  totalItens: number;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export interface AdminOrderListParams {
  page: number;
  size: number;
  status?: OrderStatus | null;
  cliente?: string;
  dateFrom?: string | null;
  dateTo?: string | null;
  sortField?: string;
  sortOrder?: 1 | -1;
}

const buildSort = (field?: string, order?: 1 | -1): string | undefined => {
  if (!field) return undefined;
  return `${field},${order === -1 ? "desc" : "asc"}`;
};

const list = async (p: AdminOrderListParams): Promise<PageResponse<OrderSummary>> => {
  const params: Record<string, string | number> = { page: p.page, size: p.size };
  if (p.status) params.status = p.status;
  if (p.cliente?.trim()) params.cliente = p.cliente.trim();
  if (p.dateFrom) params.dateFrom = p.dateFrom;
  if (p.dateTo) params.dateTo = p.dateTo;
  const sort = buildSort(p.sortField, p.sortOrder);
  if (sort) params.sort = sort;
  const { data } = await api.get<PageResponse<OrderSummary>>("/admin/orders", { params });
  return data;
};

interface UpdateStatusPayload {
  status: OrderStatus;
  codigoRastreio?: string | null;
  observacao?: string | null;
}

const updateStatus = async (id: number, payload: UpdateStatusPayload) => {
  const { data } = await api.patch(`/admin/orders/${id}/status`, payload);
  return data;
};

const getDetail = async (id: number): Promise<OrderDetail> => {
  const { data } = await api.get<OrderDetail>(`/admin/orders/${id}`);
  return data;
};

const uploadAttachment = async (
  orderId: number,
  type: AttachmentType,
  file: File
): Promise<Attachment> => {
  const form = new FormData();
  form.append("file", file);
  const { data } = await api.post<Attachment>(
    `/orders/${orderId}/attachments?type=${type}`,
    form,
    { headers: { "Content-Type": "multipart/form-data" } }
  );
  return data;
};

const downloadAttachment = async (orderId: number, attachmentId: number, fileName: string) => {
  const res = await api.get<Blob>(
    `/orders/${orderId}/attachments/${attachmentId}/download`,
    { responseType: "blob" }
  );
  const url = window.URL.createObjectURL(res.data);
  const a = document.createElement("a");
  a.href = url;
  a.download = fileName;
  document.body.appendChild(a);
  a.click();
  a.remove();
  window.URL.revokeObjectURL(url);
};

const deleteAttachment = async (orderId: number, attachmentId: number) => {
  await api.delete(`/orders/${orderId}/attachments/${attachmentId}`);
};

const AdminOrderService = {
  list,
  updateStatus,
  getDetail,
  uploadAttachment,
  downloadAttachment,
  deleteAttachment,
};
export default AdminOrderService;
