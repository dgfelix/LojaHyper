import { useCallback, useEffect, useRef, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { Toast } from "primereact/toast";
import { Button } from "primereact/button";
import { Tag } from "primereact/tag";
import { TabView, TabPanel } from "primereact/tabview";
import { DataTable } from "primereact/datatable";
import { Column } from "primereact/column";
import { Timeline } from "primereact/timeline";
import { Dialog } from "primereact/dialog";
import { Dropdown } from "primereact/dropdown";
import { InputText } from "primereact/inputtext";
import { InputTextarea } from "primereact/inputtextarea";
import { ProgressSpinner } from "primereact/progressspinner";
import { FileUpload } from "primereact/fileupload";
import type { FileUploadHandlerEvent } from "primereact/fileupload";
import { useAuth } from "@/context/hooks/use-auth";
import AdminOrderService, {
  type AttachmentType,
  type OrderDetail,
} from "@/services/admin-order-service";
import type { OrderStatus } from "@/services/dashboard-service";

const STATUS_LABEL: Record<OrderStatus, string> = {
  AGUARDANDO_PAGAMENTO: "Aguardando Pagamento",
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

/** Transições válidas no cliente (devem bater com o backend). */
const NEXT_STATUS: Record<OrderStatus, OrderStatus[]> = {
  AGUARDANDO_PAGAMENTO: ["PAGO", "CANCELADO"],
  PAGO: ["EM_SEPARACAO", "CANCELADO"],
  EM_SEPARACAO: ["EM_TRANSPORTE"],
  EM_TRANSPORTE: ["ENTREGUE"],
  ENTREGUE: [],
  CANCELADO: [],
};

const ATTACHMENT_TYPE_OPTIONS: { label: string; value: AttachmentType }[] = [
  { label: "Nota Fiscal (PDF)", value: "NOTA_FISCAL" },
  { label: "Comprovante de Pagamento", value: "COMPROVANTE_PAGAMENTO" },
  { label: "Outros", value: "OUTROS" },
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

const fmtSize = (bytes: number) => {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`;
};

export const AdminOrderDetailPage = () => {
  const { id } = useParams<{ id: string }>();
  const orderId = Number(id);
  const navigate = useNavigate();
  const toast = useRef<Toast>(null);
  const { hasRole } = useAuth();

  const canEditStatus = hasRole(["ROLE_ADMIN", "ROLE_OPERADOR"]);
  const canUpload = hasRole(["ROLE_ADMIN", "ROLE_OPERADOR"]);
  const canDeleteAttachment = hasRole("ROLE_ADMIN");

  const [order, setOrder] = useState<OrderDetail | null>(null);
  const [loading, setLoading] = useState(true);

  // Dialog de status
  const [statusDialogOpen, setStatusDialogOpen] = useState(false);
  const [newStatus, setNewStatus] = useState<OrderStatus | null>(null);
  const [rastreio, setRastreio] = useState("");
  const [observacao, setObservacao] = useState("");
  const [saving, setSaving] = useState(false);

  // Upload tipo
  const [uploadType, setUploadType] = useState<AttachmentType>("NOTA_FISCAL");
  const fileUploadRef = useRef<FileUpload>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const d = await AdminOrderService.getDetail(orderId);
      setOrder(d);
    } catch (err: any) {
      toast.current?.show({
        severity: "error",
        summary: "Erro",
        detail: err?.response?.data?.message || "Não foi possível carregar o pedido.",
        life: 4000,
      });
    } finally {
      setLoading(false);
    }
  }, [orderId]);

  useEffect(() => {
    load();
  }, [load]);

  const openStatusDialog = () => {
    if (!order) return;
    setNewStatus(null);
    setRastreio(order.codigoRastreio ?? "");
    setObservacao("");
    setStatusDialogOpen(true);
  };

  const saveStatus = async () => {
    if (!order || !newStatus) return;
    setSaving(true);
    try {
      await AdminOrderService.updateStatus(order.id, {
        status: newStatus,
        codigoRastreio: rastreio.trim() || null,
        observacao: observacao.trim() || null,
      });
      toast.current?.show({
        severity: "success",
        summary: "Status alterado",
        detail: `Pedido agora em ${STATUS_LABEL[newStatus]}.`,
        life: 3000,
      });
      setStatusDialogOpen(false);
      await load();
    } catch (err: any) {
      toast.current?.show({
        severity: "error",
        summary: "Falha ao alterar status",
        detail:
          err?.response?.data?.message ||
          "Não foi possível alterar o status do pedido.",
        life: 6000,
      });
    } finally {
      setSaving(false);
    }
  };

  const onUpload = async (event: FileUploadHandlerEvent) => {
    if (!order) return;
    const file = event.files[0];
    if (!file) return;
    try {
      await AdminOrderService.uploadAttachment(order.id, uploadType, file);
      toast.current?.show({
        severity: "success",
        summary: "Anexo enviado",
        detail: file.name,
        life: 3000,
      });
      fileUploadRef.current?.clear();
      await load();
    } catch (err: any) {
      toast.current?.show({
        severity: "error",
        summary: "Falha no envio",
        detail: err?.response?.data?.message || "Não foi possível enviar o anexo.",
        life: 6000,
      });
      fileUploadRef.current?.clear();
    }
  };

  const onDownload = async (attachmentId: number, fileName: string) => {
    try {
      await AdminOrderService.downloadAttachment(orderId, attachmentId, fileName);
    } catch {
      toast.current?.show({
        severity: "error",
        summary: "Erro",
        detail: "Não foi possível baixar o anexo.",
        life: 3000,
      });
    }
  };

  const onDeleteAttachment = async (attachmentId: number) => {
    if (!confirm("Remover este anexo? A ação é permanente.")) return;
    try {
      await AdminOrderService.deleteAttachment(orderId, attachmentId);
      toast.current?.show({
        severity: "success",
        summary: "Anexo removido",
        life: 2000,
      });
      await load();
    } catch (err: any) {
      toast.current?.show({
        severity: "error",
        summary: "Erro",
        detail: err?.response?.data?.message || "Não foi possível remover.",
        life: 4000,
      });
    }
  };

  const nfWarning =
    order && newStatus === "EM_TRANSPORTE"
      ? !order.attachments.some(
          (a) => a.type === "NOTA_FISCAL" && a.contentType === "application/pdf"
        )
      : false;

  if (loading) {
    return (
      <div style={{ display: "flex", justifyContent: "center", padding: "100px 0" }}>
        <ProgressSpinner style={{ width: "48px", height: "48px" }} strokeWidth="4" />
      </div>
    );
  }

  if (!order) {
    return (
      <div className="card">
        <Toast ref={toast} />
        <p>Pedido não encontrado.</p>
        <Button label="Voltar" icon="pi pi-arrow-left" onClick={() => navigate("/admin/orders")} />
      </div>
    );
  }

  const nextOptions = NEXT_STATUS[order.status].map((s) => ({
    label: STATUS_LABEL[s],
    value: s,
  }));
  const finalStatus = nextOptions.length === 0;

  return (
    <div className="card">
      <Toast ref={toast} />

      {/* Cabeçalho */}
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "12px", flexWrap: "wrap", marginBottom: "16px" }}>
        <div style={{ display: "flex", alignItems: "center", gap: "12px" }}>
          <Button
            icon="pi pi-arrow-left"
            className="p-button-text p-button-sm"
            onClick={() => navigate("/admin/orders")}
            tooltip="Voltar à lista"
          />
          <div>
            <h2 className="text-xl m-0">Pedido #{order.id}</h2>
            <small style={{ color: "#6b7280" }}>{fmtDate(order.date)}</small>
          </div>
        </div>
        <div style={{ display: "flex", gap: "8px", alignItems: "center" }}>
          <Tag value={STATUS_LABEL[order.status]} severity={STATUS_SEVERITY[order.status]} />
          {canEditStatus && !finalStatus && (
            <Button
              label="Alterar status"
              icon="pi pi-pencil"
              className="p-button-sm"
              onClick={openStatusDialog}
            />
          )}
        </div>
      </div>

      <TabView>
        {/* ---------- ITENS ---------- */}
        <TabPanel header="Itens" leftIcon="pi pi-list mr-2">
          <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(220px,1fr))", gap: "12px", marginBottom: "16px" }}>
            <InfoCard title="Cliente" lines={[order.clienteDisplayName, `@${order.clienteUsername}`, order.clienteEmail || "-"]} />
            {order.address && (
              <InfoCard
                title="Endereço de entrega"
                lines={[order.address.street, order.address.city, `CEP ${order.address.cep}`]}
              />
            )}
            <InfoCard
              title="Pagamento"
              lines={[
                `Forma: ${order.formaPgto}`,
                `Subtotal: ${fmtBRL(order.valorInicial)}`,
                `Desconto: ${fmtBRL(order.desconto)}`,
                `Total: ${fmtBRL(order.valorFinal)}`,
              ]}
            />
            {order.codigoRastreio && (
              <InfoCard title="Rastreio" lines={[order.codigoRastreio]} />
            )}
          </div>

          <DataTable value={order.itens} stripedRows>
            <Column field="productName" header="Produto" />
            <Column
              field="quantity"
              header="Qtd."
              style={{ width: "6rem", textAlign: "right" as const }}
            />
            <Column
              field="price"
              header="Unitário"
              body={(r) => fmtBRL(r.price)}
              style={{ width: "9rem", textAlign: "right" as const }}
            />
            <Column
              header="Total"
              body={(r) => fmtBRL(r.price * r.quantity)}
              style={{ width: "9rem", textAlign: "right" as const }}
            />
          </DataTable>
        </TabPanel>

        {/* ---------- ANEXOS ---------- */}
        <TabPanel header={`Anexos (${order.attachments.length})`} leftIcon="pi pi-paperclip mr-2">
          {canUpload && (
            <div style={{ marginBottom: "16px", padding: "14px", background: "#1f2937", border: "1px solid #374151", borderRadius: "10px" }}>
              <div style={{ display: "flex", gap: "8px", alignItems: "center", flexWrap: "wrap" }}>
                <Dropdown
                  value={uploadType}
                  options={ATTACHMENT_TYPE_OPTIONS}
                  onChange={(e) => setUploadType(e.value)}
                  style={{ minWidth: "220px" }}
                />
                <FileUpload
                  ref={fileUploadRef}
                  mode="basic"
                  auto
                  chooseLabel="Enviar arquivo"
                  customUpload
                  uploadHandler={onUpload}
                  accept="application/pdf,image/png,image/jpeg"
                  maxFileSize={10 * 1024 * 1024}
                />
                <small style={{ color: "#9ca3af" }}>
                  Até 10MB. Para NOTA_FISCAL somente PDF.
                </small>
              </div>
            </div>
          )}

          <DataTable value={order.attachments} stripedRows emptyMessage="Nenhum anexo.">
            <Column field="type" header="Tipo" style={{ width: "10rem" }} />
            <Column field="fileName" header="Arquivo" />
            <Column field="contentType" header="MIME" style={{ width: "10rem" }} />
            <Column
              field="sizeBytes"
              header="Tamanho"
              body={(r) => fmtSize(r.sizeBytes)}
              style={{ width: "8rem" }}
            />
            <Column
              field="uploadedAt"
              header="Enviado em"
              body={(r) => fmtDate(r.uploadedAt)}
              style={{ width: "12rem" }}
            />
            <Column
              header="Ações"
              style={{ width: "8rem" }}
              body={(r) => (
                <div style={{ display: "flex", gap: "4px" }}>
                  <Button
                    icon="pi pi-download"
                    className="p-button-sm p-button-text"
                    onClick={() => onDownload(r.id, r.fileName)}
                    tooltip="Baixar"
                  />
                  {canDeleteAttachment && (
                    <Button
                      icon="pi pi-trash"
                      className="p-button-sm p-button-text p-button-danger"
                      onClick={() => onDeleteAttachment(r.id)}
                      tooltip="Remover"
                    />
                  )}
                </div>
              )}
            />
          </DataTable>
        </TabPanel>

        {/* ---------- HISTÓRICO ---------- */}
        <TabPanel header={`Histórico (${order.history.length})`} leftIcon="pi pi-history mr-2">
          {order.history.length === 0 ? (
            <p style={{ color: "#9ca3af" }}>Nenhuma alteração de status registrada.</p>
          ) : (
            <Timeline
              value={order.history}
              align="left"
              content={(h) => (
                <div style={{ paddingBottom: "12px" }}>
                  <div style={{ display: "flex", gap: "8px", alignItems: "center", flexWrap: "wrap" }}>
                    {h.previousStatus && (
                      <Tag
                        value={STATUS_LABEL[h.previousStatus as OrderStatus]}
                        severity={STATUS_SEVERITY[h.previousStatus as OrderStatus]}
                      />
                    )}
                    <i className="pi pi-arrow-right" style={{ color: "#6b7280" }} />
                    <Tag
                      value={STATUS_LABEL[h.newStatus as OrderStatus]}
                      severity={STATUS_SEVERITY[h.newStatus as OrderStatus]}
                    />
                  </div>
                  <div style={{ marginTop: "6px", fontSize: "12px", color: "#9ca3af" }}>
                    {fmtDate(h.changedAt)} · por{" "}
                    <strong style={{ color: "#f3f4f6" }}>
                      {h.changedByDisplayName || h.changedByUsername || "sistema"}
                    </strong>
                  </div>
                  {h.observacao && (
                    <div style={{ marginTop: "6px", color: "#d1d5db", fontSize: "13px" }}>
                      "{h.observacao}"
                    </div>
                  )}
                </div>
              )}
            />
          )}
        </TabPanel>
      </TabView>

      {/* Dialog alterar status */}
      <Dialog
        header="Alterar status do pedido"
        visible={statusDialogOpen}
        style={{ width: "28rem", maxWidth: "95vw" }}
        modal
        onHide={() => setStatusDialogOpen(false)}
        footer={
          <div className="flex justify-end gap-2">
            <Button
              label="Cancelar"
              className="p-button-text"
              onClick={() => setStatusDialogOpen(false)}
              disabled={saving}
            />
            <Button
              label="Confirmar"
              icon="pi pi-check"
              onClick={saveStatus}
              loading={saving}
              disabled={saving || !newStatus}
            />
          </div>
        }
      >
        <div className="p-fluid flex flex-column gap-3">
          <div>
            <label className="block mb-2">Novo status</label>
            <Dropdown
              value={newStatus}
              options={nextOptions}
              onChange={(e) => setNewStatus(e.value)}
              placeholder={
                finalStatus
                  ? "Pedido em estado final"
                  : "Selecione o novo status"
              }
              disabled={finalStatus}
            />
            <small style={{ color: "#9ca3af" }}>
              Transições permitidas a partir de {STATUS_LABEL[order.status]}.
            </small>
          </div>
          {nfWarning && (
            <div style={{
              background: "#78350f",
              border: "1px solid #b45309",
              borderRadius: "8px",
              padding: "10px 12px",
              color: "#fde68a",
              fontSize: "13px",
            }}>
              <i className="pi pi-exclamation-triangle" style={{ marginRight: "6px" }} />
              Para mover para <strong>Em Transporte</strong>, anexe primeiro a Nota Fiscal em PDF (aba <em>Anexos</em>).
            </div>
          )}
          <div>
            <label className="block mb-2">Código de rastreio (opcional)</label>
            <InputText
              value={rastreio}
              onChange={(e) => setRastreio(e.target.value)}
              placeholder="BR123456789"
            />
          </div>
          <div>
            <label className="block mb-2">Observação (opcional)</label>
            <InputTextarea
              value={observacao}
              onChange={(e) => setObservacao(e.target.value)}
              rows={3}
              placeholder="Alguma observação interna"
            />
          </div>
        </div>
      </Dialog>
    </div>
  );
};

interface InfoCardProps {
  title: string;
  lines: string[];
}
const InfoCard = ({ title, lines }: InfoCardProps) => (
  <div style={{
    background: "#1f2937",
    border: "1px solid #374151",
    borderRadius: "10px",
    padding: "14px 16px",
  }}>
    <span style={{
      fontSize: "10px",
      fontWeight: 700,
      color: "#60a5fa",
      textTransform: "uppercase",
      letterSpacing: "0.08em",
      display: "block",
      marginBottom: "6px",
    }}>
      {title}
    </span>
    {lines.map((line, i) => (
      <p key={i} style={{ color: "#f3f4f6", margin: "2px 0", fontSize: "13px" }}>
        {line}
      </p>
    ))}
  </div>
);

export default AdminOrderDetailPage;
