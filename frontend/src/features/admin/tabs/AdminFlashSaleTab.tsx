import React, { useEffect, useState } from 'react';
import { CalendarClock, Clock, Flame, Plus, RefreshCw, SearchCheck, Trash2 } from 'lucide-react';
import { useRoastRush } from '../../../context/RoastRushContext';
import { formatVnd } from '../../../utils/format';
import {
  FlashSaleCampaign,
  FlashSaleItem,
  FlashSaleStatus,
  ReservationStatus,
  StockReservation,
} from '../../../types/domain.types';
import { CustomDropdown } from '../../../components/common/CustomDropdown';
import { formatCountdown } from '../../../components/layout/ReservationHoldBanner';
import { adminApi, BackendReservationDto } from '../api/admin.api';

interface AdminFlashSaleTabProps {
  filteredFlashSaleItems: FlashSaleItem[];
}

const CAMPAIGN_STATUS_OPTIONS = [
  { value: FlashSaleStatus.UPCOMING, label: 'UPCOMING (Sắp diễn ra)' },
  { value: FlashSaleStatus.ACTIVE, label: 'ACTIVE (Đang mở bán)' },
  { value: FlashSaleStatus.ENDED, label: 'ENDED (Đã kết thúc)' },
  { value: FlashSaleStatus.CANCELLED, label: 'CANCELLED (Đã hủy)' },
];

