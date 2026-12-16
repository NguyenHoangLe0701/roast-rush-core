import React, { useEffect, useMemo, useState } from 'react';
import {
  Award,
  CheckCircle2,
  Crown,
  Download,
  Eye,
  Lock,
  Mail,
  MapPin,
  Phone,
  Plus,
  ShieldCheck,
  ShoppingBag,
  Unlock,
  Users,
  Wallet,
  X,
} from 'lucide-react';
import { CustomerMember, useRoastRush } from '../../../context/RoastRushContext';
import { formatVnd } from '../../../data/mockData';
import { Order } from '../../../types/domain.types';
import { PaginationBar } from '../../../components/common/PaginationBar';
import { CustomDropdown } from '../../../components/common/CustomDropdown';
import { useDebounce } from '../../../hooks/useDebounce';
import { adminApi } from '../api/admin.api';

interface AdminCustomersTabProps {
  searchKeyword: string;
  onInspectOrder: (order: Order) => void;
}

type TierFilter = 'ALL' | CustomerMember['tier'];
type StatusFilter = 'ALL' | CustomerMember['status'];
type CustomerSortBy = 'SPENT_DESC' | 'ORDERS_DESC' | 'JOINED_DESC';

const TIER_OPTIONS: Array<{ value: CustomerMember['tier']; label: string }> = [
  { value: 'ROASTER_VIP', label: 'Roaster VIP' },
  { value: 'GOLD', label: 'Gold' },
  { value: 'MEMBER', label: 'Member' },
];

const SORT_OPTIONS: Array<{ value: CustomerSortBy; label: string }> = [
  { value: 'SPENT_DESC', label: 'Tổng chi tiêu cao nhất' },
  { value: 'ORDERS_DESC', label: 'Số đơn nhiều nhất' },
  { value: 'JOINED_DESC', label: 'Mới tham gia' },
];

const getTierBadgeStyle = (tier: CustomerMember['tier']) => {
  switch (tier) {
    case 'ROASTER_VIP':
      return 'bg-amber-50 text-amber-800 border-amber-200';
    case 'GOLD':
      return 'bg-yellow-50 text-yellow-800 border-yellow-200';
    default:
      return 'bg-stone-100 text-stone-700 border-stone-200';
  }
};

const getTierLabel = (tier: CustomerMember['tier']) => {
  switch (tier) {
    case 'ROASTER_VIP':
      return 'ROASTER_VIP';
    case 'GOLD':
      return 'GOLD';
    default:
      return 'MEMBER';
  }
};

