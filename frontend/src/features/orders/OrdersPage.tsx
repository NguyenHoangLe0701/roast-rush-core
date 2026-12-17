import React, { useEffect, useState } from 'react';
import axios from 'axios';
import {
  Award,
  CheckCircle2,
  Coffee,
  CreditCard,
  FileText,
  Flame,
  Package,
  Printer,
  QrCode,
  RotateCcw,
  Search,
  Star,
  Truck,
  X,
  XCircle,
} from 'lucide-react';
import { useRoastRush } from '../../context/RoastRushContext';
import { formatVnd } from '../../utils/format';
import { Order, OrderStatus } from '../../types/domain.types';
import { storefrontApi, VnPayReturnResultDto } from '../storefront/api/storefront.api';
import { PaginationBar } from '../../components/common/PaginationBar';

const ORDER_STEPS: Array<{ status: OrderStatus; label: string }> = [
  { status: OrderStatus.PAID, label: 'Đã thanh toán' },
  { status: OrderStatus.ROASTING_PACKING, label: 'Đang rang & Đóng gói' },
  { status: OrderStatus.SHIPPING, label: 'Đang giao hàng' },
  { status: OrderStatus.DELIVERED, label: 'Giao thành công' },
];

const getStepIndex = (status: OrderStatus): number => {
  if (status === OrderStatus.PAID) return 0;
  if (status === OrderStatus.ROASTING_PACKING) return 1;
  if (status === OrderStatus.SHIPPING) return 2;
  if (status === OrderStatus.DELIVERED) return 3;
  return -1;
};

