import { useEffect, useRef, useState, useCallback } from "react";
import { DataTable } from "primereact/datatable";
import type { DataTablePageEvent, DataTableSortEvent } from "primereact/datatable";
import { Column } from "primereact/column";
import { Button } from "primereact/button";
import { InputText } from "primereact/inputtext";
import { Dropdown } from "primereact/dropdown";
import { Dialog } from "primereact/dialog";
import { MultiSelect } from "primereact/multiselect";
import { InputSwitch } from "primereact/inputswitch";
import { Tag } from "primereact/tag";
import { Toast } from "primereact/toast";
import type { Role } from "@/commons/types";
import AdminUserService, { type AdminUser } from "@/services/admin-user-service";

const ROLE_OPTIONS: { label: string; value: Role }[] = [
  { label: "Administrador", value: "ROLE_ADMIN" },
  { label: "Operador", value: "ROLE_OPERADOR" },
  { label: "Visualizador", value: "ROLE_VISUALIZADOR" },
];

const ACTIVE_OPTIONS: { label: string; value: boolean | null }[] = [
  { label: "Todos", value: null },
  { label: "Ativos", value: true },
  { label: "Inativos", value: false },
];

export const AdminUsersPage = () => {
  const [data, setData] = useState<AdminUser[]>([]);
  const [totalRecords, setTotalRecords] = useState(0);
  const [loading, setLoading] = useState(false);

  const [first, setFirst] = useState(0);
  const [rows, setRows] = useState(10);
  const [search, setSearch] = useState("");
  const [activeFilter, setActiveFilter] = useState<boolean | null>(null);
  const [sortField, setSortField] = useState<string | undefined>("id");
  const [sortOrder, setSortOrder] = useState<1 | -1>(1);

  const [editing, setEditing] = useState<AdminUser | null>(null);
  const [editRoles, setEditRoles] = useState<Role[]>([]);
  const [editActive, setEditActive] = useState(false);
  const [saving, setSaving] = useState(false);

  const toast = useRef<Toast>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const page = Math.floor(first / rows);
      const response = await AdminUserService.list({
        page,
        size: rows,
        search,
        active: activeFilter,
        sortField,
        sortOrder,
      });
      setData(response.content);
      setTotalRecords(response.totalElements);
    } catch (err: any) {
      toast.current?.show({
        severity: "error",
        summary: "Erro ao carregar usuários",
        detail: err?.response?.data?.message || "Falha de comunicação.",
        life: 4000,
      });
    } finally {
      setLoading(false);
    }
  }, [first, rows, search, activeFilter, sortField, sortOrder]);

  useEffect(() => {
    load();
  }, [load]);

  const onPage = (e: DataTablePageEvent) => {
    setFirst(e.first);
    setRows(e.rows);
  };

  const onSort = (e: DataTableSortEvent) => {
    setSortField(e.sortField);
    setSortOrder((e.sortOrder ?? 1) as 1 | -1);
  };

  const openEdit = (row: AdminUser) => {
    setEditing(row);
    setEditRoles(row.roles ?? []);
    setEditActive(row.active);
  };

  const closeEdit = () => {
    setEditing(null);
    setEditRoles([]);
    setEditActive(false);
  };

  const saveEdit = async () => {
    if (!editing) return;
    setSaving(true);
    try {
      let updated: AdminUser = editing;
      if (editActive !== editing.active) {
        updated = await AdminUserService.setActive(editing.id, editActive);
      }
      const sortedCurrent = [...(editing.roles ?? [])].sort().join(",");
      const sortedNew = [...editRoles].sort().join(",");
      if (sortedCurrent !== sortedNew) {
        updated = await AdminUserService.setRoles(editing.id, editRoles);
      }
      setData((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
      toast.current?.show({
        severity: "success",
        summary: "Usuário atualizado",
        detail: `${updated.displayName} foi salvo.`,
        life: 3000,
      });
      closeEdit();
    } catch (err: any) {
      toast.current?.show({
        severity: "error",
        summary: "Falha ao salvar",
        detail: err?.response?.data?.message || "Não foi possível atualizar o usuário.",
        life: 5000,
      });
    } finally {
      setSaving(false);
    }
  };

  const activeBody = (row: AdminUser) => (
    <Tag
      value={row.active ? "Ativo" : "Inativo"}
      severity={row.active ? "success" : "warning"}
    />
  );

  const rolesBody = (row: AdminUser) =>
    row.roles?.length ? (
      <div className="flex flex-wrap gap-1">
        {row.roles.map((r) => (
          <Tag key={r} value={r.replace("ROLE_", "")} severity="info" />
        ))}
      </div>
    ) : (
      <span style={{ color: "#6b7280", fontSize: "12px" }}>(sem perfil)</span>
    );

  const actionBody = (row: AdminUser) => (
    <Button
      icon="pi pi-pencil"
      className="p-button-sm p-button-text"
      onClick={() => openEdit(row)}
      tooltip="Editar perfis / ativar"
    />
  );

  return (
    <div className="card">
      <Toast ref={toast} />
      <h2 className="text-xl mb-3">Gerenciamento de Usuários</h2>

      <div className="flex flex-wrap gap-2 mb-3" style={{ alignItems: "center" }}>
        <span className="p-input-icon-left" style={{ flex: "1 1 240px" }}>
          <i className="pi pi-search" />
          <InputText
            value={search}
            onChange={(e) => {
              setFirst(0);
              setSearch(e.target.value);
            }}
            placeholder="Buscar por nome, usuário ou e-mail"
            style={{ width: "100%" }}
          />
        </span>
        <Dropdown
          value={activeFilter}
          options={ACTIVE_OPTIONS}
          onChange={(e) => {
            setFirst(0);
            setActiveFilter(e.value);
          }}
          placeholder="Filtro de status"
          style={{ minWidth: "180px" }}
        />
        <Button
          icon="pi pi-refresh"
          className="p-button-sm p-button-text"
          onClick={() => load()}
          tooltip="Atualizar"
        />
      </div>

      <DataTable
        value={data}
        lazy
        loading={loading}
        stripedRows
        paginator
        first={first}
        rows={rows}
        rowsPerPageOptions={[10, 20, 50]}
        totalRecords={totalRecords}
        onPage={onPage}
        sortField={sortField}
        sortOrder={sortOrder}
        onSort={onSort}
        emptyMessage="Nenhum usuário encontrado."
      >
        <Column field="id"          header="ID"       sortable style={{ width: "6rem" }} />
        <Column field="displayName" header="Nome"     sortable />
        <Column field="username"    header="Usuário"  sortable />
        <Column field="email"       header="E-mail" />
        <Column                     header="Status"   body={activeBody} style={{ width: "8rem" }} />
        <Column                     header="Perfis"   body={rolesBody} />
        <Column                     header="Ações"    body={actionBody} style={{ width: "6rem" }} />
      </DataTable>

      <Dialog
        header={editing ? `Editar — ${editing.displayName}` : "Editar usuário"}
        visible={!!editing}
        style={{ width: "28rem", maxWidth: "95vw" }}
        modal
        onHide={closeEdit}
        footer={
          <div className="flex justify-end gap-2">
            <Button label="Cancelar" className="p-button-text" onClick={closeEdit} disabled={saving} />
            <Button
              label="Salvar"
              icon="pi pi-check"
              onClick={saveEdit}
              loading={saving}
              disabled={saving}
            />
          </div>
        }
      >
        {editing && (
          <div className="p-fluid flex flex-column gap-3">
            <div>
              <label className="block mb-2">Perfis</label>
              <MultiSelect
                value={editRoles}
                options={ROLE_OPTIONS}
                onChange={(e) => setEditRoles(e.value)}
                placeholder="Selecione os perfis"
                display="chip"
                className="w-full"
              />
              <small style={{ color: "#6b7280", fontSize: "11px", display: "block", marginTop: "4px" }}>
                Usuário sem perfil fica sem acesso às áreas administrativas.
              </small>
            </div>
            <div className="flex align-items-center gap-2 mt-2">
              <InputSwitch
                checked={editActive}
                onChange={(e) => setEditActive(!!e.value)}
              />
              <span>{editActive ? "Conta ativa" : "Conta inativa"}</span>
            </div>
          </div>
        )}
      </Dialog>
    </div>
  );
};

export default AdminUsersPage;
