import { useCallback, useEffect, useRef, useState } from "react";
import { DataTable } from "primereact/datatable";
import type { DataTablePageEvent, DataTableSortEvent } from "primereact/datatable";
import { Column } from "primereact/column";
import { Button } from "primereact/button";
import { InputText } from "primereact/inputtext";
import { Dropdown } from "primereact/dropdown";
import { Calendar } from "primereact/calendar";
import { Tag } from "primereact/tag";
import { Toast } from "primereact/toast";
import { useNavigate } from "react-router-dom";
import AdminOrderService, { type OrderSummary } from "@/services/admin-order-service";
import type { OrderStatus } from "@/services/dashboard-service";

const STATUS_LABEL: Record<OrderStatus, string> = {
  AGUARDANDO_PAGAMENTO: "Aguardando Pag.",
  PAGO: "Pago",
  EM_SEPARACAO: "Em Separação",
  EM_TRANSPORTE: "Em Transporte",
  ENTREGUE: "Entregue",
  CANCELADO: "Cancelado",
};

const STATUS_SEVERITY: Record<
  OrderStatus,
  "success" | "info" | "warning" | "danger" | undefined
> = {
  AGUARDANDO_PAGAMENTO: "warning",
  PAGO: "info",
  EM_SEPARACAO: "info",
  EM_TRANSPORTE: "info",
  ENTREGUE: "success",
  CANCELADO: "danger",
};

const STATUS_OPTIONS: { label: string; value: OrderStatus | null }[] = [
  { label: "Todos", value: null },
  { label: "Aguardando Pagamento", value: "AGUARDANDO_PAGAMENTO" },
  { label: "Pago", value: "PAGO" },
  { label: "Em Separação", value: "EM_SEPARACAO" },
  { label: "Em Transporte", value: "EM_TRANSPORTE" },
  { label: "Entregue", value: "ENTREGUE" },
  { label: "Cancelado", value: "CANCELADO" },
];

const fmtBRL = (v: number) =>
  v.toLocaleString("pt-BR", { style: "currency", currency: "BRL" });

const fmtDate = (iso: string) => {
  try {
    return new Date(iso).toLocaleString("pt-BR", {
      day: "2-digit",
      month: "2-digit",
      year: "numeric",
      hour: "2-digit",
      minute: "2-digit",
    });
  } catch {
    return iso;
  }
};

const toIsoStart = (d?: Date | null): string | null =>
  d ? new Date(d.getFullYear(), d.getMonth(), d.getDate(), 0, 0, 0).toISOString() : null;
const toIsoEnd = (d?: Date | null): string | null =>
  d ? new Date(d.getFullYear(), d.getMonth(), d.getDate(), 23, 59, 59).toISOString() : null;

