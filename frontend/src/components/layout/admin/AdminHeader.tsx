import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  Bell,
  Boxes,
  ChevronDown,
  ChevronRight,
  ExternalLink,
  Flame,
  LogOut,
  RefreshCw,
  Search,
  Settings,
  ShieldCheck,
  ShoppingBag,
  Store,
  User,
  X,
} from 'lucide-react';
import { useRoastRush } from '../../../context/RoastRushContext';
import { OrderStatus } from '../../../types/domain.types';
import { adminApi } from '../../../features/admin/api/admin.api';
import { AdminTab } from './AdminSidebar';

interface AdminHeaderProps {
  activeTab: AdminTab;
  setActiveTab?: (tab: AdminTab) => void;
  searchKeyword: string;
  setSearchKeyword: (val: string) => void;
  isBackendConnected?: boolean;
  isSyncing?: boolean;
  onSyncData?: () => void;
}

const TAB_LABELS: Record<AdminTab, { group: string; title: string; searchPlaceholder: string }> = {
  OVERVIEW: {
    group: 'Tổng quan',
    title: 'Bảng điều khiển',
    searchPlaceholder: 'Tìm nhanh mã đơn, tên khách hàng...',
  },
  ORDERS: {
    group: 'Tổng quan',
    title: 'Quản lý đơn hàng',
    searchPlaceholder: 'Tìm mã đơn hàng, tên hoặc SĐT khách...',
  },
  PRODUCTS: {
    group: 'Kinh doanh',
    title: 'Sản phẩm & Kho hạt',
    searchPlaceholder: 'Tìm tên hạt đặc sản hoặc mã SKU...',
  },
  FLASH_SALE: {
    group: 'Kinh doanh',
    title: 'Flash Sale & Redis Hold',
    searchPlaceholder: 'Tìm sản phẩm Flash Sale hoặc mã SKU...',
  },
  VOUCHERS: {
    group: 'Kinh doanh',
    title: 'Mã giảm giá (Vouchers)',
    searchPlaceholder: 'Tìm mã giảm giá (VD: ROAST50K)...',
  },
  PAYMENTS: {
    group: 'Tài chính',
    title: 'Đối soát Thanh toán & Webhook',
    searchPlaceholder: 'Tìm mã đơn, TxnRef hoặc Idempotency-Key...',
  },
  CUSTOMERS: {
    group: 'Tài chính',
    title: 'Khách hàng thành viên',
    searchPlaceholder: 'Tìm tên hội viên, email, số điện thoại...',
  },
  REVIEWS: {
    group: 'Tài chính',
    title: 'Kiểm duyệt Đánh giá & Bản tin',
    searchPlaceholder: 'Tìm theo tên sản phẩm, tác giả hoặc email...',
  },
  AUDIT_LOGS: {
    group: 'Hệ thống',
    title: 'Nhật ký thao tác quản trị',
    searchPlaceholder: 'Tìm theo email admin, hành động, mã đối tượng...',
  },
  SETTINGS: {
    group: 'Hệ thống',
    title: 'Cài đặt hệ thống',
    searchPlaceholder: 'Tìm cấu hình hệ thống...',
  },
};

