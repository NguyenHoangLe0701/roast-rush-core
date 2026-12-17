import React, { useEffect, useState } from 'react';
import { Calendar, Edit3, Plus, Power, Tag, Trash2 } from 'lucide-react';
import { useRoastRush } from '../../../context/RoastRushContext';
import { formatVnd } from '../../../utils/format';
import { CustomDropdown, DropdownOption } from '../../../components/common/CustomDropdown';
import { PaginationBar } from '../../../components/common/PaginationBar';
import { adminApi, AdminVoucherDto } from '../api/admin.api';

const DISCOUNT_TYPE_OPTIONS: DropdownOption<'FIXED' | 'PERCENT'>[] = [
  { value: 'FIXED', label: 'Giảm số tiền cố định (VNĐ)' },
  { value: 'PERCENT', label: 'Giảm theo phần trăm (%)' },
];

const toLocalDatetimeInput = (iso?: string | null): string => {
  if (!iso) return '';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '';
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(
    d.getMinutes()
  )}`;
};

const toIsoOrNull = (localVal: string): string | null => {
  if (!localVal.trim()) return null;
  const parsed = new Date(localVal);
  return Number.isNaN(parsed.getTime()) ? null : parsed.toISOString();
};

export const AdminVouchersTab: React.FC<{ searchKeyword?: string }> = ({ searchKeyword = '' }) => {
  const { reloadStorefrontData, deleteVoucher, showToast } = useRoastRush();

  const [adminVouchers, setAdminVouchers] = useState<AdminVoucherDto[]>([]);
  const [page, setPage] = useState(0);
  const pageSize = 8;
  const [isLoading, setIsLoading] = useState(false);
  const [reloadTick, setReloadTick] = useState(0);

  useEffect(() => {
    setPage(0);
  }, [searchKeyword]);

  const [showForm, setShowForm] = useState(false);
  const [editingCode, setEditingCode] = useState<string | null>(null);
  const [code, setCode] = useState('');
  const [description, setDescription] = useState('');
  const [discountType, setDiscountType] = useState<'FIXED' | 'PERCENT'>('FIXED');
  const [value, setValue] = useState('50000');
  const [minOrderVnd, setMinOrderVnd] = useState('300000');
  const [maxDiscountVnd, setMaxDiscountVnd] = useState('150000');
  const [usageLimit, setUsageLimit] = useState('');
  const [startsAt, setStartsAt] = useState('');
  const [expiresAt, setExpiresAt] = useState('');
  const [active, setActive] = useState(true);
  const [isSaving, setIsSaving] = useState(false);

  useEffect(() => {
    let cancelled = false;
    setIsLoading(true);
    adminApi
      .getAdminVouchersApi()
      .then((res) => {
        if (!cancelled && res.success && Array.isArray(res.data)) {
          setAdminVouchers(res.data);
        }
      })
      .catch(() => {
        if (!cancelled) setAdminVouchers([]);
      })
      .finally(() => {
        if (!cancelled) setIsLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [reloadTick]);

  const openCreateForm = () => {
    setEditingCode(null);
    setCode('');
    setDescription('');
    setDiscountType('FIXED');
    setValue('50000');
    setMinOrderVnd('300000');
    setMaxDiscountVnd('150000');
    setUsageLimit('');
    setStartsAt('');
    setExpiresAt('');
    setActive(true);
    setShowForm(true);
  };

  const openEditForm = (v: AdminVoucherDto) => {
    setEditingCode(v.code);
    setCode(v.code);
    setDescription(v.description);
    setDiscountType(v.discountType);
    setValue(String(v.discountValue));
    setMinOrderVnd(String(v.minOrderVnd));
    setMaxDiscountVnd(v.maxDiscountVnd ? String(v.maxDiscountVnd) : '');
    setUsageLimit(v.usageLimit ? String(v.usageLimit) : '');
    setStartsAt(toLocalDatetimeInput(v.startsAt));
    setExpiresAt(toLocalDatetimeInput(v.expiresAt));
    setActive(v.active !== false);
    setShowForm(true);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!code.trim() || isSaving) return;
    setIsSaving(true);
    const parsedMax =
      discountType === 'PERCENT' && Number(maxDiscountVnd) > 0 ? Number(maxDiscountVnd) : null;
    const parsedLimit = Number(usageLimit) > 0 ? Number(usageLimit) : null;
    const fallbackDesc =
      discountType === 'FIXED'
        ? `Giảm ${formatVnd(Number(value))} cho đơn từ ${formatVnd(Number(minOrderVnd))}`
        : `Giảm ${value}%${parsedMax ? ` tối đa ${formatVnd(parsedMax)}` : ''}`;

    try {
      if (editingCode) {
        await adminApi.updateVoucherApi(editingCode, {
          description: description.trim() || fallbackDesc,
          discountType,
          discountValue: Number(value) || 30000,
          minOrderVnd: Number(minOrderVnd) || 0,
          maxDiscountVnd: parsedMax,
          usageLimit: parsedLimit,
          startsAt: toIsoOrNull(startsAt),
          expiresAt: toIsoOrNull(expiresAt),
          active,
        });
        showToast('success', `Đã cập nhật Voucher ${editingCode}.`);
      } else {
        await adminApi.createVoucherApi({
          code: code.trim().toUpperCase(),
          description: description.trim() || fallbackDesc,
          discountType,
          discountValue: Number(value) || 30000,
          minOrderVnd: Number(minOrderVnd) || 0,
          maxDiscountVnd: parsedMax,
          usageLimit: parsedLimit,
          startsAt: toIsoOrNull(startsAt),
          expiresAt: toIsoOrNull(expiresAt),
          active,
        });
        showToast('success', `Đã phát hành Voucher ${code.trim().toUpperCase()}.`);
      }
      setShowForm(false);
      setReloadTick((t) => t + 1);
      await reloadStorefrontData();
    } catch {
      showToast('error', 'Không thể lưu Voucher. Vui lòng kiểm tra thời hạn và thông số giảm giá.');
    } finally {
      setIsSaving(false);
    }
  };

  const handleToggleActive = async (v: AdminVoucherDto) => {
    try {
      await adminApi.updateVoucherApi(v.code, {
        maxDiscountVnd: v.maxDiscountVnd ?? null,
        usageLimit: v.usageLimit ?? null,
        startsAt: v.startsAt ?? null,
        expiresAt: v.expiresAt ?? null,
        active: !(v.active !== false),
      });
      setReloadTick((t) => t + 1);
      await reloadStorefrontData();
      showToast('success', `Đã ${v.active !== false ? 'tạm tắt' : 'kích hoạt'} mã ${v.code}.`);
    } catch {
      showToast('error', 'Không thể thay đổi trạng thái Voucher.');
    }
  };

  const handleDelete = async (voucherCode: string) => {
    await deleteVoucher(voucherCode);
    setReloadTick((t) => t + 1);
  };

  const getVoucherBadge = (v: AdminVoucherDto) => {
    const now = Date.now();
    if (v.active === false) {
      return { label: 'Tạm tắt', cls: 'bg-stone-200 text-stone-700' };
    }
    if (v.expiresAt && new Date(v.expiresAt).getTime() < now) {
      return { label: 'Hết hạn', cls: 'bg-rose-100 text-rose-700' };
    }
    if (v.usageLimit && (v.usedCount ?? 0) >= v.usageLimit) {
      return { label: 'Hết lượt', cls: 'bg-amber-100 text-amber-800' };
    }
    if (v.startsAt && new Date(v.startsAt).getTime() > now) {
      return { label: 'Sắp diễn ra', cls: 'bg-blue-100 text-blue-700' };
    }
    return { label: 'Đang chạy', cls: 'bg-emerald-100 text-emerald-700' };
  };

  return (
    <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-bold text-stone-900">Quản lý Mã giảm giá (Vouchers)</h2>
          <p className="text-xs text-stone-500">
            Hỗ trợ giới hạn lượt dùng, mức giảm tối đa, lịch hiệu lực và bật/tắt tức thời
          </p>
        </div>

        <button
          type="button"
          onClick={openCreateForm}
          className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-amber-800 hover:bg-amber-900 text-white text-xs font-bold transition shadow-sm"
        >
          <Plus className="w-4 h-4" />
          <span>Tạo mã giảm giá mới</span>
        </button>
      </div>

      {showForm && (
        <form
          onSubmit={(e) => void handleSubmit(e)}
          className="p-5 rounded-2xl bg-stone-50 border border-stone-200 space-y-4 text-xs"
        >
          <h3 className="text-sm font-bold text-stone-900">
            {editingCode ? `Chỉnh sửa Voucher ${editingCode}` : 'Tạo Voucher khuyến mãi mới'}
          </h3>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div>
              <label className="font-semibold text-stone-700 block mb-1">Mã Voucher *</label>
              <input
                type="text"
                required
                disabled={Boolean(editingCode)}
                value={code}
                onChange={(e) => setCode(e.target.value)}
                placeholder="VD: COFFEE100K"
                className="w-full h-9 px-3 rounded-lg border border-stone-300 bg-white disabled:bg-stone-100 uppercase font-mono font-bold"
              />
            </div>

            <div>
              <label className="font-semibold text-stone-700 block mb-1">Loại giảm giá</label>
              <CustomDropdown
                value={discountType}
                options={DISCOUNT_TYPE_OPTIONS}
                onChange={(val) => setDiscountType(val)}
                align="left"
                buttonClassName="h-9 px-3 rounded-lg text-xs font-semibold shadow-sm"
              />
            </div>

            <div>
              <label className="font-semibold text-stone-700 block mb-1">
                {discountType === 'FIXED' ? 'Số tiền giảm (VNĐ)' : 'Phần trăm giảm (%)'}
              </label>
              <input
                type="number"
                min={1}
                value={value}
                onChange={(e) => setValue(e.target.value)}
                className="w-full h-9 px-3 rounded-lg border border-stone-300 bg-white font-bold text-amber-800"
              />
            </div>

            <div>
              <label className="font-semibold text-stone-700 block mb-1">
                Đơn hàng tối thiểu (VNĐ)
              </label>
              <input
                type="number"
                step={50000}
                min={0}
                value={minOrderVnd}
                onChange={(e) => setMinOrderVnd(e.target.value)}
                className="w-full h-9 px-3 rounded-lg border border-stone-300 bg-white"
              />
            </div>

            {discountType === 'PERCENT' && (
              <div>
                <label className="font-semibold text-stone-700 block mb-1">
                  Giảm tối đa (VNĐ)
                </label>
                <input
                  type="number"
                  step={10000}
                  min={0}
                  value={maxDiscountVnd}
                  onChange={(e) => setMaxDiscountVnd(e.target.value)}
                  placeholder="Không giới hạn nếu bỏ trống"
                  className="w-full h-9 px-3 rounded-lg border border-stone-300 bg-white"
                />
              </div>
            )}

            <div>
              <label className="font-semibold text-stone-700 block mb-1">
                Giới hạn tổng lượt dùng
              </label>
              <input
                type="number"
                min={1}
                value={usageLimit}
                onChange={(e) => setUsageLimit(e.target.value)}
                placeholder="Không giới hạn"
                className="w-full h-9 px-3 rounded-lg border border-stone-300 bg-white"
              />
            </div>

            <div>
              <label className="font-semibold text-stone-700 block mb-1">Bắt đầu từ</label>
              <input
                type="datetime-local"
                value={startsAt}
                onChange={(e) => setStartsAt(e.target.value)}
                className="w-full h-9 px-3 rounded-lg border border-stone-300 bg-white"
              />
            </div>

            <div>
              <label className="font-semibold text-stone-700 block mb-1">Hết hạn lúc</label>
              <input
                type="datetime-local"
                value={expiresAt}
                onChange={(e) => setExpiresAt(e.target.value)}
                className="w-full h-9 px-3 rounded-lg border border-stone-300 bg-white"
              />
            </div>

            <div className={discountType === 'PERCENT' ? 'sm:col-span-3' : 'sm:col-span-2'}>
              <label className="font-semibold text-stone-700 block mb-1">Mô tả ngắn</label>
              <input
                type="text"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="VD: Ưu đãi đặc biệt cuối tuần..."
                className="w-full h-9 px-3 rounded-lg border border-stone-300 bg-white"
              />
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3">
            <label className="inline-flex items-center gap-2 font-semibold text-stone-700 cursor-pointer">
              <input
                type="checkbox"
                checked={active}
                onChange={(e) => setActive(e.target.checked)}
                className="rounded border-stone-300 text-amber-800"
              />
              <span>Kích hoạt áp dụng ngay trên Storefront</span>
            </label>

            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => setShowForm(false)}
                className="px-4 py-2 rounded-lg bg-stone-200 text-stone-700 font-semibold"
              >
                Đóng
              </button>
              <button
                type="submit"
                disabled={isSaving}
                className="px-4 py-2 rounded-lg bg-amber-800 disabled:bg-stone-300 text-white font-bold"
              >
                {isSaving ? 'Đang lưu...' : editingCode ? 'Lưu thay đổi' : 'Phát hành Voucher'}
              </button>
            </div>
          </div>
        </form>
      )}

      {isLoading ? (
        <div className="py-10 text-center text-xs text-stone-400">Đang tải danh sách Voucher...</div>
      ) : (() => {
        const kw = searchKeyword.trim().toLowerCase();
        const filteredVouchers = kw
          ? adminVouchers.filter(
              (v) =>
                v.code.toLowerCase().includes(kw) ||
                v.description.toLowerCase().includes(kw)
            )
          : adminVouchers;
        const totalPages = Math.max(1, Math.ceil(filteredVouchers.length / pageSize));
        const safePage = Math.min(page, totalPages - 1);
        const pagedVouchers = filteredVouchers.slice(
          safePage * pageSize,
          safePage * pageSize + pageSize
        );
        return (
          <div className="space-y-4">
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
              {pagedVouchers.map((v) => {
            const badge = getVoucherBadge(v);
            const used = v.usedCount ?? 0;
            const limit = v.usageLimit ?? null;
            const pct = limit ? Math.min(100, Math.round((used / limit) * 100)) : 0;

            return (
              <div
                key={v.code}
                className="p-4 rounded-2xl bg-stone-50 border border-stone-200 flex flex-col justify-between space-y-3"
              >
                <div className="space-y-2">
                  <div className="flex items-center justify-between gap-2">
                    <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-lg bg-amber-800 text-white font-mono text-xs font-extrabold">
                      <Tag className="w-3.5 h-3.5" />
                      <span>{v.code}</span>
                    </span>

                    <div className="flex items-center gap-1">
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${badge.cls}`}>
                        {badge.label}
                      </span>
                      <button
                        type="button"
                        onClick={() => void handleToggleActive(v)}
                        className="p-1.5 rounded-lg text-stone-500 hover:text-amber-800 hover:bg-amber-50 transition"
                        title={v.active !== false ? 'Tạm tắt mã' : 'Bật lại mã'}
                      >
                        <Power className="w-3.5 h-3.5" />
                      </button>
                      <button
                        type="button"
                        onClick={() => openEditForm(v)}
                        className="p-1.5 rounded-lg text-stone-500 hover:text-stone-900 hover:bg-stone-200 transition"
                        title="Sửa Voucher"
                      >
                        <Edit3 className="w-3.5 h-3.5" />
                      </button>
                      <button
                        type="button"
                        onClick={() => void handleDelete(v.code)}
                        className="p-1.5 rounded-lg text-stone-400 hover:text-rose-600 hover:bg-rose-50 transition"
                        title="Xóa mã giảm giá"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>

                  <div className="text-sm font-black text-stone-900">
                    {v.discountType === 'FIXED'
                      ? `Giảm ${formatVnd(v.discountValue)}`
                      : `Giảm ${v.discountValue}%${
                          v.maxDiscountVnd ? ` (Tối đa ${formatVnd(v.maxDiscountVnd)})` : ''
                        }`}
                  </div>

                  <p className="text-xs text-stone-500 leading-relaxed">{v.description}</p>
                </div>

                <div className="space-y-2 pt-2 border-t border-stone-200/80 text-[11px] text-stone-500 font-medium">
                  <div className="flex justify-between">
                    <span>Đơn tối thiểu:</span>
                    <strong className="text-stone-800">{formatVnd(v.minOrderVnd)}</strong>
                  </div>
                  <div>
                    <div className="flex justify-between mb-1">
                      <span>Lượt sử dụng:</span>
                      <strong className="text-stone-800">
                        {limit ? `${used} / ${limit}` : `${used} lượt (Không giới hạn)`}
                      </strong>
                    </div>
                    {limit && (
                      <div className="w-full h-1.5 rounded-full bg-stone-200 overflow-hidden">
                        <div
                          className="h-full bg-amber-800 rounded-full"
                          style={{ width: `${pct}%` }}
                        />
                      </div>
                    )}
                  </div>
                  {(v.startsAt || v.expiresAt) && (
                    <div className="flex items-center gap-1 text-[10px] text-stone-500">
                      <Calendar className="w-3 h-3 shrink-0" />
                      <span>
                        {v.startsAt ? new Date(v.startsAt).toLocaleDateString('vi-VN') : 'Ngay'} →{' '}
                        {v.expiresAt ? new Date(v.expiresAt).toLocaleDateString('vi-VN') : 'Không giới hạn'}
                      </span>
                    </div>
                  )}
                </div>
              </div>
            );
          })}
            </div>
            {filteredVouchers.length > pageSize && (
              <PaginationBar
                page={safePage}
                totalElements={filteredVouchers.length}
                size={pageSize}
                onPageChange={setPage}
              />
            )}
          </div>
        );
      })()}
    </div>
  );
};
