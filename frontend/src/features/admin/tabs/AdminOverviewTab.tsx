import React, { useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  ArrowUpRight,
  BarChart3,
  DollarSign,
  Eye,
  Flame,
  Globe2,
  Package,
  TrendingUp,
} from 'lucide-react';
import { useRoastRush } from '../../../context/RoastRushContext';
import { formatVnd } from '../../../utils/format';
import { Order, OrderStatus } from '../../../types/domain.types';
import { AdminTab } from '../../../components/layout/admin/AdminSidebar';
import { adminApi, AdminAnalyticsOverview, AnalyticsRange } from '../api/admin.api';

interface AdminOverviewTabProps {
  setActiveTab: (tab: AdminTab) => void;
  filteredOrders: Order[];
  onInspectOrder: (order: Order) => void;
}

export const AdminOverviewTab: React.FC<AdminOverviewTabProps> = ({
  setActiveTab,
  filteredOrders,
  onInspectOrder,
}) => {
  const { campaign, products, orderHistory } = useRoastRush();
  const [range, setRange] = useState<AnalyticsRange>('7D');
  const [liveAnalytics, setLiveAnalytics] = useState<AdminAnalyticsOverview | null>(null);
  const [analyticsLoading, setAnalyticsLoading] = useState(false);

  useEffect(() => {
    let cancelled = false;
    setAnalyticsLoading(true);
    adminApi
      .getAnalyticsOverview(range)
      .then((res) => {
        if (!cancelled && res.success && res.data) {
          setLiveAnalytics(res.data);
        } else if (!cancelled) {
          setLiveAnalytics(null);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setLiveAnalytics(null);
        }
      })
      .finally(() => {
        if (!cancelled) {
          setAnalyticsLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [range, orderHistory.length]);

  const chartData = useMemo(() => {
    const rangePrefix =
      range === 'TODAY' ? 'Hôm nay' : range === '30D' ? '30 ngày qua' : '7 ngày qua';
    if (liveAnalytics?.dailyRevenue && liveAnalytics.dailyRevenue.length > 0) {
      return {
        totalLabel: `${rangePrefix}: ${formatVnd(liveAnalytics.totalRevenueVnd)}`,
        bars: liveAnalytics.dailyRevenue.map((pt) => ({
          day: pt.label,
          amount: pt.amountVnd,
          percent: Math.max(4, pt.percent),
        })),
      };
    }
    return {
      totalLabel: analyticsLoading
        ? `${rangePrefix}: Đang tải dữ liệu...`
        : `${rangePrefix}: ${formatVnd(liveAnalytics?.totalRevenueVnd ?? 0)}`,
      bars: [] as Array<{ day: string; amount: number; percent: number }>,
    };
  }, [liveAnalytics, range, analyticsLoading]);

  const originRows = useMemo(() => {
    const barColors = ['bg-amber-800', 'bg-amber-600', 'bg-orange-500', 'bg-stone-600'];
    if (liveAnalytics?.originBreakdown && liveAnalytics.originBreakdown.length > 0) {
      return liveAnalytics.originBreakdown.map((row, idx) => ({
        origin: row.origin,
        share: row.revenueSharePercent,
        amountVnd: row.totalVnd,
        barColor: barColors[idx % barColors.length],
      }));
    }
    return [];
  }, [liveAnalytics]);

  const totalRevenue = useMemo(
    () =>
      orderHistory
        .filter(
          (o) =>
            o.status === OrderStatus.PAID ||
            o.status === OrderStatus.ROASTING_PACKING ||
            o.status === OrderStatus.SHIPPING ||
            o.status === OrderStatus.DELIVERED
        )
        .reduce((sum, o) => sum + o.totalPayableVnd, 0),
    [orderHistory]
  );

  const totalFlashSaleRemaining = useMemo(
    () => campaign.items.reduce((sum, item) => sum + Math.max(0, item.remainingStock), 0),
    [campaign]
  );

  const totalCatalogStock = useMemo(
    () =>
      products.reduce(
        (sum, p) => sum + p.skus.reduce((sSum, s) => sSum + Math.max(0, s.availableStock), 0),
        0
      ),
    [products]
  );

  const lowStockProducts = useMemo(
    () => products.filter((p) => (p.skus[0]?.availableStock ?? 0) < 30),
    [products]
  );

  return (
    <div className="space-y-6">
      {/* KPI Summary Cards (Scoped to Overview Tab) */}
      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-5">
        <div className="bg-white border border-stone-200 rounded-2xl p-5 shadow-sm hover:border-stone-300 transition-all">
          <div className="flex items-center justify-between mb-3">
            <span className="text-[11px] font-bold uppercase tracking-wider text-stone-500">
              Tổng doanh thu
            </span>
            <div className="w-8 h-8 rounded-lg bg-emerald-50 text-emerald-600 flex items-center justify-center">
              <DollarSign className="w-4 h-4" />
            </div>
          </div>
          <div className="text-2xl font-extrabold text-stone-900">{formatVnd(totalRevenue)}</div>
          <div className="flex items-center gap-1.5 text-xs text-emerald-600 font-semibold mt-1.5">
            <TrendingUp className="w-3.5 h-3.5" />
            <span>
              {liveAnalytics
                ? `Thống kê kỳ hiện tại: ${formatVnd(liveAnalytics.totalRevenueVnd)}`
                : 'Tính từ các đơn hợp lệ trong hệ thống'}
            </span>
          </div>
        </div>

        <button
          type="button"
          onClick={() => setActiveTab('ORDERS')}
          className="text-left bg-white border border-stone-200 rounded-2xl p-5 shadow-sm hover:border-amber-300 transition-all"
        >
          <div className="flex items-center justify-between mb-3">
            <span className="text-[11px] font-bold uppercase tracking-wider text-stone-500">
              Đơn hàng đã nhận
            </span>
            <div className="w-8 h-8 rounded-lg bg-amber-50 text-amber-700 flex items-center justify-center">
              <Package className="w-4 h-4" />
            </div>
          </div>
          <div className="text-2xl font-extrabold text-stone-900">{orderHistory.length} đơn</div>
          <p className="text-xs text-stone-500 mt-1.5">
            {
              orderHistory.filter(
                (o) =>
                  o.status === OrderStatus.PAID ||
                  o.status === OrderStatus.ROASTING_PACKING ||
                  o.status === OrderStatus.SHIPPING ||
                  o.status === OrderStatus.DELIVERED
              ).length
            }{' '}
            đơn đã thanh toán
          </p>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab('FLASH_SALE')}
          className="text-left bg-white border border-stone-200 rounded-2xl p-5 shadow-sm hover:border-rose-300 transition-all"
        >
          <div className="flex items-center justify-between mb-3">
            <span className="text-[11px] font-bold uppercase tracking-wider text-stone-500">
              Suất Flash Sale còn lại
            </span>
            <div className="w-8 h-8 rounded-lg bg-rose-50 text-rose-600 flex items-center justify-center">
              <Flame className="w-4 h-4" />
            </div>
          </div>
          <div className="text-2xl font-extrabold text-rose-600">
            {totalFlashSaleRemaining} túi
          </div>
          <p className="text-xs text-stone-500 mt-1.5">Đang mở bán trên Redis Cluster</p>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab('PRODUCTS')}
          className="text-left bg-white border border-stone-200 rounded-2xl p-5 shadow-sm hover:border-blue-300 transition-all"
        >
          <div className="flex items-center justify-between mb-3">
            <span className="text-[11px] font-bold uppercase tracking-wider text-stone-500">
              Tồn kho hạt đặc sản
            </span>
            <div className="w-8 h-8 rounded-lg bg-blue-50 text-blue-600 flex items-center justify-center">
              <BarChart3 className="w-4 h-4" />
            </div>
          </div>
          <div className="text-2xl font-extrabold text-stone-900">{totalCatalogStock} túi</div>
          <p className="text-xs text-stone-500 mt-1.5">
            {products.length} dòng Micro-lot SCA 85+
          </p>
        </button>
      </div>

      {/* Row 1: Visual Revenue Chart + Origin Breakdown */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-7 bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-base font-bold text-stone-900">Biểu đồ Doanh thu Bán hàng</h2>
              <p className="text-xs text-stone-500">{chartData.totalLabel}</p>
            </div>

            {/* Time Range Filter Pills */}
            <div className="flex items-center gap-1 bg-stone-100 p-1 rounded-xl">
              {[
                { id: 'TODAY' as AnalyticsRange, label: 'Hôm nay' },
                { id: '7D' as AnalyticsRange, label: '7 ngày qua' },
                { id: '30D' as AnalyticsRange, label: '30 ngày qua' },
              ].map((opt) => (
                <button
                  type="button"
                  key={opt.id}
                  onClick={() => setRange(opt.id)}
                  className={`px-3 py-1 rounded-lg text-xs font-bold transition ${
                    range === opt.id
                      ? 'bg-white text-amber-900 shadow-sm'
                      : 'text-stone-500 hover:text-stone-800'
                  }`}
                >
                  {opt.label}
                </button>
              ))}
            </div>
          </div>

          <div className="h-48 flex items-end justify-between gap-3 pt-6 px-2 border-b border-stone-100 pb-2">
            {chartData.bars.length === 0 ? (
              <div className="w-full h-full flex items-center justify-center text-xs text-stone-400">
                {analyticsLoading
                  ? 'Đang tải biểu đồ doanh thu từ Backend...'
                  : 'Chưa có dữ liệu doanh thu thực tế trong khoảng thời gian này.'}
              </div>
            ) : (
              chartData.bars.map((bar) => (
                <div key={bar.day} className="flex-1 flex flex-col items-center gap-2 group">
                  <div className="text-[10px] font-bold text-stone-600 opacity-0 group-hover:opacity-100 transition whitespace-nowrap">
                    {(bar.amount / 1000000).toFixed(1)}M
                  </div>
                  <div className="w-full max-w-[44px] bg-stone-100 rounded-t-lg h-32 flex items-end overflow-hidden">
                    <div
                      className="w-full bg-gradient-to-t from-amber-800 to-amber-600 rounded-t-lg transition-all duration-500"
                      style={{ height: `${bar.percent}%` }}
                    />
                  </div>
                  <span className="text-xs font-bold text-stone-600">{bar.day}</span>
                </div>
              ))
            )}
          </div>
        </div>

        {/* Origin Breakdown */}
        <div className="lg:col-span-5 bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-4">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Globe2 className="w-4 h-4 text-amber-800" />
              <h2 className="text-base font-bold text-stone-900">Tỷ trọng theo Vùng trồng</h2>
            </div>
            <button
              type="button"
              onClick={() => setActiveTab('PRODUCTS')}
              className="text-xs font-bold text-amber-800 hover:underline"
            >
              Xem kho hạt
            </button>
          </div>

          <div className="space-y-3.5 pt-1">
            {originRows.length === 0 ? (
              <div className="py-10 text-center text-xs text-stone-400">
                Chưa có số liệu bán hàng theo vùng trồng.
              </div>
            ) : (
              originRows.map((row) => (
                <div key={row.origin} className="space-y-1.5">
                  <div className="flex items-center justify-between text-xs">
                    <span className="font-semibold text-stone-800 truncate pr-2">{row.origin}</span>
                    <span className="font-bold text-stone-900 shrink-0">
                      {row.share}% ({formatVnd(row.amountVnd)})
                    </span>
                  </div>
                  <div className="w-full h-2 rounded-full bg-stone-100 overflow-hidden">
                    <div
                      className={`h-full rounded-full ${row.barColor}`}
                      style={{ width: `${row.share}%` }}
                    />
                  </div>
                </div>
              ))
            )}
          </div>
        </div>
      </div>

      {/* Row 2: Flash Sale Monitor + Low Stock Alerts */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-7 bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-bold text-stone-900">Tiến độ Flash Sale trên Redis</h2>
            <button
              type="button"
              onClick={() => setActiveTab('FLASH_SALE')}
              className="text-xs font-bold text-amber-800 hover:underline"
            >
              Điều phối Redis →
            </button>
          </div>

          <div className="space-y-3">
            {campaign.items.map((item) => {
              const sold = item.totalAllocatedStock - item.remainingStock;
              const percent = Math.round((sold / item.totalAllocatedStock) * 100);
              return (
                <div
                  key={item.id}
                  className="p-3.5 rounded-xl bg-stone-50 border border-stone-200 space-y-2"
                >
                  <div className="flex items-center justify-between text-xs font-bold text-stone-900">
                    <span className="line-clamp-1">{item.productName}</span>
                    <span className="text-red-600 shrink-0">
                      Còn {item.remainingStock}/{item.totalAllocatedStock} suất
                    </span>
                  </div>
                  <div className="w-full h-2 rounded-full bg-stone-200 overflow-hidden">
                    <div
                      className="h-full bg-gradient-to-r from-red-600 to-amber-600 rounded-full"
                      style={{ width: `${percent}%` }}
                    />
                  </div>
                </div>
              );
            })}
          </div>
        </div>

        {/* Low Stock Alert Card */}
        <div className="lg:col-span-5 bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-4">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <AlertTriangle className="w-4 h-4 text-amber-600" />
              <h2 className="text-base font-bold text-stone-900">Cảnh báo Tồn kho Mẻ rang</h2>
            </div>
            <span className="px-2 py-0.5 rounded-full bg-amber-50 text-amber-800 text-[11px] font-bold">
              {lowStockProducts.length} SKU cần chú ý
            </span>
          </div>

          <div className="space-y-2.5">
            {lowStockProducts.length === 0 ? (
              <div className="text-xs text-stone-400 py-6 text-center">
                Toàn bộ dòng hạt trong kho đang ở mức an toàn.
              </div>
            ) : (
              lowStockProducts.map((p) => {
                const sku = p.skus[0];
                const isCritical = sku.availableStock < 10;
                return (
                  <div
                    key={p.id}
                    className="p-3 rounded-xl bg-stone-50 border border-stone-200 flex items-center justify-between gap-3 text-xs"
                  >
                    <div className="min-w-0">
                      <div className="font-bold text-stone-900 truncate">{p.name}</div>
                      <div className="font-mono text-[11px] text-stone-500">{sku.skuCode}</div>
                    </div>
                    <span
                      className={`px-2.5 py-1 rounded-full font-bold shrink-0 ${
                        isCritical
                          ? 'bg-rose-50 text-rose-700 border border-rose-200'
                          : 'bg-amber-50 text-amber-800 border border-amber-200'
                      }`}
                    >
                      Còn {sku.availableStock} túi
                    </span>
                  </div>
                );
              })
            )}
          </div>
        </div>
      </div>

      {/* Row 3: Recent Orders Table */}
      <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-4">
        <div className="flex items-center justify-between">
          <h2 className="text-base font-bold text-stone-900">Đơn hàng mới nhất</h2>
          <button
            type="button"
            onClick={() => setActiveTab('ORDERS')}
            className="text-xs font-bold text-amber-800 hover:underline flex items-center gap-1"
          >
            <span>Quản lý tất cả đơn hàng</span>
            <ArrowUpRight className="w-3.5 h-3.5" />
          </button>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-stone-200 text-stone-500 uppercase">
                <th className="py-3 font-semibold">Mã đơn</th>
                <th className="py-3 font-semibold">Khách hàng</th>
                <th className="py-3 font-semibold">Tổng tiền</th>
                <th className="py-3 font-semibold">Trạng thái</th>
                <th className="py-3 font-semibold text-right">Chi tiết</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-stone-100">
              {filteredOrders.length === 0 ? (
                <tr>
                  <td colSpan={5} className="py-8 text-center text-stone-400">
                    Chưa có đơn hàng nào trong hệ thống.
                  </td>
                </tr>
              ) : (
                filteredOrders.slice(0, 5).map((ord) => {
                  const isNegative =
                    ord.status === OrderStatus.CANCELLED ||
                    ord.status === OrderStatus.EXPIRED ||
                    ord.status === OrderStatus.REFUNDED;
                  const isPending = ord.status === OrderStatus.PENDING_PAYMENT;
                  return (
                    <tr key={ord.id} className="hover:bg-stone-50">
                      <td className="py-3.5 font-mono font-bold text-stone-900">{ord.orderCode}</td>
                      <td className="py-3.5 text-stone-700">{ord.shippingAddress.recipientName}</td>
                      <td className="py-3.5 font-bold text-stone-900">{formatVnd(ord.totalPayableVnd)}</td>
                      <td className="py-3.5">
                        <span
                          className={`px-2.5 py-1 rounded-full border font-bold text-[11px] ${
                            isNegative
                              ? 'bg-rose-50 text-rose-700 border-rose-200'
                              : isPending
                              ? 'bg-amber-50 text-amber-800 border-amber-200'
                              : 'bg-emerald-50 text-emerald-700 border-emerald-200'
                          }`}
                        >
                          {ord.status}
                        </span>
                      </td>
                      <td className="py-3.5 text-right">
                        <button
                          type="button"
                          onClick={() => onInspectOrder(ord)}
                          className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-stone-100 hover:bg-stone-200 text-stone-700 font-semibold"
                        >
                          <Eye className="w-3.5 h-3.5" />
                          <span>Xem</span>
                        </button>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};

