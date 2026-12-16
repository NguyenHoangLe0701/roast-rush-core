import React, { useEffect, useMemo, useState } from 'react';
import { X } from 'lucide-react';
import { useRoastRush } from '../../context/RoastRushContext';
import { formatVnd } from '../../data/mockData';
import { Order, OrderStatus } from '../../types/domain.types';
import { AdminLayout } from '../../components/layout/admin/AdminLayout';
import { checkBackendHealth } from './api/admin.api';
import { AdminOverviewTab } from './tabs/AdminOverviewTab';
import { AdminOrdersTab } from './tabs/AdminOrdersTab';
import { AdminProductsTab } from './tabs/AdminProductsTab';
import { AdminFlashSaleTab } from './tabs/AdminFlashSaleTab';
import { AdminPaymentsTab } from './tabs/AdminPaymentsTab';
import { AdminVouchersTab } from './tabs/AdminVouchersTab';
import { AdminCustomersTab } from './tabs/AdminCustomersTab';
import { AdminSettingsTab } from './tabs/AdminSettingsTab';

export const AdminDashboardPage: React.FC = () => {
  const {
    currentUser,
    adminActiveTab,
    setAdminActiveTab,
    products,
    campaign,
    orderHistory,
    refreshCustomersFromBackend,
  } = useRoastRush();

  const [searchKeyword, setSearchKeyword] = useState<string>('');
  const [orderStatusFilter, setOrderStatusFilter] = useState<'ALL' | OrderStatus>('ALL');
  const [selectedOrderModal, setSelectedOrderModal] = useState<Order | null>(null);

  // API Readiness & Sync State
  const [isBackendConnected, setIsBackendConnected] = useState<boolean>(false);
  const [isSyncing, setIsSyncing] = useState<boolean>(false);

  const handleSyncData = async () => {
    if (currentUser?.role !== 'ADMIN') return;
    setIsSyncing(true);
    const healthy = await checkBackendHealth();
    setIsBackendConnected(healthy);
    if (healthy) {
      await refreshCustomersFromBackend();
    }
    setTimeout(() => {
      setIsSyncing(false);
    }, 450);
  };

  useEffect(() => {
    if (currentUser?.role === 'ADMIN') {
      void handleSyncData();
    }
  }, [currentUser?.role]);

  // CSV Export Helper
  const handleExportOrdersCsv = () => {
    const header = [
      'Ma_Don',
      'Khach_Hang',
      'So_Dien_Thoai',
      'Tong_Tien_VND',
      'Trang_Thai',
      'Ngay_Tao',
    ];
    const rows = orderHistory.map((o) => [
      o.orderCode,
      `"${o.shippingAddress.recipientName}"`,
      o.shippingAddress.recipientPhone,
      o.totalPayableVnd,
      o.status,
      o.createdAt,
    ]);
    const csvContent =
      'data:text/csv;charset=utf-8,\uFEFF' +
      [header.join(','), ...rows.map((r) => r.join(','))].join('\n');
    const encodedUri = encodeURI(csvContent);
    const link = document.createElement('a');
    link.setAttribute('href', encodedUri);
    link.setAttribute('download', `roastrush-orders-${new Date().toISOString().slice(0, 10)}.csv`);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
  };

  const filteredOrders = useMemo(
    () =>
      orderHistory.filter((o) => {
        const q = searchKeyword.toLowerCase();
        const matchQuery =
          o.orderCode.toLowerCase().includes(q) ||
          o.shippingAddress.recipientName.toLowerCase().includes(q) ||
          o.shippingAddress.recipientPhone.includes(searchKeyword);

        const matchStatus = orderStatusFilter === 'ALL' || o.status === orderStatusFilter;
        return matchQuery && matchStatus;
      }),
    [orderHistory, searchKeyword, orderStatusFilter]
  );

  const filteredProducts = useMemo(
    () =>
      products.filter(
        (p) =>
          p.name.toLowerCase().includes(searchKeyword.toLowerCase()) ||
          p.skus[0]?.skuCode.toLowerCase().includes(searchKeyword.toLowerCase())
      ),
    [products, searchKeyword]
  );

  const filteredFlashSaleItems = useMemo(
    () =>
      campaign.items.filter(
        (item) =>
          item.productName.toLowerCase().includes(searchKeyword.toLowerCase()) ||
          item.skuCode.toLowerCase().includes(searchKeyword.toLowerCase())
      ),
    [campaign.items, searchKeyword]
  );

  return (
    <AdminLayout
      activeTab={adminActiveTab}
      setActiveTab={setAdminActiveTab}
      searchKeyword={searchKeyword}
      setSearchKeyword={setSearchKeyword}
      isBackendConnected={isBackendConnected}
      isSyncing={isSyncing}
      onSyncData={handleSyncData}
    >
      {/* =====================================================================
          DYNAMIC MODULAR TABS
      ===================================================================== */}
      {adminActiveTab === 'OVERVIEW' && (
        <AdminOverviewTab
          setActiveTab={setAdminActiveTab}
          filteredOrders={filteredOrders}
          onInspectOrder={setSelectedOrderModal}
        />
      )}

      {adminActiveTab === 'ORDERS' && (
        <AdminOrdersTab
          filteredOrders={filteredOrders}
          orderStatusFilter={orderStatusFilter}
          setOrderStatusFilter={setOrderStatusFilter}
          onExportCsv={handleExportOrdersCsv}
          onInspectOrder={setSelectedOrderModal}
        />
      )}

      {adminActiveTab === 'PRODUCTS' && (
        <AdminProductsTab filteredProducts={filteredProducts} />
      )}

      {adminActiveTab === 'FLASH_SALE' && (
        <AdminFlashSaleTab filteredFlashSaleItems={filteredFlashSaleItems} />
      )}

      {adminActiveTab === 'PAYMENTS' && (
        <AdminPaymentsTab searchKeyword={searchKeyword} />
      )}

      {adminActiveTab === 'VOUCHERS' && <AdminVouchersTab />}

      {adminActiveTab === 'CUSTOMERS' && (
        <AdminCustomersTab
          searchKeyword={searchKeyword}
          onInspectOrder={setSelectedOrderModal}
        />
      )}

      {adminActiveTab === 'SETTINGS' && <AdminSettingsTab />}

      {/* =====================================================================
          ORDER DETAIL MODAL FOR ADMIN
      ===================================================================== */}
      {selectedOrderModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
          <div
            onClick={() => setSelectedOrderModal(null)}
            className="fixed inset-0 bg-stone-900/50 backdrop-blur-sm"
          />
          <div className="relative z-10 w-full max-w-lg rounded-2xl bg-white border border-stone-200 shadow-2xl p-6 space-y-4 text-xs">
            <div className="flex items-center justify-between border-b border-stone-100 pb-3">
              <div>
                <h3 className="text-base font-black text-stone-900">
                  Chi tiết đơn hàng #{selectedOrderModal.orderCode}
                </h3>
                <span className="text-stone-400">
                  Ngày tạo: {new Date(selectedOrderModal.createdAt).toLocaleString('vi-VN')}
                </span>
              </div>
              <button
                type="button"
                onClick={() => setSelectedOrderModal(null)}
                className="p-1 rounded-lg text-stone-400 hover:text-stone-700"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="p-3.5 rounded-xl bg-stone-50 border border-stone-200 space-y-1">
              <div className="font-bold text-stone-900">
                Người nhận: {selectedOrderModal.shippingAddress.recipientName} (
                {selectedOrderModal.shippingAddress.recipientPhone})
              </div>
              <div className="text-stone-600">
                Địa chỉ: {selectedOrderModal.shippingAddress.streetAddress}
              </div>
              {selectedOrderModal.shippingAddress.deliveryNote && (
                <div className="text-amber-800 font-semibold">
                  Ghi chú: {selectedOrderModal.shippingAddress.deliveryNote}
                </div>
              )}
            </div>

            <div className="divide-y divide-stone-100">
              {selectedOrderModal.items.map((item) => (
                <div key={item.id} className="py-2.5 flex justify-between">
                  <div>
                    <div className="font-bold text-stone-900">{item.productName}</div>
                    <div className="text-stone-500">
                      Túi {item.weightGrams}g • Cỡ xay: {item.grindOption} • SL: x{item.quantity}
                    </div>
                  </div>
                  <div className="font-bold text-stone-900">{formatVnd(item.subtotalVnd)}</div>
                </div>
              ))}
            </div>

            <div className="border-t border-stone-200 pt-3 flex items-center justify-between text-sm font-black text-stone-900">
              <span>Tổng thanh toán:</span>
              <span className="text-amber-800">{formatVnd(selectedOrderModal.totalPayableVnd)}</span>
            </div>
          </div>
        </div>
      )}
    </AdminLayout>
  );
};