export const OrdersPage: React.FC = () => {
  const {
    currentUser,
    orderHistory,
    products,
    openProductDetail,
    setActivePage,
    cancelOrderByCustomer,
    reorderFromOrder,
    refreshCustomersFromBackend,
    completePaidCheckout,
    resumeOrderPayment,
    showToast,
  } = useRoastRush();
  const [orderSearch, setOrderSearch] = useState('');
  const [orderPage, setOrderPage] = useState(0);
  const orderPageSize = 5;
  const [confirmCancelOrder, setConfirmCancelOrder] = useState<Order | null>(null);
  const [isCancellingOrder, setIsCancellingOrder] = useState(false);
  const [resumingOrderCode, setResumingOrderCode] = useState<string | null>(null);
  const [invoiceOrder, setInvoiceOrder] = useState<Order | null>(null);

  // Public Order Lookup by orderCode + phone
  const [showPublicTracker, setShowPublicTracker] = useState(false);
  const [trackCode, setTrackCode] = useState('');
  const [trackPhone, setTrackPhone] = useState('');
  const [isTrackingOrder, setIsTrackingOrder] = useState(false);
  const [trackedOrder, setTrackedOrder] = useState<Order | null>(null);
  const [trackError, setTrackError] = useState<string | null>(null);

  // VNPay v2.1.0 Return URL verification banner
  const [vnpayReturnResult, setVnpayReturnResult] = useState<VnPayReturnResultDto | null>(null);

  useEffect(() => {
    if (typeof window === 'undefined') return;
    const params = new URLSearchParams(window.location.search);
    if (!params.has('vnp_TxnRef') || !params.has('vnp_SecureHash')) {
      return;
    }
    const verify = async () => {
      try {
        const res = await storefrontApi.verifyVnPayReturnApi(window.location.search);
        if (res.success && res.data) {
          setVnpayReturnResult(res.data);
          if (res.data.success) {
            await completePaidCheckout(res.data.orderCode || params.get('vnp_TxnRef') || '', 'PAID');
          } else {
            await refreshCustomersFromBackend();
            showToast('error', res.data.message);
          }
        }
      } catch {
        showToast('error', 'Không thể xác thực kết quả trả về từ cổng VNPay.');
      } finally {
        window.history.replaceState({}, '', '/orders');
      }
    };
    void verify();
  }, []);

  const handlePublicTrack = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!trackCode.trim() || !trackPhone.trim() || isTrackingOrder) return;
    setIsTrackingOrder(true);
    setTrackError(null);
    try {
      const res = await storefrontApi.trackPublicOrderApi(trackCode.trim(), trackPhone.trim());
      if (res.success && res.data) {
        setTrackedOrder(res.data);
      } else {
        setTrackedOrder(null);
        setTrackError('Không tìm thấy đơn hàng khớp với mã đơn và số điện thoại đã nhập.');
      }
    } catch (err) {
      let msg = 'Không tìm thấy đơn hàng khớp với mã đơn và số điện thoại đã nhập.';
      if (axios.isAxiosError(err) && err.response?.data?.message) {
        msg = String(err.response.data.message);
      }
      setTrackedOrder(null);
      setTrackError(msg);
    } finally {
      setIsTrackingOrder(false);
    }
  };

  const renderOrderCard = (order: Order, isPublicView = false) => {
    const isCancelled =
      order.status === OrderStatus.CANCELLED ||
      order.status === OrderStatus.EXPIRED ||
      order.status === OrderStatus.REFUNDED;
    const canCancel =
      !isPublicView &&
      (order.status === OrderStatus.PAID || order.status === OrderStatus.PENDING_PAYMENT);
    const canResumePay = !isPublicView && order.status === OrderStatus.PENDING_PAYMENT;
    const canReview = !isPublicView && order.status === OrderStatus.DELIVERED;
    const currentStepIdx = getStepIndex(order.status);

    const handleResumePay = async () => {
      if (resumingOrderCode) return;
      setResumingOrderCode(order.orderCode);
      try {
        const session = await resumeOrderPayment(order);
        if (session && !session.payment.codConfirmed) {
          if (session.payment.paymentUrl) {
            window.open(session.payment.paymentUrl, '_blank', 'noopener,noreferrer');
            showToast('success', `Đã mở cổng thanh toán cho đơn #${order.orderCode}.`);
          } else if (session.payment.transferContent) {
            showToast(
              'success',
              `Chuyển khoản ${formatVnd(session.payment.amountVnd)} tới ${session.payment.bankName} ${session.payment.accountNo} (Nội dung: ${session.payment.transferContent}).`
            );
          }
        }
      } finally {
        setResumingOrderCode(null);
      }
    };

    const handleJumpToReview = () => {
      const firstItem = order.items[0];
      const matched = products.find(
        (p) =>
          p.name === firstItem?.productName ||
          p.skus.some((s) => s.skuCode === firstItem?.skuCode || s.id === firstItem?.skuId)
      );
      if (matched) {
        openProductDetail(matched);
      } else {
        setActivePage('CATALOG');
      }
    };

    return (
      <div
        key={order.id}
        className="rounded-2xl bg-white border border-stone-200 p-6 space-y-5 shadow-sm"
      >
        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-stone-100 pb-3">
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-xs text-stone-500">Mã đơn hàng:</span>
            <span className="font-mono font-bold text-stone-900 text-sm">{order.orderCode}</span>
            {order.paymentMethod && (
              <span className="px-2 py-0.5 rounded-md bg-stone-100 text-stone-700 border border-stone-200 text-[10px] font-extrabold">
                {order.paymentMethod}
              </span>
            )}
            <span className="text-stone-300">•</span>
            <span className="text-xs text-stone-500">
              {new Date(order.createdAt).toLocaleString('vi-VN')}
            </span>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => setInvoiceOrder(order)}
              className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-amber-50 hover:bg-amber-100 text-amber-900 border border-amber-200 text-xs font-bold transition"
            >
              <FileText className="w-3.5 h-3.5" />
              <span>Hóa đơn &amp; Chứng nhận rang</span>
            </button>

            <button
              type="button"
              onClick={() => reorderFromOrder(order)}
              className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-stone-900 hover:bg-amber-800 text-white text-xs font-bold transition"
            >
              <RotateCcw className="w-3 h-3" />
              <span>Mua lại</span>
            </button>

            <span
              className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold border ${
                isCancelled
                  ? 'bg-rose-50 text-rose-700 border-rose-200'
                  : 'bg-emerald-50 text-emerald-700 border-emerald-200'
              }`}
            >
              {isCancelled ? (
                <XCircle className="w-3.5 h-3.5" />
              ) : (
                <CheckCircle2 className="w-3.5 h-3.5" />
              )}
              <span>{order.status}</span>
            </span>

            {canResumePay && (
              <button
                type="button"
                disabled={resumingOrderCode === order.orderCode}
                onClick={() => void handleResumePay()}
                className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-amber-800 hover:bg-amber-900 disabled:opacity-50 text-white text-xs font-bold transition"
              >
                <CreditCard className="w-3 h-3" />
                <span>{resumingOrderCode === order.orderCode ? 'Đang mở...' : 'Thanh toán ngay'}</span>
              </button>
            )}

            {canReview && (
              <button
                type="button"
                onClick={handleJumpToReview}
                className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-amber-50 hover:bg-amber-100 text-amber-900 border border-amber-300 text-xs font-bold transition"
              >
                <Star className="w-3 h-3 fill-amber-500 text-amber-500" />
                <span>Đánh giá</span>
              </button>
            )}

            {canCancel && (
              <button
                type="button"
                onClick={() => setConfirmCancelOrder(order)}
                className="text-xs px-3 py-1 rounded-full bg-stone-100 hover:bg-rose-50 text-stone-600 hover:text-rose-600 font-semibold transition"
              >
                Hủy đơn
              </button>
            )}
          </div>
        </div>

        {/* 4-Step Order Tracking Stepper */}
        {!isCancelled && currentStepIdx >= 0 && (
          <div className="py-3 px-4 rounded-xl bg-stone-50 border border-stone-200/80">
            <div className="grid grid-cols-4 gap-2">
              {ORDER_STEPS.map((step, idx) => {
                const isDone = idx <= currentStepIdx;
                const isCurrent = idx === currentStepIdx;
                return (
                  <div
                    key={step.status}
                    className="flex flex-col items-center text-center space-y-1.5"
                  >
                    <div
                      className={`w-7 h-7 rounded-full flex items-center justify-center text-xs font-bold transition ${
                        isDone
                          ? 'bg-amber-800 text-white shadow-sm'
                          : 'bg-stone-200 text-stone-500'
                      }`}
                    >
                      {idx === 1 ? (
                        <Flame className="w-3.5 h-3.5" />
                      ) : idx === 2 ? (
                        <Truck className="w-3.5 h-3.5" />
                      ) : (
                        idx + 1
                      )}
                    </div>
                    <span
                      className={`text-[11px] leading-tight ${
                        isCurrent
                          ? 'font-extrabold text-amber-900'
                          : isDone
                          ? 'font-semibold text-stone-800'
                          : 'text-stone-400'
                      }`}
                    >
                      {step.label}
                    </span>
                  </div>
                );
              })}
            </div>
          </div>
        )}

        <div className="divide-y divide-stone-100">
          {order.items.map((item) => (
            <div key={item.id} className="py-3 flex items-center justify-between text-sm">
              <div>
                <div className="font-bold text-stone-900">{item.productName}</div>
                <div className="text-xs text-stone-500">
                  Túi {item.weightGrams}g • Cỡ xay: {item.grindOption} • Số lượng: x{item.quantity}
                </div>
              </div>
              <div className="font-semibold text-stone-900">{formatVnd(item.subtotalVnd)}</div>
            </div>
          ))}
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 pt-3 border-t border-stone-100">
          <div className="text-xs text-stone-500">
            Giao đến: <strong className="text-stone-700">{order.shippingAddress.recipientName}</strong> (
            {order.shippingAddress.recipientPhone}) — {order.shippingAddress.streetAddress}
          </div>
          <div className="text-right">
            {order.discountAmountVnd > 0 && (
              <div className="text-xs text-emerald-700 font-semibold">
                Đã giảm Voucher: -{formatVnd(order.discountAmountVnd)}
              </div>
            )}
            <div className="text-base font-black text-amber-800">
              Tổng thanh toán: {formatVnd(order.totalPayableVnd)}
            </div>
          </div>
        </div>
      </div>
    );
  };

  const publicLookupPanel = (
    <div className="rounded-2xl bg-white border border-stone-200 p-6 shadow-sm space-y-4">
      <div>
        <h2 className="text-base font-extrabold text-stone-900">
          Tra cứu đơn hàng nhanh (Mã đơn + Số điện thoại)
        </h2>
        <p className="text-xs text-stone-500 mt-0.5">
          Không cần đăng nhập — nhập chính xác Mã đơn hàng (VD: RR-XXXXXX) và SĐT người nhận để kiểm tra tiến độ
        </p>
      </div>

      <form onSubmit={(e) => void handlePublicTrack(e)} className="grid grid-cols-1 sm:grid-cols-12 gap-3">
        <input
          type="text"
          required
          value={trackCode}
          onChange={(e) => setTrackCode(e.target.value)}
          placeholder="Mã đơn hàng (VD: RR-8A2C1B)"
          className="sm:col-span-5 px-3.5 py-2.5 rounded-xl border border-stone-300 text-xs text-stone-900 uppercase focus:outline-none focus:border-amber-800"
        />
        <input
          type="tel"
          required
          value={trackPhone}
          onChange={(e) => setTrackPhone(e.target.value)}
          placeholder="Số điện thoại đặt hàng (VD: 0908123456)"
          className="sm:col-span-5 px-3.5 py-2.5 rounded-xl border border-stone-300 text-xs text-stone-900 focus:outline-none focus:border-amber-800"
        />
        <button
          type="submit"
          disabled={isTrackingOrder}
          className="sm:col-span-2 py-2.5 px-4 rounded-xl bg-amber-800 hover:bg-amber-900 disabled:bg-stone-300 text-white text-xs font-bold transition"
        >
          {isTrackingOrder ? 'Đang tìm...' : 'Tra cứu'}
        </button>
      </form>

      {trackError && (
        <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs font-semibold text-rose-700">
          {trackError}
        </div>
      )}

      {trackedOrder && <div className="pt-2">{renderOrderCard(trackedOrder, true)}</div>}
    </div>
  );

  if (!currentUser) {
    return (
      <section className="max-w-4xl mx-auto space-y-6">
        {vnpayReturnResult && (
          <div
            className={`p-4 rounded-2xl border text-xs font-semibold flex items-center justify-between gap-3 ${
              vnpayReturnResult.success
                ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
                : 'bg-rose-50 border-rose-200 text-rose-700'
            }`}
          >
            <span>{vnpayReturnResult.message}</span>
            <button onClick={() => setVnpayReturnResult(null)} className="font-bold underline">
              Đóng
            </button>
          </div>
        )}

        {publicLookupPanel}

        <div className="rounded-2xl bg-stone-50 border border-stone-200 p-6 flex flex-col sm:flex-row items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="w-11 h-11 rounded-full bg-amber-100 text-amber-800 flex items-center justify-center shrink-0">
              <Package className="w-5 h-5" />
            </div>
            <div>
              <h2 className="text-sm font-bold text-stone-900">Bạn có tài khoản thành viên RoastRush?</h2>
              <p className="text-xs text-stone-500">
                Đăng nhập để tự động xem toàn bộ lịch sử đơn hàng, sổ địa chỉ và mua lại chỉ với 1 chạm.
              </p>
            </div>
          </div>
          <button
            onClick={() => setActivePage('LOGIN')}
            className="px-6 py-2.5 rounded-full bg-stone-900 hover:bg-amber-800 text-white font-bold text-xs transition shrink-0"
          >
            Đăng nhập ngay
          </button>
        </div>
      </section>
    );
  }

  const myOrders = orderHistory.filter((o) => o.userId === currentUser.id);

  const filtered = myOrders.filter(
    (o) =>
      o.orderCode.toLowerCase().includes(orderSearch.toLowerCase()) ||
      o.shippingAddress.recipientPhone.includes(orderSearch)
  );
  const totalOrderPages = Math.max(1, Math.ceil(filtered.length / orderPageSize));
  const safeOrderPage = Math.min(orderPage, totalOrderPages - 1);
  const pagedOrders = filtered.slice(
    safeOrderPage * orderPageSize,
    safeOrderPage * orderPageSize + orderPageSize
  );

  if (myOrders.length === 0) {
    return (
      <section className="max-w-4xl mx-auto space-y-6">
        {vnpayReturnResult && (
          <div
            className={`p-4 rounded-2xl border text-xs font-semibold flex items-center justify-between gap-3 ${
              vnpayReturnResult.success
                ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
                : 'bg-rose-50 border-rose-200 text-rose-700'
            }`}
          >
            <span>{vnpayReturnResult.message}</span>
            <button onClick={() => setVnpayReturnResult(null)} className="font-bold underline">
              Đóng
            </button>
          </div>
        )}

        {publicLookupPanel}

        <div className="max-w-xl mx-auto text-center py-10 space-y-4">
          <div className="w-16 h-16 rounded-full bg-stone-100 text-stone-400 flex items-center justify-center mx-auto">
            <Package className="w-8 h-8" />
          </div>
          <h2 className="text-xl font-bold text-stone-900">Tài khoản chưa có đơn hàng nào</h2>
          <p className="text-sm text-stone-500">
            Các đơn hàng Cà phê Đặc sản bạn đã đặt sẽ được hiển thị chi tiết tại đây.
          </p>
          <button
            onClick={() => setActivePage('HOME')}
            className="px-5 py-2.5 rounded-full bg-amber-800 hover:bg-amber-900 text-white font-bold text-xs transition"
          >
            Tiếp tục mua sắm
          </button>
        </div>
      </section>
    );
  }

  return (
    <>
      <section className="max-w-4xl mx-auto space-y-6">
        {vnpayReturnResult && (
          <div
            className={`p-4 rounded-2xl border text-xs font-semibold flex items-center justify-between gap-3 ${
              vnpayReturnResult.success
                ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
                : 'bg-rose-50 border-rose-200 text-rose-700'
            }`}
          >
            <span>{vnpayReturnResult.message}</span>
            <button onClick={() => setVnpayReturnResult(null)} className="font-bold underline">
              Đóng
            </button>
          </div>
        )}

        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-2xl font-black text-stone-900">Tra Cứu &amp; Lịch Sử Đơn Hàng</h1>
            <p className="text-sm text-stone-500 mt-1">
              Theo dõi trực tiếp tiến độ rang xay, xem hóa đơn và chứng nhận mẻ rang SCA 85+
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => setShowPublicTracker((v) => !v)}
              className="px-3.5 py-2 rounded-xl border border-stone-300 bg-white hover:border-amber-800 text-xs font-bold text-stone-700 transition"
            >
              {showPublicTracker ? 'Ẩn tra cứu công khai' : 'Tra cứu mã đơn khác'}
            </button>
            <div className="relative w-full sm:w-56">
              <Search className="w-4 h-4 text-stone-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
              <input
                type="text"
                value={orderSearch}
                onChange={(e) => setOrderSearch(e.target.value)}
                placeholder="Lọc mã đơn, SĐT..."
                className="w-full pl-9 pr-3.5 py-2 rounded-xl border border-stone-300 text-xs text-stone-800 focus:outline-none focus:border-amber-800"
              />
            </div>
          </div>
        </div>

        {showPublicTracker && publicLookupPanel}

        {filtered.length === 0 ? (
          <div className="rounded-2xl border border-dashed border-stone-300 bg-white p-10 text-center space-y-2">
            <p className="text-sm font-bold text-stone-800">Không tìm thấy đơn hàng khớp với "{orderSearch}"</p>
            <p className="text-xs text-stone-500">Thử kiểm tra lại mã đơn hàng hoặc số điện thoại nhận hàng.</p>
          </div>
        ) : (
          <>
            <div className="space-y-5">{pagedOrders.map((order) => renderOrderCard(order, false))}</div>
            {filtered.length > orderPageSize && (
              <PaginationBar
                page={safeOrderPage}
                totalElements={filtered.length}
                size={orderPageSize}
                onPageChange={setOrderPage}
              />
            )}
          </>
        )}
      </section>

      {/* =====================================================================
          PRINTABLE ORDER INVOICE & ROAST CERTIFICATE MODAL (Task 3.2)
      ===================================================================== */}
      {invoiceOrder && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
          <div
            onClick={() => setInvoiceOrder(null)}
            className="fixed inset-0 bg-stone-900/50 backdrop-blur-sm"
          />

          <div className="relative z-10 w-full max-w-lg rounded-3xl bg-white border border-stone-200 shadow-2xl p-6 sm:p-8 space-y-5 text-xs">
            <div className="flex items-start justify-between border-b border-stone-200 pb-4">
              <div className="flex items-center gap-2.5">
                <div className="w-9 h-9 rounded-xl bg-amber-800 text-white flex items-center justify-center">
                  <Coffee className="w-5 h-5" />
                </div>
                <div>
                  <div className="text-sm font-black text-stone-900">ROASTRUSH SPECIALTY ROASTERY</div>
                  <div className="text-[11px] text-amber-800 font-bold">
                    PHIẾU HÓA ĐƠN & CHỨNG NHẬN MẺ RANG SCA 85+
                  </div>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setInvoiceOrder(null)}
                className="p-1 rounded-lg text-stone-400 hover:text-stone-700"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="grid grid-cols-2 gap-3 p-3.5 rounded-2xl bg-stone-50 border border-stone-200">
              <div>
                <span className="text-stone-400 block">Mã hóa đơn:</span>
                <span className="font-mono font-bold text-stone-900 text-sm">
                  #{invoiceOrder.orderCode}
                </span>
              </div>
              <div>
                <span className="text-stone-400 block">Ngày rang & đóng gói:</span>
                <span className="font-bold text-stone-900">
                  {new Date(invoiceOrder.createdAt).toLocaleDateString('vi-VN')}
                </span>
              </div>
              <div className="col-span-2 pt-1 border-t border-stone-200/70">
                <span className="text-stone-400">Khách hàng: </span>
                <strong className="text-stone-900">
                  {invoiceOrder.shippingAddress.recipientName} ({invoiceOrder.shippingAddress.recipientPhone})
                </strong>
                <div className="text-stone-500 mt-0.5">{invoiceOrder.shippingAddress.streetAddress}</div>
              </div>
            </div>

            <div className="divide-y divide-stone-100">
              {invoiceOrder.items.map((item) => (
                <div key={item.id} className="py-2.5 flex items-center justify-between">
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

            <div className="p-3.5 rounded-2xl bg-amber-50/70 border border-amber-200 flex items-center justify-between">
              <div className="space-y-0.5">
                <div className="font-bold text-amber-950 flex items-center gap-1.5">
                  <Award className="w-4 h-4 text-amber-800" />
                  <span>Chứng nhận Rang mộc Micro-batch SCA 85+</span>
                </div>
                <div className="text-[11px] text-stone-600">
                  Mã đối soát đơn: <strong className="font-mono">{invoiceOrder.orderCode}</strong>
                  {invoiceOrder.paymentMethod ? ` • Phương thức: ${invoiceOrder.paymentMethod}` : ''}
                </div>
              </div>
              <QrCode className="w-9 h-9 text-amber-900 shrink-0" />
            </div>

            <div className="space-y-1.5 pt-2 border-t border-stone-200 text-xs">
              <div className="flex justify-between text-stone-500">
                <span>Tạm tính sản phẩm</span>
                <span className="font-semibold text-stone-800">{formatVnd(invoiceOrder.subtotalAmountVnd)}</span>
              </div>
              <div className="flex justify-between text-stone-500">
                <span>Phí vận chuyển</span>
                <span className="font-semibold text-stone-800">{formatVnd(invoiceOrder.shippingFeeVnd)}</span>
              </div>
              {invoiceOrder.discountAmountVnd > 0 && (
                <div className="flex justify-between text-emerald-700">
                  <span>Giảm giá ưu đãi</span>
                  <span className="font-semibold">-{formatVnd(invoiceOrder.discountAmountVnd)}</span>
                </div>
              )}
              <div className="flex items-center justify-between pt-2 border-t border-stone-100">
                <div>
                  <span className="text-stone-500 block">Tổng thanh toán:</span>
                  <span className="text-lg font-black text-amber-800">
                    {formatVnd(invoiceOrder.totalPayableVnd)}
                  </span>
                </div>

                <button
                  type="button"
                  onClick={() => window.print()}
                  className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-stone-900 hover:bg-amber-800 text-white font-bold transition"
                >
                  <Printer className="w-4 h-4" />
                  <span>In phiếu hóa đơn</span>
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Cancel Order Confirmation Modal */}
      {confirmCancelOrder && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
          <div
            onClick={() => !isCancellingOrder && setConfirmCancelOrder(null)}
            className="fixed inset-0 bg-stone-900/50 backdrop-blur-sm"
          />
          <div className="relative z-10 w-full max-w-md rounded-2xl bg-white border border-stone-200 shadow-2xl p-6 space-y-4">
            <h3 className="text-base font-black text-stone-900">
              Xác nhận hủy đơn #{confirmCancelOrder.orderCode}?
            </h3>
            <p className="text-xs text-stone-600 leading-relaxed">
              Thao tác này sẽ hủy đơn hàng và hoàn trả lại tồn kho về hệ thống.
              {confirmCancelOrder.status === OrderStatus.PAID &&
                ' Nếu đơn đã thanh toán, vui lòng liên hệ CSKH/Admin để xử lý hoàn tiền giao dịch.'}
            </p>
            <div className="flex items-center justify-end gap-2 pt-2">
              <button
                type="button"
                disabled={isCancellingOrder}
                onClick={() => setConfirmCancelOrder(null)}
                className="px-4 py-2 rounded-xl border border-stone-200 text-xs font-bold text-stone-700 hover:bg-stone-50"
              >
                Giữ lại đơn
              </button>
              <button
                type="button"
                disabled={isCancellingOrder}
                onClick={async () => {
                  setIsCancellingOrder(true);
                  try {
                    await cancelOrderByCustomer(confirmCancelOrder.id);
                    setConfirmCancelOrder(null);
                  } finally {
                    setIsCancellingOrder(false);
                  }
                }}
                className="px-4 py-2 rounded-xl bg-rose-600 hover:bg-rose-700 disabled:opacity-50 text-white text-xs font-bold"
              >
                {isCancellingOrder ? 'Đang hủy...' : 'Xác nhận hủy đơn'}
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  );
};
