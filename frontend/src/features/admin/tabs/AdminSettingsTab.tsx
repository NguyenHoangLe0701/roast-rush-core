import React, { useEffect, useState } from 'react';
import {
  CheckCircle2,
  Clock,
  CreditCard,
  Save,
  Settings2,
  ShieldCheck,
  Truck,
} from 'lucide-react';
import { useRoastRush } from '../../../context/RoastRushContext';
import { formatVnd } from '../../../utils/format';

export const AdminSettingsTab: React.FC<{ searchKeyword?: string }> = ({ searchKeyword = '' }) => {
  const { systemSettings, updateSystemSettings } = useRoastRush();
  const normalizedKw = searchKeyword.trim().toLowerCase();

  const [ttlMinutes, setTtlMinutes] = useState<number>(systemSettings.reservationTtlMinutes);
  const [freeShipThreshold, setFreeShipThreshold] = useState<number>(
    systemSettings.freeShippingThresholdVnd
  );
  const [savedNotice, setSavedNotice] = useState<string | null>(null);
  const [isSaving, setIsSaving] = useState(false);

  useEffect(() => {
    setTtlMinutes(systemSettings.reservationTtlMinutes);
    setFreeShipThreshold(systemSettings.freeShippingThresholdVnd);
  }, [systemSettings]);

  const showNotice = (msg: string) => {
    setSavedNotice(msg);
    setTimeout(() => setSavedNotice(null), 4000);
  };

  const handleSaveRules = async (e: React.FormEvent) => {
    e.preventDefault();
    if (isSaving) return;
    const safeTtl = Math.max(1, Math.min(60, Number(ttlMinutes) || 15));
    const safeThreshold = Math.max(0, Number(freeShipThreshold) || 0);
    setIsSaving(true);
    try {
      const ok = await updateSystemSettings({
        reservationTtlMinutes: safeTtl,
        freeShippingThresholdVnd: safeThreshold,
      });
      if (ok) {
        showNotice(
          `Đã lưu cấu hình: TTL giữ chỗ ${safeTtl} phút • Miễn phí vận chuyển từ ${formatVnd(safeThreshold)}.`
        );
      }
    } finally {
      setIsSaving(false);
    }
  };

  return (
    <div className="space-y-6">
      {savedNotice && (
        <div className="bg-emerald-50 border border-emerald-200 text-emerald-800 px-4 py-3 rounded-2xl flex items-center gap-2.5 text-sm font-semibold shadow-sm">
          <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
          <span>{savedNotice}</span>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Card 1: Reservation TTL & Free Shipping Rules */}
        <form
          onSubmit={handleSaveRules}
          className="bg-white border border-stone-200 rounded-2xl p-6 shadow-sm flex flex-col justify-between space-y-5"
        >
          <div className="space-y-4">
            <div className="flex items-center gap-3 pb-4 border-b border-stone-100">
              <div className="w-10 h-10 rounded-xl bg-amber-50 text-amber-700 flex items-center justify-center">
                <Settings2 className="w-5 h-5" />
              </div>
              <div>
                <h3 className="text-base font-bold text-stone-900">
                  Cấu hình Phiên Giữ Chỗ &amp; Giao Hàng
                </h3>
                <p className="text-xs text-stone-500">
                  Áp dụng trực tiếp lên luồng Giỏ hàng Flash Sale &amp; tính phí vận chuyển Checkout
                </p>
              </div>
            </div>

            <div>
              <label className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-stone-600 mb-2">
                <Clock className="w-3.5 h-3.5 text-amber-700" />
                Thời gian giữ chỗ Flash Sale (TTL - Phút)
              </label>
              <input
                type="number"
                min={1}
                max={60}
                value={ttlMinutes}
                onChange={(e) => setTtlMinutes(Number(e.target.value))}
                className="w-full px-4 py-2.5 rounded-xl border border-stone-200 bg-stone-50/50 text-sm font-bold text-stone-900 focus:outline-none focus:border-amber-700 focus:bg-white"
              />
              <p className="text-xs text-stone-500 mt-1.5">
                Mặc định Redis Hold: 15 phút. Áp dụng ngay cho các lượt thêm giỏ hàng mới.
              </p>
            </div>

            <div>
              <label className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-stone-600 mb-2">
                <Truck className="w-3.5 h-3.5 text-emerald-700" />
                Ngưỡng miễn phí vận chuyển (VNĐ)
              </label>
              <input
                type="number"
                step={50000}
                min={0}
                value={freeShipThreshold}
                onChange={(e) => setFreeShipThreshold(Number(e.target.value))}
                className="w-full px-4 py-2.5 rounded-xl border border-stone-200 bg-stone-50/50 text-sm font-bold text-stone-900 focus:outline-none focus:border-amber-700 focus:bg-white"
              />
              <p className="text-xs text-stone-500 mt-1.5">
                Hiện tại: Miễn phí ship cho đơn hàng từ{' '}
                <span className="font-bold text-stone-700">{formatVnd(freeShipThreshold)}</span>.
              </p>
            </div>
          </div>

          <div className="pt-2 flex justify-end">
            <button
              type="submit"
              disabled={isSaving}
              className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-stone-900 hover:bg-amber-800 disabled:bg-stone-300 text-white text-xs font-bold transition-colors shadow-sm"
            >
              <Save className="w-4 h-4" />
              {isSaving ? 'Đang lưu...' : 'Lưu cấu hình vận hành'}
            </button>
          </div>
        </form>

        {/* Card 2: Payment Gateways & HMAC Webhook */}
        <div className="bg-white border border-stone-200 rounded-2xl p-6 shadow-sm space-y-5">
          <div className="flex items-center gap-3 pb-4 border-b border-stone-100">
            <div className="w-10 h-10 rounded-xl bg-emerald-50 text-emerald-700 flex items-center justify-center">
              <CreditCard className="w-5 h-5" />
            </div>
            <div>
              <h3 className="text-base font-bold text-stone-900">
                Cổng Thanh Toán &amp; Xác Thực Webhook
              </h3>
              <p className="text-xs text-stone-500">
                Kiểm soát trạng thái tích hợp VNPay, MoMo và chữ ký bảo mật HMAC-SHA512
              </p>
            </div>
          </div>

          {/* VNPay Block */}
          <div className="p-4 rounded-2xl border border-stone-200 bg-stone-50/60 space-y-3">
            <div className="flex items-center justify-between">
              <div>
                <div className="text-sm font-bold text-stone-900">Cổng VNPay QR / ATM</div>
                <div className="text-xs text-stone-500">Thanh toán tức thời qua IPN Webhook</div>
              </div>
              <button
                type="button"
                disabled={isSaving}
                onClick={async () => {
                  setIsSaving(true);
                  try {
                    const next = !systemSettings.vnpayEnabled;
                    const ok = await updateSystemSettings({ vnpayEnabled: next });
                    if (ok) showNotice(`Đã ${next ? 'bật' : 'tắt'} cổng thanh toán VNPay.`);
                  } finally {
                    setIsSaving(false);
                  }
                }}
                className={`px-3.5 py-1.5 rounded-full text-xs font-bold transition-colors disabled:opacity-50 ${
                  systemSettings.vnpayEnabled
                    ? 'bg-emerald-600 text-white'
                    : 'bg-stone-200 text-stone-600'
                }`}
              >
                {systemSettings.vnpayEnabled ? 'Đang bật' : 'Đang tắt'}
              </button>
            </div>
            <div className="flex items-center justify-between pt-2 border-t border-stone-200/70">
              <span className="inline-flex items-center gap-1.5 text-xs font-medium text-stone-700">
                <ShieldCheck className="w-3.5 h-3.5 text-emerald-600" />
                Xác thực chữ ký VNPay HMAC-SHA512
              </span>
              <button
                type="button"
                disabled={isSaving}
                onClick={async () => {
                  setIsSaving(true);
                  try {
                    await updateSystemSettings({ vnpayVerifyHmac: !systemSettings.vnpayVerifyHmac });
                  } finally {
                    setIsSaving(false);
                  }
                }}
                className={`text-xs font-bold px-2.5 py-1 rounded-lg border disabled:opacity-50 ${
                  systemSettings.vnpayVerifyHmac
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : 'bg-stone-100 text-stone-500 border-stone-200'
                }`}
              >
                {systemSettings.vnpayVerifyHmac ? 'Bắt buộc (Strict)' : 'Bỏ qua (Sandbox)'}
              </button>
            </div>
          </div>

          {/* MoMo Block */}
          <div className="p-4 rounded-2xl border border-stone-200 bg-stone-50/60 space-y-3">
            <div className="flex items-center justify-between">
              <div>
                <div className="text-sm font-bold text-stone-900">Ví Điện Tử MoMo Business</div>
                <div className="text-xs text-stone-500">Thanh toán QR động &amp; hoàn tiền tự động</div>
              </div>
              <button
                type="button"
                disabled={isSaving}
                onClick={async () => {
                  setIsSaving(true);
                  try {
                    const next = !systemSettings.momoEnabled;
                    const ok = await updateSystemSettings({ momoEnabled: next });
                    if (ok) showNotice(`Đã ${next ? 'bật' : 'tắt'} ví điện tử MoMo.`);
                  } finally {
                    setIsSaving(false);
                  }
                }}
                className={`px-3.5 py-1.5 rounded-full text-xs font-bold transition-colors disabled:opacity-50 ${
                  systemSettings.momoEnabled
                    ? 'bg-emerald-600 text-white'
                    : 'bg-stone-200 text-stone-600'
                }`}
              >
                {systemSettings.momoEnabled ? 'Đang bật' : 'Đang tắt'}
              </button>
            </div>
            <div className="flex items-center justify-between pt-2 border-t border-stone-200/70">
              <span className="inline-flex items-center gap-1.5 text-xs font-medium text-stone-700">
                <ShieldCheck className="w-3.5 h-3.5 text-emerald-600" />
                Xác thực chữ ký MoMo Signature HMAC-SHA256
              </span>
              <button
                type="button"
                disabled={isSaving}
                onClick={async () => {
                  setIsSaving(true);
                  try {
                    await updateSystemSettings({ momoVerifyHmac: !systemSettings.momoVerifyHmac });
                  } finally {
                    setIsSaving(false);
                  }
                }}
                className={`text-xs font-bold px-2.5 py-1 rounded-lg border disabled:opacity-50 ${
                  systemSettings.momoVerifyHmac
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : 'bg-stone-100 text-stone-500 border-stone-200'
                }`}
              >
                {systemSettings.momoVerifyHmac ? 'Bắt buộc (Strict)' : 'Bỏ qua (Sandbox)'}
              </button>
            </div>
          </div>

          {/* COD & VietQR Blocks */}
          <div className="p-4 rounded-2xl border border-stone-200 bg-stone-50/60 flex items-center justify-between">
            <div>
              <div className="text-sm font-bold text-stone-900">Thanh toán khi nhận hàng (COD)</div>
              <div className="text-xs text-stone-500">
                Cho phép khách đặt đơn thu tiền mặt trực tiếp khi giao hàng
              </div>
            </div>
            <button
              type="button"
              disabled={isSaving}
              onClick={async () => {
                setIsSaving(true);
                try {
                  const next = !(systemSettings.codEnabled !== false);
                  const ok = await updateSystemSettings({ codEnabled: next });
                  if (ok) showNotice(`Đã ${next ? 'bật' : 'tắt'} phương thức thanh toán COD.`);
                } finally {
                  setIsSaving(false);
                }
              }}
              className={`px-3.5 py-1.5 rounded-full text-xs font-bold transition-colors disabled:opacity-50 ${
                systemSettings.codEnabled !== false
                  ? 'bg-emerald-600 text-white'
                  : 'bg-stone-200 text-stone-600'
              }`}
            >
              {systemSettings.codEnabled !== false ? 'Đang bật' : 'Đang tắt'}
            </button>
          </div>

          <div className="p-4 rounded-2xl border border-stone-200 bg-stone-50/60 flex items-center justify-between">
            <div>
              <div className="text-sm font-bold text-stone-900">Chuyển khoản VietQR Tự động</div>
              <div className="text-xs text-stone-500">
                Hiển thị mã QR ngân hàng &amp; đối soát tự động qua SePay/VietQR Webhook
              </div>
            </div>
            <button
              type="button"
              disabled={isSaving}
              onClick={async () => {
                setIsSaving(true);
                try {
                  const next = !(systemSettings.vietqrEnabled !== false);
                  const ok = await updateSystemSettings({ vietqrEnabled: next });
                  if (ok) showNotice(`Đã ${next ? 'bật' : 'tắt'} phương thức chuyển khoản VietQR.`);
                } finally {
                  setIsSaving(false);
                }
              }}
              className={`px-3.5 py-1.5 rounded-full text-xs font-bold transition-colors disabled:opacity-50 ${
                systemSettings.vietqrEnabled !== false
                  ? 'bg-emerald-600 text-white'
                  : 'bg-stone-200 text-stone-600'
              }`}
            >
              {systemSettings.vietqrEnabled !== false ? 'Đang bật' : 'Đang tắt'}
            </button>
          </div>
          {normalizedKw && (
            <div className="text-[11px] text-amber-800 bg-amber-50 border border-amber-200 rounded-xl px-3 py-2">
              Đang lọc gợi ý cấu hình theo từ khóa: <strong>{searchKeyword}</strong>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

