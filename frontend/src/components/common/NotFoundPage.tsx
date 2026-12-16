import React from 'react';
import { Coffee, Compass, Home, Search } from 'lucide-react';
import { useRoastRush } from '../../context/RoastRushContext';

export const NotFoundPage: React.FC = () => {
  const { setActivePage } = useRoastRush();

  return (
    <section className="max-w-xl mx-auto py-16 px-4 text-center space-y-5">
      <div className="w-16 h-16 rounded-2xl bg-amber-50 border border-amber-200 text-amber-800 flex items-center justify-center mx-auto shadow-xs">
        <Coffee className="w-8 h-8" />
      </div>
      <div className="space-y-2">
        <div className="text-xs font-extrabold uppercase tracking-widest text-amber-800">
          Lỗi 404 • Không tìm thấy trang
        </div>
        <h1 className="text-2xl sm:text-3xl font-black text-stone-900">
          Đường dẫn này không tồn tại
        </h1>
        <p className="text-sm text-stone-500">
          Liên kết bạn truy cập có thể đã thay đổi hoặc nhập sai địa chỉ. Hãy chọn một điểm đến bên dưới để tiếp tục trải nghiệm cà phê đặc sản.
        </p>
      </div>

      <div className="flex flex-wrap items-center justify-center gap-3 pt-2">
        <button
          type="button"
          onClick={() => setActivePage('HOME')}
          className="inline-flex items-center gap-2 px-5 py-2.5 rounded-full bg-amber-800 hover:bg-amber-900 text-white text-xs font-bold transition shadow-sm"
        >
          <Home className="w-4 h-4" />
          <span>Về Trang chủ</span>
        </button>
        <button
          type="button"
          onClick={() => setActivePage('CATALOG')}
          className="inline-flex items-center gap-2 px-5 py-2.5 rounded-full bg-white border border-stone-300 hover:border-amber-800 text-stone-800 text-xs font-bold transition"
        >
          <Compass className="w-4 h-4 text-amber-800" />
          <span>Cà phê Đặc sản</span>
        </button>
        <button
          type="button"
          onClick={() => setActivePage('ORDERS')}
          className="inline-flex items-center gap-2 px-5 py-2.5 rounded-full bg-white border border-stone-300 hover:border-amber-800 text-stone-800 text-xs font-bold transition"
        >
          <Search className="w-4 h-4 text-amber-800" />
          <span>Tra cứu đơn hàng</span>
        </button>
      </div>
    </section>
  );
};

