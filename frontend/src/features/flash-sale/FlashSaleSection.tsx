import React, { useEffect, useState } from 'react';
import { Flame, ShoppingBag } from 'lucide-react';
import { useRoastRush } from '../../context/RoastRushContext';
import { formatVnd } from '../../utils/format';
import { FlashSaleItem, FlashSaleStatus } from '../../types/domain.types';

export const FlashSaleCard: React.FC<{ item: FlashSaleItem }> = ({ item }) => {
  const { rushFlashSaleItem, campaign, userFlashSaleQuota } = useRoastRush();
  const [isRushing, setIsRushing] = useState(false);

  const soldCount = item.totalAllocatedStock - item.remainingStock;
  const soldPercent =
    item.totalAllocatedStock > 0
      ? Math.min(100, Math.round((soldCount / item.totalAllocatedStock) * 100))
      : 0;
  const isCampaignActive = campaign.status === FlashSaleStatus.ACTIVE;
  const isQuotaFull = (userFlashSaleQuota[item.id] || 0) >= item.maxPerCustomer;
  const isSoldOut = item.remainingStock <= 0 || !isCampaignActive || isQuotaFull;
  const discountPercent =
    item.originalPriceVnd > 0
      ? Math.round(((item.originalPriceVnd - item.salePriceVnd) / item.originalPriceVnd) * 100)
      : 0;

  return (
    <div className="rounded-2xl bg-white border border-stone-200 hover:border-amber-700/40 hover:shadow-lg transition overflow-hidden flex flex-col justify-between group">
      <div>
        <div className="relative h-56 overflow-hidden bg-stone-100">
          <img
            src={item.thumbnailUrl}
            alt={item.productName}
            className="w-full h-full object-cover group-hover:scale-105 transition duration-500"
          />
          <div className="absolute top-3 left-3 px-2.5 py-1 rounded-full bg-white/95 backdrop-blur text-stone-700 text-[11px] font-semibold shadow-sm">
            Túi 250g • Nguyên hạt
          </div>
          <div className="absolute top-3 right-3 px-2.5 py-1 rounded-full bg-red-600 text-white text-xs font-extrabold shadow-sm">
            -{discountPercent}%
          </div>
        </div>

        <div className="p-5 space-y-3.5">
          <h3 className="text-base font-bold text-stone-900 line-clamp-2 min-h-[3rem]">
            {item.productName}
          </h3>

          <div className="flex items-baseline gap-2.5">
            <span className="text-2xl font-black text-red-600">{formatVnd(item.salePriceVnd)}</span>
            <span className="text-sm text-stone-400 line-through">{formatVnd(item.originalPriceVnd)}</span>
          </div>

          {/* Stock Progress Bar */}
          <div className="space-y-1.5 pt-1">
            <div className="flex justify-between text-xs font-semibold">
              <span className={item.remainingStock <= 5 ? 'text-red-600' : 'text-amber-800'}>
                {isSoldOut ? 'Đã hết suất ưu đãi' : `Còn lại ${item.remainingStock} túi giá sốc`}
              </span>
              <span className="text-stone-400">Đã bán {soldPercent}%</span>
            </div>
            <div className="w-full h-2.5 rounded-full bg-stone-100 overflow-hidden">
              <div
                className={`h-full rounded-full transition-all duration-500 ${
                  isSoldOut ? 'bg-stone-300' : 'bg-gradient-to-r from-red-600 to-amber-500'
                }`}
                style={{ width: `${soldPercent}%` }}
              />
            </div>
          </div>

          <div className="text-[11px] text-stone-500 pt-1">
            Giới hạn ưu đãi: Tối đa {item.maxPerCustomer} túi / khách hàng
          </div>
        </div>
      </div>

      <div className="p-5 pt-0">
        <button
          onClick={async () => {
            if (isSoldOut || isRushing) return;
            setIsRushing(true);
            try {
              await rushFlashSaleItem(item);
            } finally {
              setIsRushing(false);
            }
          }}
          disabled={isSoldOut || isRushing}
          className={`w-full py-3 px-4 rounded-xl font-bold text-sm flex items-center justify-center gap-2 transition ${
            isSoldOut || isRushing
              ? 'bg-stone-100 text-stone-400 cursor-not-allowed'
              : 'bg-red-600 hover:bg-red-700 text-white shadow-sm'
          }`}
        >
          <ShoppingBag className="w-4 h-4" />
          {!isCampaignActive
            ? 'Ngoài khung giờ Flash Sale'
            : isQuotaFull
            ? `Đã đạt giới hạn (${item.maxPerCustomer}/khách)`
            : item.remainingStock <= 0
            ? 'Tạm hết hàng'
            : isRushing
            ? 'Đang giữ suất...'
            : 'Mua ngay giá Flash Sale'}
        </button>
      </div>
    </div>
  );
};