export const AdminCustomersTab: React.FC<AdminCustomersTabProps> = ({
  searchKeyword,
  onInspectOrder,
}) => {
  const {
    customers,
    orderHistory,
    createCustomerMember,
    updateCustomerTierAndStatus,
  } = useRoastRush();

  const [tierFilter, setTierFilter] = useState<TierFilter>('ALL');
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL');
  const [sortBy, setSortBy] = useState<CustomerSortBy>('SPENT_DESC');
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(5);
  const [pagedCustomers, setPagedCustomers] = useState<CustomerMember[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [isLoadingPage, setIsLoadingPage] = useState(false);
  const [reloadTick, setReloadTick] = useState(0);
  const debouncedKeyword = useDebounce(searchKeyword, 300);

  const [showAddForm, setShowAddForm] = useState(false);
  const [newName, setNewName] = useState('');
  const [newEmail, setNewEmail] = useState('');
  const [newPhone, setNewPhone] = useState('');
  const [newAddress, setNewAddress] = useState('');
  const [newTier, setNewTier] = useState<CustomerMember['tier']>('MEMBER');
  const [formFeedback, setFormFeedback] = useState<string | null>(null);

  const [selectedCustomer, setSelectedCustomer] = useState<CustomerMember | null>(null);

  // Sync modal snapshot if customer data changes (tier/status/orders)
  const activeModalCustomer = useMemo(() => {
    if (!selectedCustomer) return null;
    return (
      pagedCustomers.find((c) => c.id === selectedCustomer.id) ??
      customers.find((c) => c.id === selectedCustomer.id) ??
      selectedCustomer
    );
  }, [customers, pagedCustomers, selectedCustomer]);

  // Customer-specific KPIs
  const customerKpis = useMemo(() => {
    const totalCount = customers.length || totalElements;
    const vipCount = customers.filter((c) => c.tier === 'ROASTER_VIP').length;
    const goldCount = customers.filter((c) => c.tier === 'GOLD').length;
    const activeCount = customers.filter((c) => c.status === 'ACTIVE').length;
    const totalAccumulatedSpend = customers.reduce((sum, c) => sum + c.totalSpent, 0);
    return {
      totalCount,
      vipCount,
      goldCount,
      activeCount,
      totalAccumulatedSpend,
    };
  }, [customers, totalElements]);

  // Auto reset to page 0 when filters change
  useEffect(() => {
    setPage(0);
  }, [debouncedKeyword, tierFilter, statusFilter, sortBy, pageSize]);

  useEffect(() => {
    let cancelled = false;
    setIsLoadingPage(true);
    adminApi
      .getCustomersPage({
        page,
        size: pageSize,
        keyword: debouncedKeyword,
        tier: tierFilter,
        status: statusFilter,
        sort: sortBy,
      })
      .then((res) => {
        if (!cancelled && res.success && res.data) {
          setPagedCustomers(res.data.content);
          setTotalElements(res.data.totalElements);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setPagedCustomers([]);
          setTotalElements(0);
        }
      })
      .finally(() => {
        if (!cancelled) setIsLoadingPage(false);
      });
    return () => {
      cancelled = true;
    };
  }, [page, pageSize, debouncedKeyword, tierFilter, statusFilter, sortBy, reloadTick]);

  const customerOrders = useMemo(() => {
    if (!activeModalCustomer) return [];
    const nameLower = activeModalCustomer.name.trim().toLowerCase();
    const phoneTrim = activeModalCustomer.phone.trim();
    return orderHistory.filter((o) => {
      const samePhone = phoneTrim && o.shippingAddress.recipientPhone.trim() === phoneTrim;
      const sameName =
        nameLower && o.shippingAddress.recipientName.trim().toLowerCase() === nameLower;
      return Boolean(samePhone || sameName);
    });
  }, [activeModalCustomer, orderHistory]);

  const handleCreateCustomer = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newName.trim() || !newEmail.trim() || !newPhone.trim()) {
      setFormFeedback('Vui lòng nhập đầy đủ Họ tên, Email và Số điện thoại.');
      return;
    }
    await createCustomerMember({
      name: newName.trim(),
      email: newEmail.trim(),
      phone: newPhone.trim(),
      address: newAddress.trim() || 'Chưa cập nhật địa chỉ giao hàng',
      tier: newTier,
    });
    setNewName('');
    setNewEmail('');
    setNewPhone('');
    setNewAddress('');
    setNewTier('MEMBER');
    setFormFeedback('Đã thêm hội viên mới vào danh sách và đồng bộ hệ thống.');
    setPage(0);
    setReloadTick((t) => t + 1);
    setTimeout(() => setFormFeedback(null), 4000);
  };

  const handleExportCsv = () => {
    const headers = [
      'ID',
      'Họ và tên',
      'Email',
      'Số điện thoại',
      'Địa chỉ',
      'Hạng thẻ',
      'Trạng thái',
      'Số đơn đã mua',
      'Tổng chi tiêu (VNĐ)',
      'Ngày tham gia',
    ];
    const escapeCell = (val: string | number) => `"${String(val).replace(/"/g, '""')}"`;
    const rows = pagedCustomers.map((c) =>
      [
        c.id,
        c.name,
        c.email,
        c.phone,
        c.address,
        c.tier,
        c.status,
        c.ordersCount,
        c.totalSpent,
        new Date(c.joinedAt).toLocaleDateString('vi-VN'),
      ]
        .map(escapeCell)
        .join(',')
    );
    const csvContent = '\uFEFF' + [headers.map(escapeCell).join(','), ...rows].join('\n');
    const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `roastrush-customers-${new Date().toISOString().slice(0, 10)}.csv`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-6">
      {/* =====================================================================
          CUSTOMER CRM KPI CARDS (Scoped specifically to Customers tab)
      ===================================================================== */}
      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-5">
        <div className="bg-white border border-stone-200 rounded-2xl p-5 shadow-sm hover:border-stone-300 transition-all">
          <div className="flex items-center justify-between mb-3">
            <span className="text-[11px] font-bold uppercase tracking-wider text-stone-500">
              Tổng số Hội viên
            </span>
            <div className="w-8 h-8 rounded-lg bg-stone-100 text-stone-700 flex items-center justify-center">
              <Users className="w-4 h-4" />
            </div>
          </div>
          <div className="text-2xl font-extrabold text-stone-900">
            {customerKpis.totalCount} hội viên
          </div>
          <p className="text-xs text-emerald-600 font-medium mt-1.5">
            {customerKpis.activeCount} tài khoản đang hoạt động
          </p>
        </div>

        <div className="bg-white border border-stone-200 rounded-2xl p-5 shadow-sm hover:border-stone-300 transition-all">
          <div className="flex items-center justify-between mb-3">
            <span className="text-[11px] font-bold uppercase tracking-wider text-stone-500">
              Hội viên Roaster VIP
            </span>
            <div className="w-8 h-8 rounded-lg bg-amber-50 text-amber-700 flex items-center justify-center">
              <Crown className="w-4 h-4" />
            </div>
          </div>
          <div className="text-2xl font-extrabold text-amber-700">
            {customerKpis.vipCount} khách VIP
          </div>
          <p className="text-xs text-stone-500 mt-1.5">Ngưỡng tự động từ 4.500.000₫</p>
        </div>

        <div className="bg-white border border-stone-200 rounded-2xl p-5 shadow-sm hover:border-stone-300 transition-all">
          <div className="flex items-center justify-between mb-3">
            <span className="text-[11px] font-bold uppercase tracking-wider text-stone-500">
              Hội viên Gold
            </span>
            <div className="w-8 h-8 rounded-lg bg-yellow-50 text-yellow-700 flex items-center justify-center">
              <Award className="w-4 h-4" />
            </div>
          </div>
          <div className="text-2xl font-extrabold text-stone-900">
            {customerKpis.goldCount} khách Gold
          </div>
          <p className="text-xs text-stone-500 mt-1.5">Ngưỡng tự động từ 2.000.000₫</p>
        </div>

        <div className="bg-white border border-stone-200 rounded-2xl p-5 shadow-sm hover:border-stone-300 transition-all">
          <div className="flex items-center justify-between mb-3">
            <span className="text-[11px] font-bold uppercase tracking-wider text-stone-500">
              Tổng chi tiêu tích lũy
            </span>
            <div className="w-8 h-8 rounded-lg bg-emerald-50 text-emerald-600 flex items-center justify-center">
              <Wallet className="w-4 h-4" />
            </div>
          </div>
          <div className="text-2xl font-extrabold text-stone-900">
            {formatVnd(customerKpis.totalAccumulatedSpend)}
          </div>
          <p className="text-xs text-stone-500 mt-1.5">Đồng bộ realtime từ Checkout &amp; Đăng ký</p>
        </div>
      </div>

      {/* =====================================================================
          FILTER BAR & ACTIONS
      ===================================================================== */}
      <div className="bg-white border border-stone-200 rounded-2xl shadow-sm overflow-hidden">
        <div className="px-6 py-5 border-b border-stone-100 flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4">
          <div>
            <h2 className="text-base font-bold text-stone-900">
              Hội viên RoastRush Specialty Club
            </h2>
            <p className="text-xs text-stone-500 mt-0.5">
              Tự động đồng bộ khi người dùng đăng ký (/register), cập nhật hồ sơ hoặc thanh toán đơn hàng mới
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2.5">
            <button
              type="button"
              onClick={handleExportCsv}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl border border-stone-200 bg-white text-stone-700 hover:bg-stone-50 text-xs font-semibold transition-colors"
            >
              <Download className="w-3.5 h-3.5" />
              Xuất CSV
            </button>
            <button
              type="button"
              onClick={() => {
                setShowAddForm((prev) => !prev);
                setFormFeedback(null);
              }}
              className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-stone-900 hover:bg-amber-800 text-white text-xs font-semibold transition-colors shadow-sm"
            >
              {showAddForm ? <X className="w-3.5 h-3.5" /> : <Plus className="w-3.5 h-3.5" />}
              {showAddForm ? 'Đóng biểu mẫu' : 'Thêm hội viên'}
            </button>
          </div>
        </div>

        {/* Inline Add Customer Form */}
        {showAddForm && (
          <form
            onSubmit={handleCreateCustomer}
            className="px-6 py-5 bg-stone-50/80 border-b border-stone-200 space-y-4"
          >
            <div className="flex items-center justify-between">
              <h3 className="text-sm font-bold text-stone-800">Tạo hồ sơ hội viên mới</h3>
              {formFeedback && (
                <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-emerald-700 bg-emerald-50 border border-emerald-200 px-3 py-1 rounded-full">
                  <CheckCircle2 className="w-3.5 h-3.5" />
                  {formFeedback}
                </span>
              )}
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-5 gap-3">
              <input
                type="text"
                placeholder="Họ và tên *"
                value={newName}
                onChange={(e) => setNewName(e.target.value)}
                className="px-3.5 py-2 rounded-xl border border-stone-200 bg-white text-sm text-stone-800 focus:outline-none focus:border-amber-700"
              />
              <input
                type="email"
                placeholder="Email đăng nhập *"
                value={newEmail}
                onChange={(e) => setNewEmail(e.target.value)}
                className="px-3.5 py-2 rounded-xl border border-stone-200 bg-white text-sm text-stone-800 focus:outline-none focus:border-amber-700"
              />
              <input
                type="text"
                placeholder="Số điện thoại *"
                value={newPhone}
                onChange={(e) => setNewPhone(e.target.value)}
                className="px-3.5 py-2 rounded-xl border border-stone-200 bg-white text-sm text-stone-800 focus:outline-none focus:border-amber-700"
              />
              <input
                type="text"
                placeholder="Địa chỉ giao hàng"
                value={newAddress}
                onChange={(e) => setNewAddress(e.target.value)}
                className="px-3.5 py-2 rounded-xl border border-stone-200 bg-white text-sm text-stone-800 focus:outline-none focus:border-amber-700"
              />
              <div className="flex items-center gap-2">
                <CustomDropdown
                  value={newTier}
                  options={TIER_OPTIONS}
                  onChange={setNewTier}
                  className="flex-1"
                  buttonClassName="w-full py-2"
                />
                <button
                  type="submit"
                  className="px-4 py-2 rounded-xl bg-amber-700 hover:bg-amber-800 text-white text-xs font-bold shrink-0 transition-colors"
                >
                  Lưu
                </button>
              </div>
            </div>
          </form>
        )}

        {/* Filter Chips + Sort Bar */}
        <div className="px-6 py-4 bg-stone-50/40 border-b border-stone-100 flex flex-col xl:flex-row xl:items-center xl:justify-between gap-3">
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-[11px] font-bold uppercase tracking-wider text-stone-400 mr-1">
              Hạng thẻ:
            </span>
            {(
              [
                { id: 'ALL', label: 'Tất cả' },
                { id: 'ROASTER_VIP', label: 'Roaster VIP' },
                { id: 'GOLD', label: 'Gold' },
                { id: 'MEMBER', label: 'Member' },
              ] as Array<{ id: TierFilter; label: string }>
            ).map((opt) => (
              <button
                key={opt.id}
                type="button"
                onClick={() => setTierFilter(opt.id)}
                className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-all ${
                  tierFilter === opt.id
                    ? 'bg-stone-900 text-white shadow-sm'
                    : 'bg-white text-stone-600 border border-stone-200 hover:bg-stone-100'
                }`}
              >
                {opt.label}
              </button>
            ))}

            <span className="text-stone-300 mx-1">|</span>

            <span className="text-[11px] font-bold uppercase tracking-wider text-stone-400 mr-1">
              Trạng thái:
            </span>
            {(
              [
                { id: 'ALL', label: 'Tất cả' },
                { id: 'ACTIVE', label: 'Hoạt động' },
                { id: 'LOCKED', label: 'Tạm khóa' },
              ] as Array<{ id: StatusFilter; label: string }>
            ).map((opt) => (
              <button
                key={opt.id}
                type="button"
                onClick={() => setStatusFilter(opt.id)}
                className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-all ${
                  statusFilter === opt.id
                    ? 'bg-amber-700 text-white shadow-sm'
                    : 'bg-white text-stone-600 border border-stone-200 hover:bg-stone-100'
                }`}
              >
                {opt.label}
              </button>
            ))}
          </div>

          <div className="flex items-center gap-2 self-start xl:self-auto">
            <span className="text-xs font-medium text-stone-500">Sắp xếp:</span>
            <CustomDropdown
              value={sortBy}
              options={SORT_OPTIONS}
              onChange={setSortBy}
              align="right"
              buttonClassName="min-w-[205px]"
            />
          </div>
        </div>

        {/* =====================================================================
            CUSTOMERS TABLE
        ===================================================================== */}
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="border-b border-stone-200 bg-stone-50/70 text-[11px] font-bold uppercase tracking-wider text-stone-500">
                <th className="py-3.5 px-6">Hội viên</th>
                <th className="py-3.5 px-4">Email &amp; Điện thoại</th>
                <th className="py-3.5 px-4">Hạng thẻ</th>
                <th className="py-3.5 px-4">Trạng thái</th>
                <th className="py-3.5 px-4 text-center">Số đơn</th>
                <th className="py-3.5 px-4 text-right">Tổng chi tiêu</th>
                <th className="py-3.5 px-6 text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-stone-100 text-sm">
              {isLoadingPage ? (
                <tr>
                  <td colSpan={7} className="py-14 text-center text-stone-400 text-sm">
                    Đang tải danh sách hội viên từ máy chủ...
                  </td>
                </tr>
              ) : pagedCustomers.length === 0 ? (
                <tr>
                  <td colSpan={7} className="py-14 text-center text-stone-400 text-sm">
                    Không tìm thấy hội viên nào phù hợp với bộ lọc hoặc từ khóa hiện tại.
                  </td>
                </tr>
              ) : (
                pagedCustomers.map((member) => (
                  <tr key={member.id} className="hover:bg-stone-50/70 transition-colors">
                    <td className="py-4 px-6">
                      <div className="flex items-center gap-3">
                        <div className="w-9 h-9 rounded-full bg-amber-100 text-amber-800 font-bold text-xs flex items-center justify-center shrink-0 border border-amber-200">
                          {member.name
                            .split(' ')
                            .filter(Boolean)
                            .slice(-2)
                            .map((w) => w[0]?.toUpperCase())
                            .join('')}
                        </div>
                        <div className="min-w-0">
                          <div className="font-bold text-stone-900 truncate">{member.name}</div>
                          <div className="text-xs text-stone-500 truncate max-w-[230px]">
                            {member.address}
                          </div>
                        </div>
                      </div>
                    </td>
                    <td className="py-4 px-4">
                      <div className="text-stone-700 font-medium">{member.email}</div>
                      <div className="text-xs text-stone-400 font-mono mt-0.5">{member.phone}</div>
                    </td>
                    <td className="py-4 px-4">
                      <CustomDropdown
                        value={member.tier}
                        options={TIER_OPTIONS}
                        onChange={async (nextTier) => {
                          await updateCustomerTierAndStatus(member.id, nextTier, member.status);
                          setReloadTick((t) => t + 1);
                        }}
                        buttonClassName={`text-xs font-bold py-1 px-2.5 border ${getTierBadgeStyle(
                          member.tier
                        )}`}
                      />
                    </td>
                    <td className="py-4 px-4">
                      <button
                        type="button"
                        onClick={async () => {
                          await updateCustomerTierAndStatus(
                            member.id,
                            member.tier,
                            member.status === 'ACTIVE' ? 'LOCKED' : 'ACTIVE'
                          );
                          setReloadTick((t) => t + 1);
                        }}
                        title="Bấm để chuyển đổi trạng thái tài khoản"
                        className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-semibold border transition-colors ${
                          member.status === 'ACTIVE'
                            ? 'bg-emerald-50 text-emerald-700 border-emerald-200 hover:bg-emerald-100'
                            : 'bg-rose-50 text-rose-700 border-rose-200 hover:bg-rose-100'
                        }`}
                      >
                        {member.status === 'ACTIVE' ? (
                          <Unlock className="w-3 h-3" />
                        ) : (
                          <Lock className="w-3 h-3" />
                        )}
                        {member.status === 'ACTIVE' ? 'Hoạt động' : 'Tạm khóa'}
                      </button>
                    </td>
                    <td className="py-4 px-4 text-center font-semibold text-stone-800">
                      {member.ordersCount} đơn
                    </td>
                    <td className="py-4 px-4 text-right font-bold text-amber-800">
                      {formatVnd(member.totalSpent)}
                    </td>
                    <td className="py-4 px-6 text-right">
                      <button
                        type="button"
                        onClick={() => setSelectedCustomer(member)}
                        className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-stone-200 bg-white hover:bg-stone-100 text-xs font-semibold text-stone-700 transition-colors"
                      >
                        <Eye className="w-3.5 h-3.5" />
                        Chi tiết
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {/* =====================================================================
            AUTOMATIC PAGINATION BAR
        ===================================================================== */}
        <PaginationBar
          page={page}
          size={pageSize}
          totalElements={totalElements}
          onPageChange={setPage}
          onSizeChange={(nextSize) => setPageSize(nextSize)}
        />
      </div>

      {/* =====================================================================
          CUSTOMER DETAIL & ORDER HISTORY MODAL
      ===================================================================== */}
      {activeModalCustomer && (
        <div className="fixed inset-0 z-50 bg-stone-900/50 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl border border-stone-200 shadow-2xl max-w-2xl w-full overflow-hidden">
            <div className="px-6 py-5 bg-stone-50 border-b border-stone-200 flex items-center justify-between">
              <div className="flex items-center gap-3">
                <div className="w-11 h-11 rounded-2xl bg-amber-700 text-white font-bold flex items-center justify-center">
                  {activeModalCustomer.name
                    .split(' ')
                    .filter(Boolean)
                    .slice(-2)
                    .map((w) => w[0]?.toUpperCase())
                    .join('')}
                </div>
                <div>
                  <div className="flex items-center gap-2">
                    <h3 className="text-base font-bold text-stone-900">
                      {activeModalCustomer.name}
                    </h3>
                    <span
                      className={`text-[11px] font-bold px-2.5 py-0.5 rounded-full border ${getTierBadgeStyle(
                        activeModalCustomer.tier
                      )}`}
                    >
                      {getTierLabel(activeModalCustomer.tier)}
                    </span>
                  </div>
                  <p className="text-xs text-stone-500 font-mono mt-0.5">
                    ID: {activeModalCustomer.id} • Tham gia{' '}
                    {new Date(activeModalCustomer.joinedAt).toLocaleDateString('vi-VN')}
                  </p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setSelectedCustomer(null)}
                className="w-9 h-9 rounded-full bg-white border border-stone-200 flex items-center justify-center text-stone-500 hover:text-stone-900"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="p-6 space-y-5 max-h-[75vh] overflow-y-auto">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 bg-stone-50 border border-stone-200 rounded-2xl p-4 text-sm">
                <div className="flex items-center gap-2.5 text-stone-700">
                  <Mail className="w-4 h-4 text-stone-400 shrink-0" />
                  <span className="truncate">{activeModalCustomer.email}</span>
                </div>
                <div className="flex items-center gap-2.5 text-stone-700">
                  <Phone className="w-4 h-4 text-stone-400 shrink-0" />
                  <span className="font-mono">{activeModalCustomer.phone}</span>
                </div>
                <div className="sm:col-span-2 flex items-start gap-2.5 text-stone-700">
                  <MapPin className="w-4 h-4 text-stone-400 shrink-0 mt-0.5" />
                  <span>{activeModalCustomer.address}</span>
                </div>
              </div>

              <div className="grid grid-cols-2 gap-4">
                <div className="p-4 rounded-2xl border border-stone-200 bg-white">
                  <div className="text-xs font-semibold text-stone-500">Tổng đơn hàng ghi nhận</div>
                  <div className="text-xl font-extrabold text-stone-900 mt-1">
                    {activeModalCustomer.ordersCount} đơn
                  </div>
                </div>
                <div className="p-4 rounded-2xl border border-stone-200 bg-white">
                  <div className="text-xs font-semibold text-stone-500">Chi tiêu tích lũy</div>
                  <div className="text-xl font-extrabold text-amber-800 mt-1">
                    {formatVnd(activeModalCustomer.totalSpent)}
                  </div>
                </div>
              </div>

              <div>
                <div className="flex items-center justify-between mb-3">
                  <h4 className="text-sm font-bold text-stone-900 flex items-center gap-2">
                    <ShoppingBag className="w-4 h-4 text-amber-700" />
                    Lịch sử đơn hàng khớp trên hệ thống ({customerOrders.length})
                  </h4>
                  <span className="inline-flex items-center gap-1 text-[11px] font-medium text-stone-500">
                    <ShieldCheck className="w-3.5 h-3.5 text-emerald-600" />
                    Khớp theo SĐT / Tên người nhận
                  </span>
                </div>

                {customerOrders.length === 0 ? (
                  <div className="text-center py-8 bg-stone-50 rounded-2xl border border-dashed border-stone-200 text-xs text-stone-500">
                    Khách hàng chưa phát sinh đơn hàng mới trong phiên Order History hiện tại (dữ liệu tích lũy lịch sử đã lưu trong CRM).
                  </div>
                ) : (
                  <div className="space-y-2.5">
                    {customerOrders.map((order) => (
                      <div
                        key={order.id}
                        className="flex items-center justify-between p-3.5 rounded-xl border border-stone-200 bg-white hover:border-amber-300 transition-colors"
                      >
                        <div>
                          <div className="font-mono text-xs font-bold text-stone-900">
                            #{order.orderCode}
                          </div>
                          <div className="text-xs text-stone-500 mt-0.5">
                            {new Date(order.createdAt).toLocaleString('vi-VN')} • {order.status}
                          </div>
                        </div>
                        <div className="flex items-center gap-3">
                          <span className="text-sm font-bold text-amber-800">
                            {formatVnd(order.totalPayableVnd)}
                          </span>
                          <button
                            type="button"
                            onClick={() => {
                              setSelectedCustomer(null);
                              onInspectOrder(order);
                            }}
                            className="px-3 py-1.5 rounded-lg bg-stone-900 hover:bg-amber-800 text-white text-xs font-semibold transition-colors"
                          >
                            Xem đơn
                          </button>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