export const AdminFlashSaleTab: React.FC<AdminFlashSaleTabProps> = ({
  filteredFlashSaleItems,
}) => {
  const {
    products,
    campaign,
    activeReservation,
    showToast,
    updateFlashSaleStock,
    updateFlashSaleItemConfig,
    createNewFlashSaleItem,
    warmupFlashSaleRedis,
    manualReleaseReservation,
    reloadStorefrontData,
  } = useRoastRush();

  const toLocalDatetimeInput = (timestampMs: number) => {
    const d = new Date(timestampMs);
    const pad = (n: number) => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
  };

  const [showAddFsModal, setShowAddFsModal] = useState(false);
  const [fsProductId, setFsProductId] = useState<string>(products[0]?.id || '');
  const [fsSalePrice, setFsSalePrice] = useState<string>('390000');
  const [fsAllocatedStock, setFsAllocatedStock] = useState<string>('40');
  const [fsMaxPerCustomer, setFsMaxPerCustomer] = useState<string>('2');
  const [backendReservations, setBackendReservations] = useState<StockReservation[]>([]);
  const [isLoadingRes, setIsLoadingRes] = useState(false);
  const [isSweepingRes, setIsSweepingRes] = useState(false);

  useEffect(() => {
    if (!fsProductId && products.length > 0) {
      setFsProductId(products[0].id);
    }
  }, [products, fsProductId]);

  // Flash Sale Campaign Lifecycle State
  const [campaigns, setCampaigns] = useState<FlashSaleCampaign[]>([]);
  const [showCampaignForm, setShowCampaignForm] = useState(false);
  const [selectedCampaignId, setSelectedCampaignId] = useState<string>('');
  const [campTitle, setCampTitle] = useState('');
  const [campStartLocal, setCampStartLocal] = useState(() =>
    toLocalDatetimeInput(Date.now() + 60 * 60 * 1000)
  );
  const [campEndLocal, setCampEndLocal] = useState(() =>
    toLocalDatetimeInput(Date.now() + 25 * 60 * 60 * 1000)
  );
  const [campStatus, setCampStatus] = useState<FlashSaleStatus>(FlashSaleStatus.UPCOMING);
  const [isSavingCampaign, setIsSavingCampaign] = useState(false);

  const mapReservationDto = (r: BackendReservationDto): StockReservation => {
    const remaining = Math.max(
      0,
      Math.floor((new Date(r.expiresAt).getTime() - Date.now()) / 1000)
    );
    const fsMatch = campaign.items.find((i) => i.id === r.flashSaleItemId || i.skuId === r.skuId);
    return {
      reservationId: r.id,
      orderCode: r.orderCode,
      userId: r.userId,
      skuId: r.skuId,
      flashSaleItemId: r.flashSaleItemId,
      quantity: r.quantity,
      status: (r.status as ReservationStatus) || ReservationStatus.HOLDING,
      lockedPriceVnd: fsMatch?.salePriceVnd ?? 0,
      reservedAt: r.createdAt || r.expiresAt,
      expiresAt: r.expiresAt,
      remainingSeconds: remaining,
    };
  };

  const fetchActiveReservations = async () => {
    setIsLoadingRes(true);
    try {
      const res = await adminApi.getActiveReservationsApi();
      if (res.success && Array.isArray(res.data)) {
        setBackendReservations(res.data.map(mapReservationDto));
      }
    } catch {
      setBackendReservations([]);
    } finally {
      setIsLoadingRes(false);
    }
  };

  const fetchCampaigns = async () => {
    try {
      const res = await adminApi.getAdminFlashSaleCampaignsApi();
      if (res.success && Array.isArray(res.data)) {
        setCampaigns(res.data);
      }
    } catch {
      setCampaigns([]);
    }
  };

  useEffect(() => {
    void fetchActiveReservations();
    void fetchCampaigns();
  }, [campaign.items.length]);

  useEffect(() => {
    const timer = setInterval(() => {
      setBackendReservations((prev) =>
        prev.map((r) =>
          r.status === ReservationStatus.HOLDING
            ? { ...r, remainingSeconds: Math.max(0, r.remainingSeconds - 1) }
            : r
        )
      );
    }, 1000);
    return () => clearInterval(timer);
  }, []);

  const handleSweepExpired = async () => {
    setIsSweepingRes(true);
    try {
      const res = await adminApi.sweepExpiredReservationsApi();
      const count = res.data?.expiredCount ?? 0;
      showToast(
        count > 0 ? 'success' : 'warn',
        count > 0
          ? `Đã quét và giải phóng ${count} phiên giữ chỗ quá hạn.`
          : 'Không có phiên giữ chỗ nào quá hạn cần giải phóng.'
      );
      await fetchActiveReservations();
    } catch {
      showToast('error', 'Không thể quét phiên giữ chỗ quá hạn.');
    } finally {
      setIsSweepingRes(false);
    }
  };

  const handleCreateCampaignSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!campTitle.trim() || isSavingCampaign) return;
    setIsSavingCampaign(true);
    try {
      const res = await adminApi.createFlashSaleCampaignApi({
        title: campTitle.trim(),
        startTime: new Date(campStartLocal).toISOString(),
        endTime: new Date(campEndLocal).toISOString(),
        status: campStatus,
      });
      if (res.success) {
        showToast('success', 'Đã tạo chiến dịch Flash Sale mới!');
        setCampTitle('');
        setShowCampaignForm(false);
        await fetchCampaigns();
        void reloadStorefrontData();
      }
    } catch {
      showToast('error', 'Không thể tạo chiến dịch (kiểm tra thời gian kết thúc phải sau bắt đầu).');
    } finally {
      setIsSavingCampaign(false);
    }
  };

  const handleUpdateCampaignStatus = async (campId: string, nextStatus: FlashSaleStatus) => {
    try {
      const res = await adminApi.updateFlashSaleCampaignApi(campId, { status: nextStatus });
      if (res.success) {
        showToast('success', `Đã chuyển trạng thái chiến dịch sang ${nextStatus}.`);
        await fetchCampaigns();
        void reloadStorefrontData();
      }
    } catch {
      showToast('error', 'Không thể cập nhật trạng thái chiến dịch.');
    }
  };

  const handleDeleteFlashSaleItem = async (itemId: string) => {
    try {
      const res = await adminApi.deleteFlashSaleItemApi(itemId);
      if (res.success) {
        showToast('warn', 'Đã gỡ mặt hàng khỏi chiến dịch Flash Sale.');
        await fetchCampaigns();
        void reloadStorefrontData();
      }
    } catch {
      showToast('error', 'Không thể gỡ mặt hàng Flash Sale.');
    }
  };

  const selectedCampaign = campaigns.find((c) => c.id === selectedCampaignId) || null;
  const displayedItems = selectedCampaign ? selectedCampaign.items : filteredFlashSaleItems;

  const handleAddFlashSaleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const ok = await createNewFlashSaleItem({
      campaignId: selectedCampaign?.id || campaign.id,
      productId: fsProductId,
      salePriceVnd: parseInt(fsSalePrice, 10) || 350000,
      totalAllocatedStock: parseInt(fsAllocatedStock, 10) || 30,
      maxPerCustomer: parseInt(fsMaxPerCustomer, 10) || 2,
    });
    if (!ok) return;
    setShowAddFsModal(false);
    await fetchCampaigns();
  };

  const reservationRows = backendReservations;

  return (
    <div className="space-y-6">
      {/* 0. Flash Sale Campaign Lifecycle Manager */}
      <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <div className="p-2 rounded-xl bg-amber-50 text-amber-800 border border-amber-200">
              <CalendarClock className="w-4 h-4" />
            </div>
            <div>
              <h3 className="text-base font-bold text-stone-900">
                Vòng đời Chiến dịch Flash Sale
              </h3>
              <p className="text-xs text-stone-500">
                Tạo chiến dịch theo lịch, chuyển trạng thái UPCOMING / ACTIVE / ENDED / CANCELLED
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={() => setShowCampaignForm(!showCampaignForm)}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-stone-900 hover:bg-amber-800 text-white text-xs font-bold transition"
          >
            <Plus className="w-4 h-4" />
            <span>{showCampaignForm ? 'Đóng biểu mẫu' : 'Tạo chiến dịch mới'}</span>
          </button>
        </div>

        {showCampaignForm && (
          <form
            onSubmit={handleCreateCampaignSubmit}
            className="p-4 rounded-2xl bg-stone-50 border border-stone-200 grid grid-cols-1 sm:grid-cols-4 gap-3 text-xs"
          >
            <div className="sm:col-span-2">
              <label className="font-semibold text-stone-700 block mb-1">Tên chiến dịch *</label>
              <input
                type="text"
                required
                value={campTitle}
                onChange={(e) => setCampTitle(e.target.value)}
                placeholder="VD: GEISHA LOT DROP — THÁNG 12"
                className="w-full h-9 px-3 rounded-lg border border-stone-300 bg-white"
              />
            </div>
            <div>
              <label className="font-semibold text-stone-700 block mb-1">Bắt đầu</label>
              <input
                type="datetime-local"
                required
                value={campStartLocal}
                onChange={(e) => setCampStartLocal(e.target.value)}
                className="w-full h-9 px-3 rounded-lg border border-stone-300 bg-white"
              />
            </div>
            <div>
              <label className="font-semibold text-stone-700 block mb-1">Kết thúc</label>
              <input
                type="datetime-local"
                required
                value={campEndLocal}
                onChange={(e) => setCampEndLocal(e.target.value)}
                className="w-full h-9 px-3 rounded-lg border border-stone-300 bg-white"
              />
            </div>
            <div className="sm:col-span-2">
              <label className="font-semibold text-stone-700 block mb-1">Trạng thái ban đầu</label>
              <CustomDropdown
                value={campStatus}
                options={CAMPAIGN_STATUS_OPTIONS}
                onChange={(v) => setCampStatus(v)}
                align="left"
                className="w-60"
                buttonClassName="h-9 px-3 rounded-lg text-xs font-semibold bg-white"
              />
            </div>
            <div className="sm:col-span-2 flex items-end justify-end">
              <button
                type="submit"
                disabled={isSavingCampaign}
                className="px-4 py-2 rounded-lg bg-amber-800 hover:bg-amber-900 disabled:bg-stone-300 text-white font-bold"
              >
                {isSavingCampaign ? 'Đang lưu...' : 'Lưu chiến dịch'}
              </button>
            </div>
          </form>
        )}

        <div className="grid grid-cols-1 md:grid-cols-2 gap-3 text-xs">
          {campaigns.map((c) => (
            <div
              key={c.id}
              className="p-4 rounded-xl border border-stone-200 bg-stone-50/70 flex items-center justify-between gap-3"
            >
              <div className="min-w-0">
                <div className="font-bold text-stone-900 truncate flex items-center gap-2">
                  <span>{c.title}</span>
                  {selectedCampaignId === c.id && (
                    <span className="px-2 py-0.5 rounded-full bg-amber-100 text-amber-900 text-[10px] font-bold">
                      Đang chọn
                    </span>
                  )}
                </div>
                <div className="text-[11px] text-stone-500 mt-0.5">
                  {new Date(c.startTime).toLocaleString('vi-VN')} →{' '}
                  {new Date(c.endTime).toLocaleString('vi-VN')} ({c.items.length} sản phẩm)
                </div>
              </div>
              <div className="flex items-center gap-2 shrink-0">
                <button
                  type="button"
                  onClick={() => setSelectedCampaignId(c.id)}
                  className="px-2.5 py-1.5 rounded-lg border border-stone-200 bg-white hover:border-amber-800 text-[11px] font-bold text-stone-700 transition"
                >
                  Quản lý món
                </button>
                <CustomDropdown
                  value={c.status}
                  options={CAMPAIGN_STATUS_OPTIONS}
                  onChange={(val) => void handleUpdateCampaignStatus(c.id, val)}
                  align="right"
                  className="w-48 shrink-0"
                  buttonClassName="h-8 px-2.5 rounded-lg text-[11px] font-bold bg-white"
                />
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* 1. Flash Sale Campaign Items Table */}
      <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h2 className="text-base font-bold text-stone-900">
              {selectedCampaign ? selectedCampaign.title : campaign.title}
            </h2>
            <p className="text-xs text-stone-500">
              Điều phối giá Flash Sale, hạn mức mỗi khách và đồng bộ tồn kho từ MySQL lên Redis
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={warmupFlashSaleRedis}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-stone-900 hover:bg-stone-800 text-white text-xs font-bold transition shadow-sm"
              title="Đồng bộ lại toàn bộ số suất Flash Sale lên Redis Cluster"
            >
              <RefreshCw className="w-3.5 h-3.5 text-amber-400" />
              <span>Đồng bộ lại Redis Stock (Warm-up)</span>
            </button>

            <button
              type="button"
              onClick={() => setShowAddFsModal(!showAddFsModal)}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-amber-800 hover:bg-amber-900 text-white text-xs font-bold transition shadow-sm"
            >
              <Plus className="w-4 h-4" />
              <span>Thêm mặt hàng Flash Sale</span>
            </button>
          </div>
        </div>

        {showAddFsModal && (
          <form
            onSubmit={handleAddFlashSaleSubmit}
            className="p-5 rounded-2xl bg-stone-50 border border-stone-200 space-y-4 text-xs"
          >
            <h3 className="text-sm font-bold text-stone-900">
              Đưa sản phẩm từ kho vào chiến dịch Flash Sale
            </h3>
            <div className="grid grid-cols-1 sm:grid-cols-4 gap-3">
              <div className="sm:col-span-2">
                <label className="font-semibold text-stone-700 block mb-1">
                  Chọn dòng hạt trong kho
                </label>
                <CustomDropdown
                  value={fsProductId}
                  options={products.map((p) => ({
                    value: p.id,
                    label: `${p.name} (Giá gốc: ${formatVnd(p.skus[0].basePriceVnd)})`,
                  }))}
                  onChange={(val) => setFsProductId(val)}
                  align="left"
                  buttonClassName="h-9 px-3 rounded-lg text-xs font-semibold shadow-sm"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">
                  Giá Flash Sale (VNĐ)
                </label>
                <input
                  type="number"
                  step={10000}
                  value={fsSalePrice}
                  onChange={(e) => setFsSalePrice(e.target.value)}
                  className="w-full h-9 px-3 rounded-lg border border-stone-300 bg-white font-bold text-red-600"
                />
              </div>
              <div>
                <label className="font-semibold text-stone-700 block mb-1">
                  Số suất phân bổ Redis
                </label>
                <input
                  type="number"
                  min={1}
                  value={fsAllocatedStock}
                  onChange={(e) => setFsAllocatedStock(e.target.value)}
                  className="w-full h-9 px-3 rounded-lg border border-stone-300 bg-white font-bold"
                />
              </div>
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-4 gap-3">
              <div>
                <label className="font-semibold text-stone-700 block mb-1">
                  Giới hạn tối đa / khách
                </label>
                <input
                  type="number"
                  min={1}
                  max={10}
                  value={fsMaxPerCustomer}
                  onChange={(e) => setFsMaxPerCustomer(e.target.value)}
                  className="w-full h-9 px-3 rounded-lg border border-stone-300 bg-white font-bold"
                />
              </div>
            </div>
            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowAddFsModal(false)}
                className="px-4 py-2 rounded-lg bg-stone-200 text-stone-700 font-semibold"
              >
                Đóng
              </button>
              <button
                type="submit"
                className="px-4 py-2 rounded-lg bg-amber-800 text-white font-bold"
              >
                Kích hoạt lên Redis
              </button>
            </div>
          </form>
        )}

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-stone-200 text-stone-500 uppercase">
                <th className="py-3 font-semibold">Mã SKU</th>
                <th className="py-3 font-semibold">Tên sản phẩm</th>
                <th className="py-3 font-semibold">Giá Flash Sale (VNĐ)</th>
                <th className="py-3 font-semibold">Giới hạn / khách</th>
                <th className="py-3 font-semibold">Suất còn lại</th>
                <th className="py-3 font-semibold text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-stone-100">
              {displayedItems.length === 0 ? (
                <tr>
                  <td colSpan={6} className="py-8 text-center text-stone-400">
                    Chưa có sản phẩm Flash Sale nào phù hợp.
                  </td>
                </tr>
              ) : (
                displayedItems.map((item) => (
                <tr key={item.id} className="hover:bg-stone-50">
                  <td className="py-4 font-mono font-semibold text-stone-700">{item.skuCode}</td>
                  <td className="py-4 font-bold text-stone-900">{item.productName}</td>
                  <td className="py-4">
                    <input
                      type="number"
                      key={`${item.id}-price-${item.salePriceVnd}`}
                      step={10000}
                      min={10000}
                      defaultValue={item.salePriceVnd}
                      onBlur={(e) => {
                        const val = Number(e.target.value);
                        if (!Number.isNaN(val) && val >= 10000 && val !== item.salePriceVnd) {
                          void updateFlashSaleItemConfig(item.id, val, item.maxPerCustomer);
                        }
                      }}
                      className="w-28 px-2.5 py-1.5 rounded-lg border border-stone-300 font-bold text-red-600"
                    />
                  </td>
                  <td className="py-4">
                    <input
                      type="number"
                      key={`${item.id}-max-${item.maxPerCustomer}`}
                      min={1}
                      max={10}
                      defaultValue={item.maxPerCustomer}
                      onBlur={(e) => {
                        const val = Number(e.target.value);
                        if (!Number.isNaN(val) && val >= 1 && val !== item.maxPerCustomer) {
                          void updateFlashSaleItemConfig(item.id, item.salePriceVnd, val);
                        }
                      }}
                      className="w-16 px-2.5 py-1.5 rounded-lg border border-stone-300 font-bold text-stone-800"
                    />
                  </td>
                  <td className="py-4 font-bold text-stone-900">
                    {item.remainingStock} / {item.totalAllocatedStock} túi
                  </td>
                  <td className="py-4 text-right">
                    <div className="inline-flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => updateFlashSaleStock(item.id, item.remainingStock + 5)}
                        className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-amber-800 hover:bg-amber-900 text-white font-bold transition"
                      >
                        <Plus className="w-3.5 h-3.5" />
                        <span>+5 suất</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => void handleDeleteFlashSaleItem(item.id)}
                        className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-rose-50 hover:bg-rose-100 text-rose-700 border border-rose-200 font-bold transition"
                        title="Gỡ suất khỏi chiến dịch"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </td>
                </tr>
              ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* 2. Live 15-Minute StockReservation Monitor */}
      <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <div className="p-2 rounded-xl bg-amber-50 text-amber-800 border border-amber-200">
              <Clock className="w-4 h-4" />
            </div>
            <div>
              <h3 className="text-base font-bold text-stone-900">
                Giám sát Phiên Giữ Chỗ 15 Phút (StockReservation Monitor)
              </h3>
              <p className="text-xs text-stone-500">
                Theo dõi các lượt giữ chỗ trên Redis TTL &amp; Kafka topic{' '}
                <code className="font-mono text-amber-800">roastrush.reservation.delay.15m</code>
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => void handleSweepExpired()}
              disabled={isSweepingRes}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-amber-50 hover:bg-amber-100 text-amber-900 border border-amber-200 text-xs font-bold transition"
            >
              <SearchCheck className="w-3.5 h-3.5" />
              <span>{isSweepingRes ? 'Đang quét...' : 'Quét phiên quá hạn'}</span>
            </button>
            <button
              type="button"
              onClick={() => void fetchActiveReservations()}
              disabled={isLoadingRes}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-stone-100 hover:bg-stone-200 text-stone-700 text-xs font-bold transition"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${isLoadingRes ? 'animate-spin' : ''}`} />
              <span>Làm mới</span>
            </button>
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-stone-100 text-stone-700 text-xs font-bold">
              <Flame className="w-3.5 h-3.5 text-red-600" />
              <span>
                {reservationRows.filter((r) => r.status === ReservationStatus.HOLDING).length} phiên đang HOLDING
              </span>
            </span>
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-stone-200 text-stone-500 uppercase">
                <th className="py-3 font-semibold">Reservation ID</th>
                <th className="py-3 font-semibold">Mã đơn</th>
                <th className="py-3 font-semibold">SKU &amp; SL</th>
                <th className="py-3 font-semibold">Giá khóa</th>
                <th className="py-3 font-semibold">TTL còn lại</th>
                <th className="py-3 font-semibold">Trạng thái</th>
                <th className="py-3 font-semibold text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-stone-100">
              {reservationRows.length === 0 ? (
                <tr>
                  <td colSpan={7} className="py-8 text-center text-stone-500">
                    {isLoadingRes
                      ? 'Đang tải danh sách phiên giữ chỗ từ order-service...'
                      : 'Hiện không có phiên giữ chỗ Flash Sale nào đang hoạt động.'}
                  </td>
                </tr>
              ) : (
                reservationRows.map((res) => {
                  const isHolding = res.status === ReservationStatus.HOLDING;
                  const isConfirmed = res.status === ReservationStatus.CONFIRMED;
                  return (
                    <tr key={res.reservationId} className="hover:bg-stone-50">
                      <td className="py-3.5 font-mono text-stone-600">{res.reservationId}</td>
                      <td className="py-3.5 font-mono font-bold text-stone-900">{res.orderCode}</td>
                      <td className="py-3.5 text-stone-700">
                        <span className="font-mono">{res.skuId}</span> (x{res.quantity})
                      </td>
                      <td className="py-3.5 font-bold text-stone-900">
                        {res.lockedPriceVnd > 0 ? formatVnd(res.lockedPriceVnd) : 'Theo đơn hàng'}
                      </td>
                      <td className="py-3.5 font-mono font-bold text-amber-800">
                        {isHolding ? formatCountdown(res.remainingSeconds) : '00:00'}
                      </td>
                      <td className="py-3.5">
                        <span
                          className={`px-2.5 py-1 rounded-full text-[11px] font-bold border ${
                            isHolding
                              ? 'bg-amber-50 text-amber-800 border-amber-200 animate-pulse'
                              : isConfirmed
                              ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                              : 'bg-rose-50 text-rose-700 border-rose-200'
                          }`}
                        >
                          {res.status}
                        </span>
                      </td>
                      <td className="py-3.5 text-right">
                        {isHolding ? (
                          <button
                            type="button"
                            onClick={async () => {
                              try {
                                await adminApi.forceReleaseReservationApi(res.reservationId);
                                if (activeReservation?.reservationId === res.reservationId) {
                                  manualReleaseReservation();
                                }
                                await fetchActiveReservations();
                                void reloadStorefrontData();
                                showToast('success', `Đã thu hồi giữ chỗ #${res.orderCode}.`);
                              } catch {
                                showToast('error', 'Không thể thu hồi giữ chỗ (có thể phiên đã hết hạn hoặc được xử lý).');
                              }
                            }}
                            className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-rose-50 hover:bg-rose-100 text-rose-700 border border-rose-200 font-bold transition"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                            <span>Thu hồi giữ chỗ (Force Release)</span>
                          </button>
                        ) : (
                          <span className="text-stone-400">Đã xử lý</span>
                        )}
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
