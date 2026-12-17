import React, { useEffect, useState } from 'react';
import { Eye, FileClock, RefreshCw, X } from 'lucide-react';
import { PaginationBar } from '../../../components/common/PaginationBar';
import { useDebounce } from '../../../hooks/useDebounce';
import { AdminAuditLogDto, adminApi } from '../api/admin.api';

interface AdminAuditLogsTabProps {
  searchKeyword: string;
}

const TARGET_TYPE_FILTERS = [
  { id: 'ALL', label: 'Tất cả đối tượng' },
  { id: 'ORDER', label: 'Đơn hàng' },
  { id: 'PRODUCT', label: 'Sản phẩm & SKU' },
  { id: 'FLASH_SALE', label: 'Flash Sale' },
  { id: 'VOUCHER', label: 'Mã giảm giá' },
  { id: 'REVIEW', label: 'Đánh giá' },
  { id: 'PAYMENT', label: 'Thanh toán / Hoàn tiền' },
  { id: 'PAYMENT_OUTBOX', label: 'Outbox' },
  { id: 'CUSTOMER', label: 'Khách hàng' },
  { id: 'RESERVATION', label: 'Giữ chỗ 15p' },
  { id: 'SETTINGS', label: 'Cấu hình' },
];

export const AdminAuditLogsTab: React.FC<AdminAuditLogsTabProps> = ({ searchKeyword }) => {
  const [targetTypeFilter, setTargetTypeFilter] = useState<string>('ALL');
  const [actionFilter, setActionFilter] = useState<string>('');
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);
  const [logs, setLogs] = useState<AdminAuditLogDto[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [isLoading, setIsLoading] = useState(false);
  const [reloadTick, setReloadTick] = useState(0);
  const [selectedLog, setSelectedLog] = useState<AdminAuditLogDto | null>(null);
  const debouncedKeyword = useDebounce(searchKeyword, 300);

  useEffect(() => {
    setPage(0);
  }, [debouncedKeyword, targetTypeFilter, actionFilter, pageSize]);

  useEffect(() => {
    let cancelled = false;
    setIsLoading(true);
    adminApi
      .getAdminAuditLogsPage({
        page,
        size: pageSize,
        keyword: debouncedKeyword,
        targetType: targetTypeFilter,
        action: actionFilter.trim() || undefined,
      })
      .then((res) => {
        if (!cancelled && res.success && res.data) {
          setLogs(res.data.content);
          setTotalElements(res.data.totalElements);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setLogs([]);
          setTotalElements(0);
        }
      })
      .finally(() => {
        if (!cancelled) setIsLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [page, pageSize, debouncedKeyword, targetTypeFilter, actionFilter, reloadTick]);

  return (
    <>
      <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-2.5">
            <div className="p-2 rounded-xl bg-amber-50 text-amber-800 border border-amber-200">
              <FileClock className="w-4 h-4" />
            </div>
            <div>
              <h2 className="text-base font-bold text-stone-900">
                Nhật ký Thao tác Quản trị (Admin Audit Log)
              </h2>
              <p className="text-xs text-stone-500">
                Ghi nhận mọi thao tác nhạy cảm: đổi trạng thái đơn, sửa giá/tồn kho, khóa tài khoản, hoàn tiền và cấu hình hệ thống
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={() => setReloadTick((t) => t + 1)}
            disabled={isLoading}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-stone-100 hover:bg-stone-200 text-stone-700 text-xs font-bold transition"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin' : ''}`} />
            <span>Làm mới</span>
          </button>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex flex-wrap gap-1.5">
            {TARGET_TYPE_FILTERS.map((f) => (
              <button
                key={f.id}
                type="button"
                onClick={() => {
                  setTargetTypeFilter(f.id);
                  setPage(0);
                }}
                className={`px-3 py-1.5 rounded-lg text-xs font-bold transition ${
                  targetTypeFilter === f.id
                    ? 'bg-amber-800 text-white'
                    : 'bg-stone-100 text-stone-600 hover:bg-stone-200'
                }`}
              >
                {f.label}
              </button>
            ))}
          </div>
          <input
            type="text"
            value={actionFilter}
            onChange={(e) => setActionFilter(e.target.value)}
            placeholder="Lọc action (VD: REFUND, UPDATE...)"
            className="h-8 px-3 rounded-lg border border-stone-200 text-xs text-stone-700 w-52 focus:outline-none focus:border-amber-800"
          />
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-stone-200 text-stone-500 uppercase">
                <th className="py-3 font-semibold">Thời gian</th>
                <th className="py-3 font-semibold">Người thực hiện</th>
                <th className="py-3 font-semibold">Hành động &amp; Đối tượng</th>
                <th className="py-3 font-semibold">Tóm tắt thay đổi</th>
                <th className="py-3 font-semibold text-right">Chi tiết</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-stone-100">
              {isLoading ? (
                <tr>
                  <td colSpan={5} className="py-12 text-center text-stone-400">
                    Đang tải nhật ký thao tác từ order-service...
                  </td>
                </tr>
              ) : logs.length === 0 ? (
                <tr>
                  <td colSpan={5} className="py-12 text-center text-stone-400">
                    Chưa có bản ghi nhật ký nào khớp bộ lọc hiện tại.
                  </td>
                </tr>
              ) : (
                logs.map((log) => (
                  <tr key={log.id} className="hover:bg-stone-50">
                    <td className="py-3.5 text-stone-500 whitespace-nowrap">
                      {new Date(log.createdAt).toLocaleString('vi-VN')}
                    </td>
                    <td className="py-3.5">
                      <div className="font-bold text-stone-900">{log.actorEmail}</div>
                      <div className="font-mono text-[11px] text-stone-400">{log.actorId}</div>
                    </td>
                    <td className="py-3.5">
                      <div className="flex items-center gap-1.5">
                        <span className="px-2 py-0.5 rounded bg-stone-900 text-white font-mono text-[10px] font-bold">
                          {log.targetType}
                        </span>
                        <span className="font-mono font-semibold text-amber-900">{log.action}</span>
                      </div>
                      <div className="font-mono text-[11px] text-stone-500 mt-0.5">
                        ID: {log.targetId}
                      </div>
                    </td>
                    <td className="py-3.5 text-stone-700 max-w-md">{log.summary}</td>
                    <td className="py-3.5 text-right">
                      <button
                        type="button"
                        onClick={() => setSelectedLog(log)}
                        className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-stone-100 hover:bg-stone-200 text-stone-700 font-bold"
                      >
                        <Eye className="w-3.5 h-3.5" />
                        <span>Xem</span>
                      </button>
                    </td>
                  </tr>
                ))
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

      {selectedLog && (
        <div className="fixed inset-0 z-50 bg-stone-950/60 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-white w-full max-w-lg rounded-3xl border border-stone-200 shadow-2xl overflow-hidden text-xs">
            <div className="px-6 py-4 border-b border-stone-100 flex items-center justify-between">
              <div>
                <h3 className="text-sm font-black text-stone-900">{selectedLog.action}</h3>
                <p className="text-stone-500 font-mono mt-0.5">
                  {selectedLog.targetType} • {selectedLog.targetId}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setSelectedLog(null)}
                className="p-1.5 rounded-lg text-stone-400 hover:text-stone-800 hover:bg-stone-100"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <div className="p-6 space-y-4">
              <div className="text-stone-700 font-semibold">{selectedLog.summary}</div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div className="p-3 rounded-xl bg-stone-50 border border-stone-200">
                  <div className="font-bold text-stone-500 uppercase text-[10px] mb-1">
                    Giá trị trước (Before)
                  </div>
                  <pre className="font-mono text-[11px] text-stone-800 whitespace-pre-wrap break-all">
                    {selectedLog.beforeValue || '—'}
                  </pre>
                </div>
                <div className="p-3 rounded-xl bg-amber-50/70 border border-amber-200">
                  <div className="font-bold text-amber-800 uppercase text-[10px] mb-1">
                    Giá trị sau (After)
                  </div>
                  <pre className="font-mono text-[11px] text-amber-950 whitespace-pre-wrap break-all">
                    {selectedLog.afterValue || '—'}
                  </pre>
                </div>
              </div>
              <div className="text-stone-400 text-right">
                Thực hiện bởi {selectedLog.actorEmail} lúc{' '}
                {new Date(selectedLog.createdAt).toLocaleString('vi-VN')}
              </div>
            </div>
          </div>
        </div>
      )}
    </>
  );
};

