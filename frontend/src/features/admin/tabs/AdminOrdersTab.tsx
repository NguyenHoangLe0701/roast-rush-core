import React, { useEffect, useState } from 'react';
import { CheckSquare, Download, Eye, Flame, Truck } from 'lucide-react';
import { useRoastRush } from '../../../context/RoastRushContext';
import { formatVnd } from '../../../data/mockData';
import { Order, OrderStatus } from '../../../types/domain.types';
import { CustomDropdown, DropdownOption } from '../../../components/common/CustomDropdown';
import { PaginationBar } from '../../../components/common/PaginationBar';
import { useDebounce } from '../../../hooks/useDebounce';
import { adminApi, AdminOrdersQuery } from '../api/admin.api';

const ADMIN_ORDER_STATUS_OPTIONS: DropdownOption<OrderStatus>[] = [
  { value: OrderStatus.PENDING_PAYMENT, label: 'PENDING_PAYMENT (Chờ thanh toán)' },
  { value: OrderStatus.PAID, label: 'PAID (Đã thanh toán)' },
  { value: OrderStatus.ROASTING_PACKING, label: 'ROASTING_PACKING (Đang rang)' },
  { value: OrderStatus.SHIPPING, label: 'SHIPPING (Đang giao)' },
  { value: OrderStatus.DELIVERED, label: 'DELIVERED (Hoàn tất)' },
  { value: OrderStatus.CANCELLED, label: 'CANCELLED (Đã hủy)' },
  { value: OrderStatus.EXPIRED, label: 'EXPIRED (Hết hạn)' },
  { value: OrderStatus.REFUNDED, label: 'REFUNDED (Đã hoàn tiền)' },
];

const ORDER_SORT_OPTIONS: DropdownOption<NonNullable<AdminOrdersQuery['sort']>>[] = [
  { value: 'CREATED_DESC', label: 'Mới nhất' },
  { value: 'CREATED_ASC', label: 'Cũ nhất' },
  { value: 'TOTAL_DESC', label: 'Tổng tiền cao nhất' },
  { value: 'TOTAL_ASC', label: 'Tổng tiền thấp nhất' },
];

interface AdminOrdersTabProps {
  searchKeyword: string;
  orderStatusFilter: 'ALL' | OrderStatus;
  setOrderStatusFilter: (status: 'ALL' | OrderStatus) => void;
  onExportCsv: () => void;
  onInspectOrder: (order: Order) => void;
}