export const AdminOrdersPage = () => {
  const navigate = useNavigate();
  const toast = useRef<Toast>(null);

  const [data, setData] = useState<OrderSummary[]>([]);
  const [totalRecords, setTotalRecords] = useState(0);
  const [loading, setLoading] = useState(false);

  const [first, setFirst] = useState(0);
  const [rows, setRows] = useState(10);
  const [status, setStatus] = useState<OrderStatus | null>(null);
  const [cliente, setCliente] = useState("");
  const [dateFrom, setDateFrom] = useState<Date | null>(null);
  const [dateTo, setDateTo] = useState<Date | null>(null);
  const [sortField, setSortField] = useState<string | undefined>("date");
  const [sortOrder, setSortOrder] = useState<1 | -1>(-1);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const page = Math.floor(first / rows);
      const res = await AdminOrderService.list({
        page,
        size: rows,
        status,
        cliente,
        dateFrom: toIsoStart(dateFrom),
        dateTo: toIsoEnd(dateTo),
        sortField,
        sortOrder,
      });
      setData(res.content);
      setTotalRecords(res.totalElements);
    } catch (err: any) {
      toast.current?.show({
        severity: "error",
        summary: "Erro ao carregar pedidos",
        detail: err?.response?.data?.message || "Falha de comunicação.",
        life: 4000,
      });
    } finally {
      setLoading(false);
    }
  }, [first, rows, status, cliente, dateFrom, dateTo, sortField, sortOrder]);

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

  const clearFilters = () => {
    setStatus(null);
    setCliente("");
    setDateFrom(null);
    setDateTo(null);
    setFirst(0);
  };

  const statusBody = (row: OrderSummary) => (
    <Tag value={STATUS_LABEL[row.status]} severity={STATUS_SEVERITY[row.status]} />
  );
  const dateBody = (row: OrderSummary) => fmtDate(row.date);
  const valorBody = (row: OrderSummary) => fmtBRL(row.valorFinal);
  const clienteBody = (row: OrderSummary) => (
    <div>
      <div style={{ color: "#f3f4f6", fontSize: "13px", fontWeight: 600 }}>
        {row.clienteDisplayName}
      </div>
      <div style={{ color: "#9ca3af", fontSize: "11px" }}>{row.clienteUsername}</div>
    </div>
  );
  const actionBody = (row: OrderSummary) => (
    <Button
      icon="pi pi-eye"
      className="p-button-sm p-button-text"
      onClick={() => navigate(`/admin/orders/${row.id}`)}
      tooltip="Ver detalhe"
    />
  );

  return (
    <div className="card">
      <Toast ref={toast} />
      <h2 className="text-xl mb-3">Pedidos</h2>

      {/* Filtros */}
      <div className="flex flex-wrap gap-2 mb-3" style={{ alignItems: "center" }}>
        <span className="p-input-icon-left" style={{ flex: "1 1 200px" }}>
          <i className="pi pi-search" />
          <InputText
            value={cliente}
            onChange={(e) => {
              setFirst(0);
              setCliente(e.target.value);
            }}
            placeholder="Cliente (nome ou usuário)"
            style={{ width: "100%" }}
          />
        </span>
        <Dropdown
          value={status}
          options={STATUS_OPTIONS}
          onChange={(e) => {
            setFirst(0);
            setStatus(e.value);
          }}
          placeholder="Status"
          style={{ minWidth: "200px" }}
        />
        <Calendar
          value={dateFrom}
          onChange={(e) => {
            setFirst(0);
            setDateFrom((e.value as Date) ?? null);
          }}
          placeholder="De"
          dateFormat="dd/mm/yy"
          showButtonBar
          showIcon
          style={{ minWidth: "160px" }}
        />
        <Calendar
          value={dateTo}
          onChange={(e) => {
            setFirst(0);
            setDateTo((e.value as Date) ?? null);
          }}
          placeholder="Até"
          dateFormat="dd/mm/yy"
          showButtonBar
          showIcon
          style={{ minWidth: "160px" }}
        />
        <Button
          icon="pi pi-filter-slash"
          className="p-button-sm p-button-text"
          onClick={clearFilters}
          tooltip="Limpar filtros"
        />
        <Button
          icon="pi pi-refresh"
          className="p-button-sm p-button-text"
          onClick={load}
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
        emptyMessage="Nenhum pedido encontrado com esses filtros."
      >
        <Column field="id" header="#" sortable style={{ width: "5rem" }} />
        <Column field="date" header="Data" body={dateBody} sortable style={{ width: "12rem" }} />
        <Column header="Cliente" body={clienteBody} />
        <Column field="status" header="Status" body={statusBody} sortable style={{ width: "11rem" }} />
        <Column field="totalItens" header="Itens" sortable style={{ width: "5rem" }} />
        <Column
          field="valorFinal"
          header="Valor"
          body={valorBody}
          sortable
          style={{ width: "10rem", textAlign: "right" as const }}
        />
        <Column header="Ações" body={actionBody} style={{ width: "5rem" }} />
      </DataTable>
    </div>
  );
};

export default AdminOrdersPage;