export const AdminHeader: React.FC<AdminHeaderProps> = ({
  activeTab,
  setActiveTab,
  searchKeyword,
  setSearchKeyword,
  isBackendConnected = false,
  isSyncing = false,
  onSyncData,
}) => {
  const { currentUser, setActivePage, logoutUser, products, orderHistory, campaign } =
    useRoastRush();
  const [profileMenuOpen, setProfileMenuOpen] = useState(false);
  const [alertsOpen, setAlertsOpen] = useState(false);
  const [outboxFailedCount, setOutboxFailedCount] = useState(0);
  const profileRef = useRef<HTMLDivElement>(null);
  const alertsRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const handleClickOutside = (e: MouseEvent) => {
      if (profileRef.current && !profileRef.current.contains(e.target as Node)) {
        setProfileMenuOpen(false);
      }
      if (alertsRef.current && !alertsRef.current.contains(e.target as Node)) {
        setAlertsOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  useEffect(() => {
    if (currentUser?.role !== 'ADMIN') return;
    let cancelled = false;
    adminApi
      .getOutboxEntriesApi('FAILED')
      .then((res) => {
        if (!cancelled && res.success && Array.isArray(res.data)) {
          setOutboxFailedCount(res.data.length);
        }
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, [currentUser?.role, isSyncing]);

  const operationalAlerts = useMemo(() => {
    const alerts: Array<{
      id: string;
      tab: AdminTab;
      title: string;
      detail: string;
      tone: 'rose' | 'amber';
      icon: React.ReactNode;
    }> = [];

    const outOfOrLowStock = products.filter((p) => {
      const totalStock = p.skus.reduce((sum, s) => sum + s.availableStock, 0);
      return p.active && totalStock <= 5;
    });
    if (outOfOrLowStock.length > 0) {
      alerts.push({
        id: 'low-stock',
        tab: 'PRODUCTS',
        title: `${outOfOrLowStock.length} sản phẩm tồn kho thấp (≤ 5 túi)`,
        detail: outOfOrLowStock
          .slice(0, 2)
          .map((p) => p.name)
          .join(', '),
        tone: 'amber',
        icon: <Boxes className="w-4 h-4 text-amber-700 shrink-0" />,
      });
    }

    const pendingProcessOrders = orderHistory.filter(
      (o) => o.status === OrderStatus.PAID
    );
    if (pendingProcessOrders.length > 0) {
      alerts.push({
        id: 'pending-orders',
        tab: 'ORDERS',
        title: `${pendingProcessOrders.length} đơn hàng đang chờ xử lý / xác nhận`,
        detail: 'Kiểm tra và chuyển sang Đang rang & Đóng gói',
        tone: 'amber',
        icon: <ShoppingBag className="w-4 h-4 text-amber-800 shrink-0" />,
      });
    }

    const lowFlashSale = campaign.items.filter((i) => i.remainingStock <= 3);
    if (lowFlashSale.length > 0) {
      alerts.push({
        id: 'low-flash',
        tab: 'FLASH_SALE',
        title: `${lowFlashSale.length} suất Flash Sale sắp cạn kho`,
        detail: lowFlashSale
          .slice(0, 2)
          .map((i) => `${i.productName} (${i.remainingStock})`)
          .join(', '),
        tone: 'amber',
        icon: <Flame className="w-4 h-4 text-red-600 shrink-0" />,
      });
    }

    if (outboxFailedCount > 0) {
      alerts.push({
        id: 'outbox-failed',
        tab: 'PAYMENTS',
        title: `${outboxFailedCount} bản ghi Settlement Outbox thất bại`,
        detail: 'Cần vào tab Thanh toán để bấm Thử gửi lại (Retry)',
        tone: 'rose',
        icon: <AlertTriangle className="w-4 h-4 text-rose-600 shrink-0" />,
      });
    }

    return alerts;
  }, [products, orderHistory, campaign.items, outboxFailedCount]);

  const currentMeta = TAB_LABELS[activeTab];
  const displayName = currentUser?.fullName || 'Quản Trị Viên';
  const displayEmail = currentUser?.email || 'admin@roastrush.vn';
  const initials = displayName
    .split(/\s+/)
    .filter(Boolean)
    .slice(-2)
    .map((w) => w[0]?.toUpperCase() || '')
    .join('') || 'AD';

  return (
    <div
      role="banner"
      aria-label="Admin Topbar"
      className="roastrush-admin-topbar h-16 w-full bg-white border-b border-stone-200 px-6 flex items-center justify-between gap-4 sticky top-0 z-30 shrink-0"
    >
      {/* 1. LEFT: Clean Breadcrumb Navigation */}
      <div className="flex items-center gap-2 min-w-0 shrink-0">
        <span className="text-xs font-medium text-stone-400 hidden sm:inline">
          {currentMeta.group}
        </span>
        <ChevronRight className="w-3.5 h-3.5 text-stone-300 hidden sm:inline shrink-0" />
        <span className="text-sm sm:text-base font-bold text-stone-900 tracking-tight truncate">
          {currentMeta.title}
        </span>
      </div>

      {/* 2. CENTER: Generous Tab-Aware Search Box */}
      <div className="flex-1 max-w-md mx-2 hidden md:block">
        <div className="relative">
          <Search className="w-4 h-4 text-stone-400 absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            type="text"
            value={searchKeyword}
            onChange={(e) => setSearchKeyword(e.target.value)}
            placeholder={currentMeta.searchPlaceholder}
            className="w-full h-9 pl-10 pr-8 rounded-xl bg-stone-100/80 border border-stone-200 hover:border-stone-300 focus:bg-white focus:border-amber-800 focus:ring-2 focus:ring-amber-800/10 text-xs text-stone-800 placeholder:text-stone-400 focus:outline-none transition"
          />
          {searchKeyword && (
            <button
              type="button"
              onClick={() => setSearchKeyword('')}
              className="absolute right-2.5 top-1/2 -translate-y-1/2 text-stone-400 hover:text-stone-700"
              title="Xóa tìm kiếm"
            >
              <X className="w-3.5 h-3.5" />
            </button>
          )}
        </div>
      </div>

      {/* 3. RIGHT: Unified API Sync Pill + Storefront + Notifications + Profile */}
      <div className="flex items-center gap-2.5 shrink-0">
        {/* Combined Interactive API Status & Sync Pill */}
        <button
          type="button"
          onClick={onSyncData}
          disabled={isSyncing}
          className={`hidden sm:inline-flex items-center gap-2 h-9 px-3 rounded-xl border text-xs font-bold transition shadow-sm shrink-0 ${
            isBackendConnected
              ? 'bg-emerald-50 hover:bg-emerald-100 border-emerald-200 text-emerald-700'
              : 'bg-rose-50 hover:bg-rose-100 border-rose-200 text-rose-700'
          }`}
          title="Nhấn để kiểm tra & đồng bộ dữ liệu từ Spring Boot Backend API"
        >
          <span
            className={`w-2 h-2 rounded-full ${
              isBackendConnected ? 'bg-emerald-500' : 'bg-rose-500 animate-pulse'
            }`}
          />
          <span>{isBackendConnected ? 'API Online' : 'Mất kết nối API'}</span>
          <span className="h-3 w-px bg-current opacity-20" />
          <RefreshCw className={`w-3.5 h-3.5 ${isSyncing ? 'animate-spin' : ''}`} />
          <span>{isSyncing ? 'Đang đồng bộ' : 'Đồng bộ'}</span>
        </button>

        {/* View Live Storefront Button */}
        <button
          type="button"
          onClick={() => setActivePage('HOME')}
          className="h-9 px-3 rounded-xl bg-white hover:bg-stone-50 text-stone-700 border border-stone-200 hover:border-stone-300 text-xs font-semibold inline-flex items-center gap-1.5 transition shadow-sm shrink-0"
          title="Mở trang cửa hàng bán lẻ"
        >
          <Store className="w-3.5 h-3.5 text-amber-800 shrink-0" />
          <span className="hidden sm:inline">Cửa hàng</span>
          <ExternalLink className="w-3 h-3 text-stone-400 hidden lg:inline shrink-0" />
        </button>

        {/* Operational Notification Bell */}
        <div ref={alertsRef} className="relative shrink-0">
          <button
            type="button"
            onClick={() => setAlertsOpen(!alertsOpen)}
            className="relative w-9 h-9 rounded-xl bg-white hover:bg-stone-50 text-stone-600 border border-stone-200 inline-flex items-center justify-center transition shadow-sm"
            title="Cảnh báo vận hành hệ thống"
          >
            <Bell className="w-4 h-4" />
            {operationalAlerts.length > 0 && (
              <span className="min-w-[16px] h-4 px-1 rounded-full bg-red-600 text-white text-[10px] font-extrabold flex items-center justify-center absolute -top-1 -right-1 ring-2 ring-white">
                {operationalAlerts.length}
              </span>
            )}
          </button>

          {alertsOpen && (
            <div className="absolute right-0 top-12 w-80 rounded-2xl bg-white border border-stone-200 shadow-xl py-2 z-50 text-xs">
              <div className="px-4 py-2 border-b border-stone-100 flex items-center justify-between">
                <span className="font-bold text-stone-900">Cảnh báo vận hành ({operationalAlerts.length})</span>
                <span className="text-[10px] text-stone-400">Dữ liệu thời gian thực</span>
              </div>

              {operationalAlerts.length === 0 ? (
                <div className="px-4 py-6 text-center text-stone-400">
                  Hệ thống đang ổn định, không có cảnh báo tồn kho hay lỗi đồng bộ.
                </div>
              ) : (
                <div className="divide-y divide-stone-100 max-h-72 overflow-y-auto">
                  {operationalAlerts.map((al) => (
                    <button
                      key={al.id}
                      type="button"
                      onClick={() => {
                        setAlertsOpen(false);
                        setActiveTab?.(al.tab);
                      }}
                      className="w-full px-4 py-3 text-left hover:bg-stone-50 flex items-start gap-3 transition"
                    >
                      <div className="mt-0.5">{al.icon}</div>
                      <div className="min-w-0 flex-1">
                        <div className="font-bold text-stone-900 leading-snug">{al.title}</div>
                        <div className="text-[11px] text-stone-500 mt-0.5 line-clamp-2">{al.detail}</div>
                      </div>
                    </button>
                  ))}
                </div>
              )}
            </div>
          )}
        </div>

        <div className="h-5 w-px bg-stone-200 hidden sm:block shrink-0" />

        {/* Unified Admin Profile Trigger & Dropdown */}
        <div ref={profileRef} className="relative shrink-0">
          <button
            type="button"
            onClick={() => setProfileMenuOpen(!profileMenuOpen)}
            className="h-10 flex items-center gap-2.5 pl-1.5 pr-2.5 rounded-xl hover:bg-stone-100 border border-transparent hover:border-stone-200 transition"
          >
            <div className="w-7 h-7 rounded-lg bg-amber-800 text-white font-bold text-xs flex items-center justify-center shadow-sm shrink-0">
              {initials}
            </div>
            <div className="text-left hidden sm:block">
              <div className="text-xs font-bold text-stone-900 leading-tight flex items-center gap-1 whitespace-nowrap">
                <span>{displayName}</span>
                <ShieldCheck className="w-3.5 h-3.5 text-amber-800 shrink-0" />
              </div>
              <div className="text-[10px] text-stone-500 leading-tight">Quản trị hệ thống</div>
            </div>
            <ChevronDown className="w-3.5 h-3.5 text-stone-400 hidden sm:block shrink-0" />
          </button>

          {/* Profile Dropdown Menu */}
          {profileMenuOpen && (
            <div className="absolute right-0 top-12 w-60 rounded-xl bg-white border border-stone-200 shadow-xl py-1.5 z-50 text-xs">
              <div className="px-4 py-2.5 border-b border-stone-100">
                <div className="font-bold text-stone-900">{displayName}</div>
                <div className="text-stone-500 truncate mt-0.5">{displayEmail}</div>
              </div>

              <div className="py-1">
                <button
                  type="button"
                  onClick={() => {
                    setProfileMenuOpen(false);
                    setActivePage('PROFILE');
                  }}
                  className="w-full px-4 py-2 text-left hover:bg-stone-50 flex items-center gap-2.5 text-stone-700 font-medium"
                >
                  <User className="w-4 h-4 text-stone-400 shrink-0" />
                  <span>Hồ sơ tài khoản</span>
                </button>

                {setActiveTab && (
                  <button
                    type="button"
                    onClick={() => {
                      setProfileMenuOpen(false);
                      setActiveTab('SETTINGS');
                    }}
                    className="w-full px-4 py-2 text-left hover:bg-stone-50 flex items-center gap-2.5 text-stone-700 font-medium"
                  >
                    <Settings className="w-4 h-4 text-stone-400 shrink-0" />
                    <span>Cài đặt hệ thống</span>
                  </button>
                )}

                <button
                  type="button"
                  onClick={() => {
                    setProfileMenuOpen(false);
                    setActivePage('HOME');
                  }}
                  className="w-full px-4 py-2 text-left hover:bg-stone-50 flex items-center gap-2.5 text-stone-700 font-medium"
                >
                  <Store className="w-4 h-4 text-stone-400 shrink-0" />
                  <span>Về trang Cửa hàng</span>
                </button>
              </div>

              <div className="border-t border-stone-100 pt-1 mt-1">
                <button
                  type="button"
                  onClick={() => {
                    setProfileMenuOpen(false);
                    logoutUser();
                  }}
                  className="w-full px-4 py-2 text-left hover:bg-rose-50 flex items-center gap-2.5 text-rose-600 font-bold transition"
                >
                  <LogOut className="w-4 h-4 shrink-0" />
                  <span>Đăng xuất</span>
                </button>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
