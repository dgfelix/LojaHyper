import type { Role } from "@/commons/types";
import { api } from "@/lib/axios";

export interface AdminUser {
  id: number;
  displayName: string;
  username: string;
  email?: string;
  active: boolean;
  roles: Role[];
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export interface AdminUserListParams {
  page: number;
  size: number;
  search?: string;
  active?: boolean | null;
  sortField?: string;
  sortOrder?: 1 | -1;
}

const buildSort = (field?: string, order?: 1 | -1): string | undefined => {
  if (!field) return undefined;
  return `${field},${order === -1 ? "desc" : "asc"}`;
};

const list = async (params: AdminUserListParams): Promise<PageResponse<AdminUser>> => {
  const { page, size, search, active, sortField, sortOrder } = params;
  const queryParams: Record<string, string | number | boolean> = { page, size };
  if (search && search.trim()) queryParams.search = search.trim();
  if (active !== null && active !== undefined) queryParams.active = active;
  const sort = buildSort(sortField, sortOrder);
  if (sort) queryParams.sort = sort;
  const { data } = await api.get<PageResponse<AdminUser>>("/admin/users", { params: queryParams });
  return data;
};

const setActive = async (id: number, active: boolean): Promise<AdminUser> => {
  const { data } = await api.patch<AdminUser>(`/admin/users/${id}/active`, { active });
  return data;
};

const setRoles = async (id: number, roles: Role[]): Promise<AdminUser> => {
  const { data } = await api.patch<AdminUser>(`/admin/users/${id}/roles`, { roles });
  return data;
};

const AdminUserService = { list, setActive, setRoles };
export default AdminUserService;
