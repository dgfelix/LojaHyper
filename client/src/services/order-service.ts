import type { IOrderRequest, IOrderResponse, IResponse } from "@/commons/types";
import { api } from "@/lib/axios";

export interface PageResponse<T> {
    content: T[];
    totalElements: number;
    totalPages: number;
    number: number;
    size: number;
}

const create = async (order: IOrderRequest): Promise<IResponse> => {
    try {
        const { data } = await api.post<IOrderResponse>("/orders", order);
        return { status: 201, success: true, data };
    } catch (err: any) {
        const msg = err.response?.data?.message || "Erro ao finalizar o pedido.";
        return { status: err.response?.status || 500, success: false, message: msg };
    }
};

const findAll = async (): Promise<IResponse> => {
    try {
        const { data } = await api.get<IOrderResponse[]>("/orders");
        return { status: 200, success: true, data };
    } catch {
        return { status: 500, success: false, message: "Erro ao buscar pedidos." };
    }
};

/** Paginado (RNF05). sort no formato "campo,asc|desc" (ex.: "date,desc"). */
const findPage = async (
    page: number,
    size: number,
    sort?: string
): Promise<PageResponse<IOrderResponse>> => {
    const params: Record<string, string | number> = { page, size };
    if (sort) params.sort = sort;
    const { data } = await api.get<PageResponse<IOrderResponse>>("/orders/page", { params });
    return data;
};

const OrderService = { create, findAll, findPage };
export default OrderService;
