import React, { useEffect, useState } from 'react';
import {
  CheckCircle2,
  Clock,
  CreditCard,
  RotateCcw,
  Save,
  Settings2,
  ShieldCheck,
  Truck,
} from 'lucide-react';
import { useRoastRush } from '../../../context/RoastRushContext';
import { formatVnd } from '../../../data/mockData';

export const AdminSettingsTab: React.FC = () => {
  const { systemSettings, updateSystemSettings, resetAdminDemoData } = useRoastRush();

  const [ttlMinutes, setTtlMinutes] = useState<number>(systemSettings.reservationTtlMinutes);
  const [freeShipThreshold, setFreeShipThreshold] = useState<number>(
    systemSettings.freeShippingThresholdVnd
  );
  const [savedNotice, setSavedNotice] = useState<string | null>(null);
  const [confirmReset, setConfirmReset] = useState(false);

  useEffect(() => {
    setTtlMinutes(systemSettings.reservationTtlMinutes);
    setFreeShipThreshold(systemSettings.freeShippingThresholdVnd);
  }, [systemSettings]);

  const showNotice = (msg: string) => {
    setSavedNotice(msg);
    setTimeout(() => setSavedNotice(null), 4000);
  };

  const handleSaveRules = (e: React.FormEvent) => {
    e.preventDefault();
    const safeTtl = Math.max(1, Math.min(60, Number(ttlMinutes) || 15));
    const safeThreshold = Math.max(0, Number(freeShipThreshold) || 0);
    updateSystemSettings({
      reservationTtlMinutes: safeTtl,
      freeShippingThresholdVnd: safeThreshold,
    });
    showNotice(
      `Đã lưu cấu hình: TTL giữ chỗ ${safeTtl} phút • Miễn phí vận chuyển từ ${formatVnd(safeThreshold)}.`
    );
  };

  const handleResetDemo = () => {
    if (!confirmReset) {
      setConfirmReset(true);
      setTimeout(() => setConfirmReset(false), 5000);
      return;
    }
    resetAdminDemoData();
    setConfirmReset(false);
    showNotice('Đã khôi phục toàn bộ dữ liệu mẫu mặc định (Khách hàng, Cấu hình & Kho Demo).');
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
              className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-stone-900 hover:bg-amber-800 text-white text-xs font-bold transition-colors shadow-sm"
            >
              <Save className="w-4 h-4" />
              Lưu cấu hình vận hành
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
                onClick={() => {
                  updateSystemSettings({ vnpayEnabled: !systemSettings.vnpayEnabled });
                  showNotice(
                    `Đã ${!systemSettings.vnpayEnabled ? 'bật' : 'tắt'} cổng thanh toán VNPay.`
                  );
                }}
                className={`px-3.5 py-1.5 rounded-full text-xs font-bold transition-colors ${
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
                onClick={() =>
                  updateSystemSettings({ vnpayVerifyHmac: !systemSettings.vnpayVerifyHmac })
                }
                className={`text-xs font-bold px-2.5 py-1 rounded-lg border ${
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
                onClick={() => {
                  updateSystemSettings({ momoEnabled: !systemSettings.momoEnabled });
                  showNotice(
                    `Đã ${!systemSettings.momoEnabled ? 'bật' : 'tắt'} ví điện tử MoMo.`
                  );
                }}
                className={`px-3.5 py-1.5 rounded-full text-xs font-bold transition-colors ${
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
                onClick={() =>
                  updateSystemSettings({ momoVerifyHmac: !systemSettings.momoVerifyHmac })
                }
                className={`text-xs font-bold px-2.5 py-1 rounded-lg border ${
                  systemSettings.momoVerifyHmac
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : 'bg-stone-100 text-stone-500 border-stone-200'
                }`}
              >
                {systemSettings.momoVerifyHmac ? 'Bắt buộc (Strict)' : 'Bỏ qua (Sandbox)'}
              </button>
            </div>
          </div>
        </div>
      </div>

      {/* Card 3: Demo Reset Zone */}
      <div className="bg-white border border-rose-200 rounded-2xl p-6 shadow-sm flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h3 className="text-base font-bold text-stone-900">
            Khôi phục Dữ liệu Mẫu Mặc định (Reset Demo Data)
          </h3>
          <p className="text-xs text-stone-500 mt-1">
            Đưa danh sách 12 khách hàng CRM, cấu hình TTL/Vận chuyển và trạng thái cổng thanh toán về giá trị ban đầu trong LocalStorage.
          </p>
        </div>
        <button
          type="button"
          onClick={handleResetDemo}
          className={`inline-flex items-center gap-2 px-4 py-2.5 rounded-xl text-xs font-bold transition-colors shrink-0 ${
            confirmReset
              ? 'bg-rose-600 hover:bg-rose-700 text-white shadow-sm'
              : 'bg-rose-50 hover:bg-rose-100 text-rose-700 border border-rose-200'
          }`}
        >
          <RotateCcw className="w-4 h-4" />
          {confirmReset ? 'Bấm lần nữa để xác nhận Reset' : 'Khôi phục dữ liệu mẫu mặc định'}
        </button>
      </div>
    </div>
  );
};