export const AdminOrdersTab: React.FC<AdminOrdersTabProps> = ({
  searchKeyword,
  orderStatusFilter,
  setOrderStatusFilter,
  onExportCsv,
  onInspectOrder,
}) => {
  const { showToast, reloadAdminData } = useRoastRush();
  const [selectedCodes, setSelectedCodes] = useState<string[]>([]);
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(5);
  const [sortBy, setSortBy] = useState<NonNullable<AdminOrdersQuery['sort']>>('CREATED_DESC');
  const [pagedOrders, setPagedOrders] = useState<Order[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [isLoading, setIsLoading] = useState(false);
  const [reloadTick, setReloadTick] = useState(0);
  const debouncedKeyword = useDebounce(searchKeyword, 300);

  useEffect(() => {
    setPage(0);
  }, [debouncedKeyword, orderStatusFilter, sortBy, pageSize]);

  useEffect(() => {
    let cancelled = false;
    setIsLoading(true);
    adminApi
      .getOrdersPage({
        page,
        size: pageSize,
        status: orderStatusFilter,
        keyword: debouncedKeyword,
        sort: sortBy,
      })
      .then((res) => {
        if (!cancelled && res.success && res.data) {
          setPagedOrders(res.data.content);
          setTotalElements(res.data.totalElements);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setPagedOrders([]);
          setTotalElements(0);
        }
      })
      .finally(() => {
        if (!cancelled) setIsLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [page, pageSize, orderStatusFilter, debouncedKeyword, sortBy, reloadTick]);

  const allOnPageSelected =
    pagedOrders.length > 0 && pagedOrders.every((o) => selectedCodes.includes(o.orderCode));

  const toggleSelectAllOnPage = () => {
    if (allOnPageSelected) {
      const pageCodeSet = new Set(pagedOrders.map((o) => o.orderCode));
      setSelectedCodes((prev) => prev.filter((code) => !pageCodeSet.has(code)));
    } else {
      const merged = new Set([...selectedCodes, ...pagedOrders.map((o) => o.orderCode)]);
      setSelectedCodes(Array.from(merged));
    }
  };

  const toggleSelectOne = (orderCode: string) => {
    setSelectedCodes((prev) =>
      prev.includes(orderCode) ? prev.filter((x) => x !== orderCode) : [...prev, orderCode]
    );
  };

  const handleUpdateSingleStatus = async (orderCode: string, status: OrderStatus) => {
    try {
      const res = await adminApi.updateOrderStatusApi(orderCode, status);
      if (res.success) {
        showToast('success', `Đã chuyển đơn ${orderCode} sang trạng thái ${status}.`);
        setReloadTick((t) => t + 1);
        void reloadAdminData();
      }
    } catch {
      showToast('error', 'Không thể cập nhật trạng thái đơn hàng.');
    }
  };

  const handleBulkStatus = async (status: OrderStatus) => {
    if (selectedCodes.length === 0) return;
    try {
      const res = await adminApi.bulkUpdateOrderStatusApi(selectedCodes, status);
      if (res.success) {
        showToast('success', `Đã cập nhật ${selectedCodes.length} đơn hàng sang ${status}.`);
        setSelectedCodes([]);
        setReloadTick((t) => t + 1);
        void reloadAdminData();
      }
    } catch {
      showToast('error', 'Không thể cập nhật hàng loạt đơn hàng.');
    }
  };

  return (
    <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-bold text-stone-900">Danh sách toàn bộ đơn hàng</h2>
          <p className="text-xs text-stone-500">
            Phân trang phía máy chủ, tích chọn duyệt hàng loạt, lọc theo trạng thái và xuất báo cáo CSV
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <CustomDropdown
            value={sortBy}
            options={ORDER_SORT_OPTIONS}
            onChange={(val) => setSortBy(val)}
            align="right"
            className="w-44"
            buttonClassName="h-9 px-3 rounded-xl text-xs font-semibold shadow-sm"
          />

          <button
            type="button"
            onClick={onExportCsv}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-stone-900 hover:bg-amber-800 text-white text-xs font-bold transition shadow-sm"
          >
            <Download className="w-3.5 h-3.5" />
            <span>Xuất CSV</span>
          </button>
        </div>
      </div>

      {/* Order Status Filter Pills */}
      <div className="flex flex-wrap gap-1.5">
        {[
          { id: 'ALL', label: 'Tất cả' },
          { id: OrderStatus.PENDING_PAYMENT, label: 'Chờ thanh toán' },
          { id: OrderStatus.PAID, label: 'Đã thanh toán' },
          { id: OrderStatus.ROASTING_PACKING, label: 'Đang rang' },
          { id: OrderStatus.SHIPPING, label: 'Đang giao' },
          { id: OrderStatus.DELIVERED, label: 'Hoàn tất' },
          { id: OrderStatus.CANCELLED, label: 'Đã hủy' },
          { id: OrderStatus.REFUNDED, label: 'Đã hoàn tiền' },
        ].map((tab) => (
          <button
            type="button"
            key={tab.id}
            onClick={() => {
              setOrderStatusFilter(tab.id as 'ALL' | OrderStatus);
              setPage(0);
            }}
            className={`px-3 py-1.5 rounded-lg text-xs font-bold transition ${
              orderStatusFilter === tab.id
                ? 'bg-amber-800 text-white'
                : 'bg-stone-100 text-stone-600 hover:bg-stone-200'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {/* Floating Bulk Action Bar */}
      {selectedCodes.length > 0 && (
        <div className="p-3.5 rounded-xl bg-amber-50 border border-amber-200 flex flex-wrap items-center justify-between gap-3 text-xs">
          <div className="flex items-center gap-2 font-bold text-amber-950">
            <CheckSquare className="w-4 h-4 text-amber-800" />
            <span>Đã chọn {selectedCodes.length} đơn hàng</span>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => void handleBulkStatus(OrderStatus.ROASTING_PACKING)}
              className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-amber-800 hover:bg-amber-900 text-white font-bold transition"
            >
              <Flame className="w-3.5 h-3.5" />
              <span>Chuyển sang Đang rang</span>
            </button>

            <button
              type="button"
              onClick={() => void handleBulkStatus(OrderStatus.SHIPPING)}
              className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-blue-700 hover:bg-blue-800 text-white font-bold transition"
            >
              <Truck className="w-3.5 h-3.5" />
              <span>Bàn giao Vận chuyển</span>
            </button>

            <button
              type="button"
              onClick={() => void handleBulkStatus(OrderStatus.CANCELLED)}
              className="px-3 py-1.5 rounded-lg bg-rose-50 hover:bg-rose-100 text-rose-700 border border-rose-200 font-bold transition"
            >
              Hủy đơn loạt
            </button>

            <button
              type="button"
              onClick={() => setSelectedCodes([])}
              className="px-2.5 py-1.5 text-stone-500 hover:text-stone-800 font-semibold"
            >
              Bỏ chọn
            </button>
          </div>
        </div>
      )}

      <div className="overflow-x-auto">
        <table className="w-full text-left text-xs">
          <thead>
            <tr className="border-b border-stone-200 text-stone-500 uppercase">
              <th className="py-3 pr-3 w-8">
                <input
                  type="checkbox"
                  checked={allOnPageSelected}
                  onChange={toggleSelectAllOnPage}
                  className="rounded border-stone-300 text-amber-800 focus:ring-amber-800"
                />
              </th>
              <th className="py-3 font-semibold">Mã đơn</th>
              <th className="py-3 font-semibold">Khách hàng & SĐT</th>
              <th className="py-3 font-semibold">Sản phẩm đặt</th>
              <th className="py-3 font-semibold">Tổng thanh toán</th>
              <th className="py-3 font-semibold">Cập nhật trạng thái</th>
              <th className="py-3 font-semibold text-right">Phiếu đơn</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-stone-100">
            {isLoading ? (
              <tr>
                <td colSpan={7} className="py-12 text-center text-stone-400">
                  Đang tải danh sách đơn hàng từ máy chủ...
                </td>
              </tr>
            ) : pagedOrders.length === 0 ? (
              <tr>
                <td colSpan={7} className="py-12 text-center text-stone-400">
                  Không có đơn hàng nào khớp bộ lọc hiện tại.
                </td>
              </tr>
            ) : (
              pagedOrders.map((ord) => (
                <tr key={ord.id} className="hover:bg-stone-50">
                  <td className="py-4 pr-3">
                    <input
                      type="checkbox"
                      checked={selectedCodes.includes(ord.orderCode)}
                      onChange={() => toggleSelectOne(ord.orderCode)}
                      className="rounded border-stone-300 text-amber-800 focus:ring-amber-800"
                    />
                  </td>
                  <td className="py-4 font-mono font-bold text-stone-900">{ord.orderCode}</td>
                  <td className="py-4">
                    <div className="font-bold text-stone-900">{ord.shippingAddress.recipientName}</div>
                    <div className="text-stone-500">{ord.shippingAddress.recipientPhone}</div>
                  </td>
                  <td className="py-4">
                    {ord.items.map((i) => (
                      <div key={i.id} className="text-stone-700">
                        • {i.productName} ({i.weightGrams}g - x{i.quantity})
                      </div>
                    ))}
                  </td>
                  <td className="py-4 font-bold text-amber-800">{formatVnd(ord.totalPayableVnd)}</td>
                  <td className="py-4">
                    <CustomDropdown
                      value={ord.status}
                      options={ADMIN_ORDER_STATUS_OPTIONS}
                      onChange={(val) => void handleUpdateSingleStatus(ord.orderCode, val)}
                      className="w-60"
                      buttonClassName="h-9 px-3.5 rounded-full text-xs font-semibold shadow-sm"
                    />
                  </td>
                  <td className="py-4 text-right">
                    <button
                      type="button"
                      onClick={() => onInspectOrder(ord)}
                      className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-stone-100 hover:bg-stone-200 text-stone-700 font-bold"
                    >
                      <Eye className="w-3.5 h-3.5" />
                      <span>Chi tiết</span>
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
  );
};
