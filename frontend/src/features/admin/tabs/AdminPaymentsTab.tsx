import React, { useEffect, useState } from 'react';
import {
  Check,
  CheckCircle2,
  Copy,
  RotateCcw,
  ShieldAlert,
  ShieldCheck,
  X,
} from 'lucide-react';
import { useRoastRush } from '../../../context/RoastRushContext';
import { formatVnd } from '../../../utils/format';
import { PaymentProvider, PaymentStatus, PaymentTransaction } from '../../../types/domain.types';
import { PaginationBar } from '../../../components/common/PaginationBar';
import { useDebounce } from '../../../hooks/useDebounce';
import { adminApi, SettlementOutboxDto } from '../api/admin.api';

interface AdminPaymentsTabProps {
  searchKeyword: string;
}

type PaymentStatusFilter = 'ALL' | 'SUCCESS' | 'PENDING' | 'FAILED' | 'REFUNDED';

const getStatusBadge = (status: PaymentStatus) => {
  switch (status) {
    case PaymentStatus.SUCCESS:
      return {
        label: 'SUCCESS (Đã thu)',
        cls: 'bg-emerald-50 text-emerald-700 border-emerald-200',
      };
    case PaymentStatus.REFUNDED:
      return {
        label: 'REFUNDED (Đã hoàn tiền)',
        cls: 'bg-purple-50 text-purple-700 border-purple-200',
      };
    case PaymentStatus.FAILED:
      return {
        label: 'FAILED (Thất bại)',
        cls: 'bg-rose-50 text-rose-700 border-rose-200',
      };
    default:
      return {
        label: `${status} (Đang chờ)`,
        cls: 'bg-amber-50 text-amber-800 border-amber-200',
      };
  }
};