export const FlashSaleSection: React.FC = () => {
  const { campaign, storefrontLoading } = useRoastRush();
  const computeSecondsLeft = () => {
    const endMs = new Date(campaign.endTime).getTime();
    const nowMs = campaign.serverCurrentTime ? new Date(campaign.serverCurrentTime).getTime() : Date.now();
    const diff = Math.floor((endMs - nowMs) / 1000);
    return diff > 0 ? diff : 0;
  };
  const [secondsLeft, setSecondsLeft] = useState<number>(computeSecondsLeft);

  useEffect(() => {
    setSecondsLeft(computeSecondsLeft());
  }, [campaign.id, campaign.endTime, campaign.serverCurrentTime]);

  // Live ticking countdown
  useEffect(() => {
    const interval = setInterval(() => {
      setSecondsLeft((prev) => (prev > 0 ? prev - 1 : 0));
    }, 1000);
    return () => clearInterval(interval);
  }, []);

  const hours = String(Math.floor(secondsLeft / 3600)).padStart(2, '0');
  const mins = String(Math.floor((secondsLeft % 3600) / 60)).padStart(2, '0');
  const secs = String(secondsLeft % 60).padStart(2, '0');

  return (
    <section className="space-y-6">
      <div className="rounded-3xl bg-gradient-to-r from-amber-900 via-amber-800 to-stone-900 text-white p-6 sm:p-8 flex flex-col md:flex-row md:items-center justify-between gap-6">
        <div className="space-y-2 max-w-2xl">
          <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-red-600 text-white text-xs font-bold uppercase tracking-wider">
            <Flame className="w-3.5 h-3.5 fill-white" />
            Khung Giờ Vàng — Số Lượng Có Hạn
          </div>
          <h2 className="text-2xl sm:text-3xl font-black tracking-tight">
            Ưu Đãi Micro-lot Đặc Sản Trong Ngày
          </h2>
          <p className="text-sm text-amber-100/90 leading-relaxed">
            Săn ngay các dòng hạt Panama Geisha và Ethiopia Anaerobic với mức giá ưu đãi đặc biệt. Đơn hàng Flash Sale
            được giữ giá trong 15 phút để bạn hoàn tất thanh toán.
          </p>
        </div>

        <div className="bg-white/10 backdrop-blur border border-white/15 rounded-2xl px-6 py-4 text-center shrink-0">
          <div className="text-xs uppercase tracking-wider text-amber-200">Kết thúc sau</div>
          <div className="text-2xl font-mono font-black text-white mt-1">
            {hours} : {mins} : {secs}
          </div>
        </div>
      </div>

      {storefrontLoading && campaign.items.length === 0 ? (
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          {[0, 1, 2].map((i) => (
            <div key={i} className="h-80 rounded-2xl bg-stone-100 animate-pulse border border-stone-200" />
          ))}
        </div>
      ) : campaign.items.length === 0 ? (
        <div className="rounded-2xl bg-stone-50 border border-stone-200 p-10 text-center space-y-2">
          <p className="text-sm font-bold text-stone-800">Hiện chưa có sản phẩm nào trong khung giờ Flash Sale.</p>
          <p className="text-xs text-stone-500">Vui lòng quay lại ở khung giờ vàng tiếp theo hoặc khám phá Danh mục Đặc sản.</p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          {campaign.items.map((item) => (
            <FlashSaleCard key={item.id} item={item} />
          ))}
        </div>
      )}
    </section>
  );
};