export const AdminPaymentsTab: React.FC<AdminPaymentsTabProps> = ({ searchKeyword }) => {
  const { showToast, reloadAdminData } = useRoastRush();
  const [providerFilter, setProviderFilter] = useState<'ALL' | PaymentProvider>('ALL');
  const [statusFilter, setStatusFilter] = useState<PaymentStatusFilter>('ALL');
  const [copiedId, setCopiedId] = useState<string | null>(null);
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(5);
  const [pagedTransactions, setPagedTransactions] = useState<PaymentTransaction[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [isLoading, setIsLoading] = useState(false);
  const [reloadTick, setReloadTick] = useState(0);
  const debouncedKeyword = useDebounce(searchKeyword, 300);

  // Outbox state
  const [outboxFilter, setOutboxFilter] = useState<'ALL' | 'PENDING' | 'FAILED' | 'DELIVERED'>('ALL');
  const [outboxEntries, setOutboxEntries] = useState<SettlementOutboxDto[]>([]);
  const [retryingOutboxId, setRetryingOutboxId] = useState<string | null>(null);

  // Refund modal state
  const [refundTarget, setRefundTarget] = useState<PaymentTransaction | null>(null);
  const [refundReason, setRefundReason] = useState('');
  const [isRefunding, setIsRefunding] = useState(false);

  useEffect(() => {
    setPage(0);
  }, [debouncedKeyword, providerFilter, statusFilter, pageSize]);

  useEffect(() => {
    let cancelled = false;
    setIsLoading(true);
    adminApi
      .getPaymentTransactionsPage({
        page,
        size: pageSize,
        keyword: debouncedKeyword,
        provider: providerFilter,
        status: statusFilter,
        sort: 'PROCESSED_DESC',
      })
      .then((res) => {
        if (!cancelled && res.success && res.data) {
          setPagedTransactions(res.data.content);
          setTotalElements(res.data.totalElements);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setPagedTransactions([]);
          setTotalElements(0);
        }
      })
      .finally(() => {
        if (!cancelled) setIsLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [page, pageSize, debouncedKeyword, providerFilter, statusFilter, reloadTick]);

  useEffect(() => {
    let cancelled = false;
    adminApi
      .getOutboxEntriesApi(outboxFilter)
      .then((res) => {
        if (!cancelled && res.success && Array.isArray(res.data)) {
          setOutboxEntries(res.data);
        }
      })
      .catch(() => {
        if (!cancelled) setOutboxEntries([]);
      });
    return () => {
      cancelled = true;
    };
  }, [outboxFilter, reloadTick]);

  const handleRetryOutbox = async (entry: SettlementOutboxDto) => {
    if (retryingOutboxId) return;
    setRetryingOutboxId(entry.id);
    try {
      const res = await adminApi.retryOutboxEntryApi(entry.id);
      if (res.success && res.data) {
        showToast(
          res.data.status === 'DELIVERED' ? 'success' : 'warn',
          `Outbox #${entry.orderCode}: trạng thái hiện tại ${res.data.status}.`
        );
        setReloadTick((t) => t + 1);
      }
    } catch {
      showToast('error', 'Không thể thử gửi lại Outbox lúc này.');
    } finally {
      setRetryingOutboxId(null);
    }
  };

  const handleCopyKey = (txId: string, key: string) => {
    navigator.clipboard?.writeText(key);
    setCopiedId(txId);
    setTimeout(() => setCopiedId(null), 2000);
  };

  const handleConfirmRefund = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!refundTarget || isRefunding) return;
    setIsRefunding(true);
    try {
      const res = await adminApi.refundPaymentApi(refundTarget.id, refundReason);
      if (res.success) {
        showToast(
          'success',
          `Đã hoàn tiền giao dịch ${refundTarget.transactionRef} và đồng bộ đơn ${refundTarget.orderCode} sang REFUNDED.`
        );
        setRefundTarget(null);
        setRefundReason('');
        setReloadTick((t) => t + 1);
        void reloadAdminData();
      }
    } catch {
      showToast('error', 'Không thể hoàn tiền giao dịch này (chỉ hoàn tiền giao dịch SUCCESS).');
    } finally {
      setIsRefunding(false);
    }
  };

  return (
    <>
      <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-5">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
          <div>
            <h2 className="text-base font-bold text-stone-900">
              Nhật ký Đối soát Giao dịch &amp; Hoàn tiền (Refund)
            </h2>
            <p className="text-xs text-stone-500">
              Phân trang phía máy chủ, kiểm chứng chữ ký HMAC (VNPay / MoMo), khóa Idempotency-Key &amp; hoàn tiền
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <div className="flex items-center gap-1.5">
              {[
                { id: 'ALL', label: 'Tất cả cổng' },
                { id: PaymentProvider.VNPAY, label: 'VNPay QR' },
                { id: PaymentProvider.VIETQR, label: 'VietQR' },
                { id: PaymentProvider.MOMO, label: 'Ví MoMo' },
                { id: PaymentProvider.COD, label: 'COD' },
              ].map((p) => (
                <button
                  type="button"
                  key={p.id}
                  onClick={() => {
                    setProviderFilter(p.id as 'ALL' | PaymentProvider);
                    setPage(0);
                  }}
                  className={`px-3 py-1.5 rounded-lg text-xs font-bold transition ${
                    providerFilter === p.id
                      ? 'bg-amber-800 text-white'
                      : 'bg-stone-100 text-stone-600 hover:bg-stone-200'
                  }`}
                >
                  {p.label}
                </button>
              ))}
            </div>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          {(
            [
              { id: 'ALL', label: 'Tất cả trạng thái' },
              { id: 'SUCCESS', label: 'Thành công' },
              { id: 'PENDING', label: 'Đang chờ / Khởi tạo' },
              { id: 'FAILED', label: 'Thất bại' },
              { id: 'REFUNDED', label: 'Đã hoàn tiền' },
            ] as Array<{ id: PaymentStatusFilter; label: string }>
          ).map((s) => (
            <button
              key={s.id}
              type="button"
              onClick={() => {
                setStatusFilter(s.id);
                setPage(0);
              }}
              className={`px-3 py-1.5 rounded-lg text-xs font-bold transition ${
                statusFilter === s.id
                  ? 'bg-stone-900 text-white'
                  : 'bg-stone-100 text-stone-600 hover:bg-stone-200'
              }`}
            >
              {s.label}
            </button>
          ))}
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-stone-200 text-stone-500 uppercase">
                <th className="py-3 font-semibold">Mã đơn</th>
                <th className="py-3 font-semibold">Cổng &amp; Mã tham chiếu</th>
                <th className="py-3 font-semibold">Số tiền</th>
                <th className="py-3 font-semibold">Trạng thái</th>
                <th className="py-3 font-semibold">Idempotency-Key</th>
                <th className="py-3 font-semibold">Chữ ký HMAC</th>
                <th className="py-3 font-semibold">Thời gian xử lý</th>
                <th className="py-3 font-semibold text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-stone-100">
              {isLoading ? (
                <tr>
                  <td colSpan={8} className="py-12 text-center text-stone-400">
                    Đang tải lịch sử giao dịch từ payment-service...
                  </td>
                </tr>
              ) : pagedTransactions.length === 0 ? (
                <tr>
                  <td colSpan={8} className="py-12 text-center text-stone-400">
                    Không có giao dịch nào khớp bộ lọc hiện tại.
                  </td>
                </tr>
              ) : (
                pagedTransactions.map((tx) => {
                  const statusBadge = getStatusBadge(tx.status);
                  return (
                    <tr key={tx.id} className="hover:bg-stone-50">
                      <td className="py-4 font-mono font-bold text-stone-900">{tx.orderCode}</td>
                      <td className="py-4">
                        <div className="flex items-center gap-2">
                          <span
                            className={`px-2 py-0.5 rounded font-bold text-[10px] ${
                              tx.provider === PaymentProvider.VNPAY
                                ? 'bg-blue-50 text-blue-700 border border-blue-200'
                                : tx.provider === PaymentProvider.VIETQR
                                ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
                                : tx.provider === PaymentProvider.COD
                                ? 'bg-amber-50 text-amber-800 border border-amber-200'
                                : 'bg-pink-50 text-pink-700 border border-pink-200'
                            }`}
                          >
                            {tx.provider}
                          </span>
                          <span className="font-mono font-semibold text-stone-800">
                            {tx.transactionRef}
                          </span>
                        </div>
                        {tx.providerTransactionNo && (
                          <div className="text-[11px] text-stone-400 mt-0.5">
                            Provider TransNo: {tx.providerTransactionNo}
                          </div>
                        )}
                      </td>
                      <td className="py-4 font-bold text-stone-900">{formatVnd(tx.amountVnd)}</td>
                      <td className="py-4">
                        <span
                          className={`inline-flex items-center px-2.5 py-1 rounded-full border font-bold text-[11px] ${statusBadge.cls}`}
                        >
                          {statusBadge.label}
                        </span>
                      </td>
                      <td className="py-4">
                        <button
                          type="button"
                          onClick={() => handleCopyKey(tx.id, tx.idempotencyKey)}
                          className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg bg-stone-100 hover:bg-stone-200 font-mono text-[11px] text-stone-700 transition"
                          title={tx.idempotencyKey}
                        >
                          <span>{tx.idempotencyKey.slice(0, 14)}...</span>
                          {copiedId === tx.id ? (
                            <Check className="w-3 h-3 text-emerald-600" />
                          ) : (
                            <Copy className="w-3 h-3 text-stone-400" />
                          )}
                        </button>
                      </td>
                      <td className="py-4">
                        {tx.signatureVerified ? (
                          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200 font-bold text-[11px]">
                            <ShieldCheck className="w-3.5 h-3.5" />
                            <span>HMAC Verified ✓</span>
                          </span>
                        ) : (
                          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-stone-100 text-stone-600 border border-stone-200 font-semibold text-[11px]">
                            <ShieldAlert className="w-3.5 h-3.5" />
                            <span>Chưa xác thực</span>
                          </span>
                        )}
                      </td>
                      <td className="py-4 text-stone-500">
                        <div className="inline-flex items-center gap-1 text-stone-700 font-semibold">
                          {tx.status === PaymentStatus.SUCCESS ? (
                            <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600" />
                          ) : (
                            <ShieldAlert className="w-3.5 h-3.5 text-amber-600" />
                          )}
                          <span>
                            {tx.processedAt
                              ? new Date(tx.processedAt).toLocaleString('vi-VN')
                              : 'Chờ webhook'}
                          </span>
                        </div>
                      </td>
                      <td className="py-4 text-right">
                        {tx.status === PaymentStatus.SUCCESS ? (
                          <button
                            type="button"
                            onClick={() => {
                              setRefundTarget(tx);
                              setRefundReason('');
                            }}
                            className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-rose-50 hover:bg-rose-100 text-rose-700 border border-rose-200 font-bold transition"
                          >
                            <RotateCcw className="w-3.5 h-3.5" />
                            <span>Hoàn tiền</span>
                          </button>
                        ) : (
                          <span className="text-stone-400">—</span>
                        )}
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>

        <PaginationBar
          page={page}
          size={pageSize}
          totalElements={totalElements}
          onPageChange={setPage}
          onSizeChange={(s) => {
            setPageSize(s);
            setPage(0);
          }}
        />
      </div>

      {/* Settlement Outbox Queue Monitor & Manual Retry */}
      <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 className="text-sm font-bold text-stone-900">
              Hàng đợi Đồng bộ Thanh toán (Settlement Outbox)
            </h3>
            <p className="text-xs text-stone-500">
              Theo dõi &amp; gửi lại (Retry) sự kiện đồng bộ đơn hàng PAID và cộng điểm thành viên
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-1.5">
            {(['ALL', 'FAILED', 'PENDING', 'DELIVERED'] as const).map((st) => (
              <button
                key={st}
                type="button"
                onClick={() => setOutboxFilter(st)}
                className={`px-3 py-1.5 rounded-lg text-xs font-bold transition ${
                  outboxFilter === st
                    ? 'bg-amber-800 text-white'
                    : 'bg-stone-100 text-stone-600 hover:bg-stone-200'
                }`}
              >
                {st === 'ALL' ? 'Tất cả' : st}
              </button>
            ))}
          </div>
        </div>

        <div className="overflow-x-auto border border-stone-200 rounded-xl">
          <table className="w-full text-left text-xs">
            <thead className="bg-stone-50 border-b border-stone-200 text-stone-500 uppercase text-[11px]">
              <tr>
                <th className="py-2.5 px-3 font-bold">Mã đơn</th>
                <th className="py-2.5 px-3 font-bold">Số tiền</th>
                <th className="py-2.5 px-3 font-bold">Trạng thái</th>
                <th className="py-2.5 px-3 font-bold">Số lần thử</th>
                <th className="py-2.5 px-3 font-bold">Chi tiết lỗi</th>
                <th className="py-2.5 px-3 font-bold text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-stone-100">
              {outboxEntries.length === 0 ? (
                <tr>
                  <td colSpan={6} className="py-6 text-center text-stone-400">
                    Không có bản ghi Outbox nào trong trạng thái đã chọn.
                  </td>
                </tr>
              ) : (
                outboxEntries.map((entry) => (
                  <tr key={entry.id} className="hover:bg-stone-50/70">
                    <td className="py-2.5 px-3 font-mono font-bold text-stone-900">
                      {entry.orderCode}
                    </td>
                    <td className="py-2.5 px-3 font-bold text-stone-800">
                      {formatVnd(entry.amountVnd)}
                    </td>
                    <td className="py-2.5 px-3">
                      <span
                        className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${
                          entry.status === 'DELIVERED'
                            ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                            : entry.status === 'FAILED'
                            ? 'bg-rose-50 text-rose-700 border-rose-200'
                            : 'bg-amber-50 text-amber-800 border-amber-200'
                        }`}
                      >
                        {entry.status}
                      </span>
                    </td>
                    <td className="py-2.5 px-3 font-mono">{entry.attempts}</td>
                    <td className="py-2.5 px-3 text-stone-500 max-w-xs truncate">
                      {entry.lastError || '—'}
                    </td>
                    <td className="py-2.5 px-3 text-right">
                      {entry.status !== 'DELIVERED' ? (
                        <button
                          type="button"
                          disabled={retryingOutboxId === entry.id}
                          onClick={() => void handleRetryOutbox(entry)}
                          className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-amber-800 hover:bg-amber-900 disabled:bg-stone-300 text-white text-[11px] font-bold"
                        >
                          <RotateCcw className="w-3 h-3" />
                          <span>{retryingOutboxId === entry.id ? 'Đang gửi...' : 'Thử gửi lại'}</span>
                        </button>
                      ) : (
                        <span className="text-emerald-700 font-semibold">Đã đồng bộ</span>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {refundTarget && (
        <div className="fixed inset-0 z-50 bg-stone-950/60 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-white w-full max-w-md rounded-3xl border border-stone-200 shadow-2xl overflow-hidden text-xs">
            <div className="px-6 py-4 border-b border-stone-100 flex items-center justify-between">
              <div>
                <h3 className="text-sm font-black text-stone-900">Xác nhận Hoàn tiền Giao dịch</h3>
                <p className="text-stone-500 mt-0.5 font-mono">{refundTarget.transactionRef}</p>
              </div>
              <button
                type="button"
                onClick={() => setRefundTarget(null)}
                className="p-1.5 rounded-lg text-stone-400 hover:text-stone-800 hover:bg-stone-100"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <form onSubmit={handleConfirmRefund} className="p-6 space-y-4">
              <div className="p-3.5 rounded-xl bg-amber-50 border border-amber-200 space-y-1">
                <div className="font-bold text-amber-950">
                  Đơn hàng: {refundTarget.orderCode} • Số tiền hoàn: {formatVnd(refundTarget.amountVnd)}
                </div>
                <p className="text-amber-900">
                  Thao tác này sẽ chuyển đơn hàng sang trạng thái REFUNDED, hoàn lại tồn kho sản phẩm và ghi nhận Audit Log.
                </p>
              </div>
              <div>
                <label className="font-bold text-stone-700 block mb-1">
                  Lý do hoàn tiền (tùy chọn)
                </label>
                <textarea
                  rows={3}
                  value={refundReason}
                  onChange={(e) => setRefundReason(e.target.value)}
                  placeholder="VD: Khách yêu cầu hủy trước khi rang / Thanh toán trùng..."
                  className="w-full px-3.5 py-2.5 rounded-xl border border-stone-300"
                />
              </div>
              <div className="flex items-center justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setRefundTarget(null)}
                  className="px-4 py-2 rounded-xl border border-stone-200 text-stone-700 font-bold"
                >
                  Đóng
                </button>
                <button
                  type="submit"
                  disabled={isRefunding}
                  className="px-5 py-2 rounded-xl bg-rose-700 hover:bg-rose-800 disabled:bg-stone-300 text-white font-bold"
                >
                  {isRefunding ? 'Đang hoàn tiền...' : 'Xác nhận Hoàn tiền'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </>
  );
};
