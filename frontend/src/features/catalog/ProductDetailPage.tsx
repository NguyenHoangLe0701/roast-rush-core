import React, { useEffect, useState } from 'react';
import {
  ArrowLeft,
  Award,
  CheckCircle2,
  Coffee,
  Minus,
  Plus,
  ShieldCheck,
  ShoppingBag,
  Truck,
} from 'lucide-react';
import { CustomerReview, useRoastRush } from '../../context/RoastRushContext';
import { formatVnd } from '../../utils/format';
import { GrindOption } from '../../types/domain.types';
import { CustomDropdown, DropdownOption } from '../../components/common/CustomDropdown';
import { GRIND_DROPDOWN_OPTIONS } from './CatalogSection';
import { storefrontApi } from '../storefront/api/storefront.api';

const RATING_DROPDOWN_OPTIONS: DropdownOption<number>[] = [
  { value: 5, label: '★★★★★ (5/5 - Xuất sắc)' },
  { value: 4, label: '★★★★☆ (4/5 - Rất ngon)' },
  { value: 3, label: '★★★☆☆ (3/5 - Khá)' },
  { value: 2, label: '★★☆☆☆ (2/5 - Trung bình)' },
  { value: 1, label: '★☆☆☆☆ (1/5 - Chưa hài lòng)' },
];

export const ProductDetailPage: React.FC = () => {
  const {
    currentUser,
    selectedProduct,
    storefrontLoading,
    setActivePage,
    selectedGrind,
    setGrindForProduct,
    addCatalogProductToCart,
    products,
    openProductDetail,
    addProductReview,
  } = useRoastRush();

  const [quantity, setQuantity] = useState(1);
  const [selectedSkuId, setSelectedSkuId] = useState<string>(selectedProduct?.skus[0]?.id || '');
  const [brewCups, setBrewCups] = useState<number>(2);
  const [brewMode, setBrewMode] = useState<'V60' | 'ESPRESSO' | 'COLD_BREW'>('V60');
  const [reviewRating, setReviewRating] = useState<number>(5);
  const [reviewBrewMethod, setReviewBrewMethod] = useState<string>('Pour Over V60');
  const [reviewComment, setReviewComment] = useState<string>('');
  const [productReviews, setProductReviews] = useState<CustomerReview[]>([]);
  const [isLoadingReviews, setIsLoadingReviews] = useState(false);
  const [isSubmittingReview, setIsSubmittingReview] = useState(false);

  useEffect(() => {
    if (!selectedProduct) return;
    setSelectedSkuId(selectedProduct.skus[0]?.id || '');
    setQuantity(1);
    let cancelled = false;
    setIsLoadingReviews(true);
    storefrontApi
      .getProductReviewsApi(selectedProduct.id)
      .then((res) => {
        if (!cancelled && res.success && Array.isArray(res.data)) {
          setProductReviews(
            res.data.map((r) => ({
              id: r.id,
              productId: r.productId,
              authorName: r.authorName,
              rating: r.rating,
              brewMethod: r.brewMethod,
              comment: r.comment,
              createdAt: r.createdAt,
              verifiedPurchase: r.verifiedPurchase,
            }))
          );
        }
      })
      .catch(() => {
        if (!cancelled) setProductReviews([]);
      })
      .finally(() => {
        if (!cancelled) setIsLoadingReviews(false);
      });
    return () => {
      cancelled = true;
    };
  }, [selectedProduct?.id]);

  if (!selectedProduct) {
    if (storefrontLoading) {
      return (
        <div className="max-w-4xl mx-auto py-16 text-center space-y-3">
          <div className="w-8 h-8 border-2 border-amber-800 border-t-transparent rounded-full animate-spin mx-auto" />
          <p className="text-xs font-semibold text-stone-500">Đang tải thông tin sản phẩm...</p>
        </div>
      );
    }
    return (
      <div className="text-center py-16 space-y-4">
        <p className="text-stone-500">Không tìm thấy thông tin sản phẩm.</p>
        <button
          onClick={() => setActivePage('CATALOG')}
          className="px-5 py-2.5 rounded-full bg-amber-800 text-white text-xs font-bold"
        >
          Quay lại danh mục
        </button>
      </div>
    );
  }

  const sku =
    selectedProduct.skus.find((s) => s.id === selectedSkuId) || selectedProduct.skus[0];
  const meta = selectedProduct.coffeeMetadata;
  const currentGrind = selectedGrind[selectedProduct.id] || GrindOption.WHOLE_BEAN;
  const isOutOfStock = !sku || sku.availableStock <= 0 || selectedProduct.active === false;
  const calculatedUnitPrice = sku?.basePriceVnd ?? 0;

  const relatedProducts = products
    .filter((p) => p.id !== selectedProduct.id && p.active !== false)
    .slice(0, 3);
  const averageRating =
    productReviews.length > 0
      ? (productReviews.reduce((s, r) => s + r.rating, 0) / productReviews.length).toFixed(1)
      : null;

  const handleBuyNow = () => {
    if (isOutOfStock) return;
    addCatalogProductToCart(selectedProduct, quantity, sku.weightGrams, sku);
    setActivePage('CHECKOUT');
  };

  return (
    <div className="space-y-12">
      {/* Back Breadcrumb */}
      <div className="flex items-center justify-between">
        <button
          onClick={() => setActivePage('CATALOG')}
          className="inline-flex items-center gap-2 text-xs font-bold text-stone-600 hover:text-amber-800 transition"
        >
          <ArrowLeft className="w-4 h-4" />
          <span>Quay lại Bộ sưu tập Cà phê Đặc sản</span>
        </button>

        <div className="text-xs text-stone-400">
          Mã SKU: <span className="font-mono text-stone-700 font-semibold">{sku.skuCode}</span>
        </div>
      </div>

      {/* Main Product Showcase */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-10 bg-white rounded-3xl border border-stone-200 p-6 sm:p-10 shadow-sm">
        {/* Left Image Column */}
        <div className="lg:col-span-5 space-y-4">
          <div className="aspect-square rounded-2xl overflow-hidden bg-stone-100 border border-stone-200 relative">
            <img
              src={selectedProduct.thumbnailUrl}
              alt={selectedProduct.name}
              className="w-full h-full object-cover"
            />
            <div className="absolute top-4 left-4 px-3 py-1.5 rounded-full bg-white/95 text-amber-900 text-xs font-extrabold flex items-center gap-1.5 shadow">
              <Award className="w-4 h-4 text-amber-700" />
              <span>SCA Cupping Score: {meta.cuppingScore}</span>
            </div>
          </div>

          <div className="grid grid-cols-3 gap-3 text-center">
            <div className="p-3 rounded-xl bg-stone-50 border border-stone-200">
              <div className="text-[11px] text-stone-500">Mức độ rang</div>
              <div className="text-xs font-bold text-stone-900 mt-0.5">{meta.roastLevel}</div>
            </div>
            <div className="p-3 rounded-xl bg-stone-50 border border-stone-200">
              <div className="text-[11px] text-stone-500">Sơ chế</div>
              <div className="text-xs font-bold text-stone-900 mt-0.5">{meta.processMethod}</div>
            </div>
            <div className="p-3 rounded-xl bg-stone-50 border border-stone-200">
              <div className="text-[11px] text-stone-500">Độ cao trồng</div>
              <div className="text-xs font-bold text-stone-900 mt-0.5">{meta.altitudeMasl}</div>
            </div>
          </div>
        </div>

        {/* Right Product Details & Controls */}
        <div className="lg:col-span-7 flex flex-col justify-between space-y-6">
          <div className="space-y-4">
            <div className="flex flex-wrap items-center gap-2 text-xs font-bold uppercase tracking-wider text-amber-800">
              <span>{meta.originCountry}</span>
              <span>•</span>
              <span>{meta.region}</span>
              <span>•</span>
              <span>Giống hạt: {meta.varietal}</span>
            </div>

            <h1 className="text-2xl sm:text-3xl font-black text-stone-900 leading-tight">
              {selectedProduct.name}
            </h1>

            <div className="flex items-baseline gap-3">
              <span className="text-3xl font-black text-amber-800">
                {formatVnd(calculatedUnitPrice)}
              </span>
              <span
                className={`text-xs font-medium ${
                  isOutOfStock ? 'text-rose-600 font-bold' : 'text-stone-500'
                }`}
              >
                / Túi {sku.weightGrams}g (
                {isOutOfStock ? 'Hết hàng' : `Còn ${sku.availableStock} túi trong kho`})
              </span>
            </div>

            <p className="text-sm text-stone-600 leading-relaxed">{selectedProduct.shortDescription}</p>

            <div className="p-4 rounded-2xl bg-amber-50/70 border border-amber-200/80 space-y-2">
              <div className="text-xs font-bold text-amber-950 flex items-center gap-1.5">
                <Coffee className="w-4 h-4 text-amber-800" />
                <span>Tầng hương vị đặc trưng (Tasting Notes):</span>
              </div>
              <div className="flex flex-wrap gap-2">
                {meta.tastingNotes.map((note) => (
                  <span
                    key={note}
                    className="px-3 py-1 rounded-full bg-white text-amber-900 border border-amber-200 text-xs font-bold shadow-sm"
                  >
                    {note}
                  </span>
                ))}
              </div>
            </div>

            {/* Multi-SKU Variant Selection from DB */}
            <div className="space-y-2 pt-2">
              <label className="text-xs font-bold uppercase tracking-wider text-stone-700 block">
                1. Chọn biến thể đóng gói (SKU thực tế)
              </label>
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                {selectedProduct.skus.map((variant) => {
                  const isSelected = variant.id === sku.id;
                  const out = variant.availableStock <= 0;
                  return (
                    <button
                      key={variant.id}
                      type="button"
                      onClick={() => {
                        setSelectedSkuId(variant.id);
                        setQuantity(1);
                      }}
                      className={`p-3 rounded-xl border text-left transition ${
                        isSelected
                          ? 'border-amber-800 bg-amber-50/50 text-stone-900 shadow-sm'
                          : 'border-stone-200 hover:border-stone-300 text-stone-600'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-1">
                        <span className="text-xs font-bold">
                          Túi {variant.weightGrams >= 1000 ? '1kg' : `${variant.weightGrams}g`}
                        </span>
                        <span
                          className={`text-[10px] font-bold px-1.5 py-0.5 rounded ${
                            out ? 'bg-rose-50 text-rose-700' : 'bg-emerald-50 text-emerald-700'
                          }`}
                        >
                          {out ? 'Hết hàng' : `Còn ${variant.availableStock}`}
                        </span>
                      </div>
                      <div className="text-xs font-extrabold text-amber-800 mt-1">
                        {formatVnd(variant.basePriceVnd)}
                      </div>
                      <div className="text-[10px] font-mono text-stone-400 truncate mt-0.5">
                        {variant.skuCode}
                      </div>
                    </button>
                  );
                })}
              </div>
            </div>

            {/* Grind Selection */}
            <div className="space-y-2 pt-1">
              <label className="text-xs font-bold uppercase tracking-wider text-stone-700 block">
                2. Chọn cỡ xay theo dụng cụ pha (Miễn phí)
              </label>
              <CustomDropdown
                value={currentGrind}
                options={GRIND_DROPDOWN_OPTIONS}
                onChange={(val) => setGrindForProduct(selectedProduct.id, val)}
                align="left"
                buttonClassName="h-12 px-4 rounded-2xl text-sm font-semibold shadow-sm"
              />
            </div>
          </div>

          {/* Quantity & Action Buttons */}
          <div className="space-y-4 pt-4 border-t border-stone-200">
            <div className="flex flex-wrap items-center gap-4">
              <div className="flex items-center border border-stone-300 rounded-xl bg-white">
                <button
                  type="button"
                  onClick={() => setQuantity((q) => Math.max(1, q - 1))}
                  className="p-3 text-stone-600 hover:text-stone-900"
                >
                  <Minus className="w-4 h-4" />
                </button>
                <span className="px-5 text-sm font-black text-stone-900">{quantity}</span>
                <button
                  type="button"
                  onClick={() => setQuantity((q) => Math.min(sku.availableStock, q + 1))}
                  className="p-3 text-stone-600 hover:text-stone-900"
                >
                  <Plus className="w-4 h-4" />
                </button>
              </div>

              <button
                type="button"
                disabled={isOutOfStock}
                onClick={() => addCatalogProductToCart(selectedProduct, quantity, sku.weightGrams, sku)}
                className="flex-1 py-3.5 px-6 rounded-xl bg-amber-800 hover:bg-amber-900 disabled:bg-stone-300 disabled:cursor-not-allowed text-white font-bold text-sm flex items-center justify-center gap-2 transition shadow-sm"
              >
                <ShoppingBag className="w-4 h-4" />
                <span>
                  {isOutOfStock
                    ? 'Tạm hết hàng'
                    : `Thêm vào giỏ (${formatVnd(calculatedUnitPrice * quantity)})`}
                </span>
              </button>

              <button
                type="button"
                disabled={isOutOfStock}
                onClick={handleBuyNow}
                className="py-3.5 px-6 rounded-xl bg-stone-900 hover:bg-stone-800 disabled:bg-stone-300 disabled:cursor-not-allowed text-white font-bold text-sm transition"
              >
                Mua ngay
              </button>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-xs text-stone-500 pt-2">
              <div className="flex items-center gap-1.5">
                <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
                <span>Rang mộc 100% không tẩm ướp</span>
              </div>
              <div className="flex items-center gap-1.5">
                <Truck className="w-4 h-4 text-amber-800 shrink-0" />
                <span>Giao nhanh toàn quốc</span>
              </div>
              <div className="flex items-center gap-1.5">
                <ShieldCheck className="w-4 h-4 text-blue-600 shrink-0" />
                <span>Túi khóa Zip có van 1 chiều Thụy Sĩ</span>
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* 5-Axis SCA Sensory Profile & Interactive Brewing Calculator (Tasks 1.1 & 1.3) */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left 6 cols: 5-Axis SCA Flavor Sensory Profile */}
        <div className="lg:col-span-6 bg-white rounded-3xl border border-stone-200 p-6 sm:p-8 space-y-5 shadow-sm">
          <div className="flex items-center justify-between border-b border-stone-100 pb-3">
            <div>
              <h3 className="text-base font-black text-stone-900">Hồ Sơ Thử Nếm 5 Trục (SCA Sensory Profile)</h3>
              <p className="text-xs text-stone-500 mt-0.5">
                Đánh giá bởi Q-Grader tại phòng Lab RoastRush
              </p>
            </div>
            <span className="px-3 py-1 rounded-full bg-amber-50 text-amber-900 border border-amber-200 text-xs font-extrabold">
              SCA {meta.cuppingScore}
            </span>
          </div>

          <div className="space-y-3.5 text-xs">
            {[
              {
                label: 'Hương thơm (Fragrance / Aroma)',
                score: meta.cuppingScore >= 90 ? 96 : 91,
                desc: meta.tastingNotes.slice(0, 2).join(', '),
              },
              {
                label: 'Độ chua thanh (Acidity Brightness)',
                score: meta.roastLevel === 'LIGHT' ? 92 : 82,
                desc: meta.roastLevel === 'LIGHT' ? 'Chua thanh trái cây nhiệt đới' : 'Chua dịu cân bằng',
              },
              {
                label: 'Độ ngọt tự nhiên (Sweetness)',
                score: 94,
                desc: 'Mật hoa, đường nâu & trái chín',
              },
              {
                label: 'Độ dày vị (Body / Mouthfeel)',
                score: meta.roastLevel === 'MEDIUM' ? 88 : 80,
                desc: meta.roastLevel === 'MEDIUM' ? 'Đậm đà, tròn vị' : 'Mượt mà như trà Ô long',
              },
              {
                label: 'Hậu vị (Aftertaste)',
                score: 93,
                desc: 'Ngọt kéo dài, sạch và thanh khiết',
              },
            ].map((axis) => (
              <div key={axis.label} className="space-y-1">
                <div className="flex items-center justify-between">
                  <span className="font-bold text-stone-800">{axis.label}</span>
                  <span className="text-stone-500">{axis.desc}</span>
                </div>
                <div className="w-full h-2 rounded-full bg-stone-100 overflow-hidden">
                  <div
                    className="h-full rounded-full bg-gradient-to-r from-amber-600 to-amber-800"
                    style={{ width: `${axis.score}%` }}
                  />
                </div>
              </div>
            ))}
          </div>

          <div className="p-3.5 rounded-2xl bg-stone-50 border border-stone-200/80 text-xs text-stone-600 leading-relaxed">
            <strong className="text-stone-900">Câu chuyện Nông trại:</strong> {selectedProduct.storyMarkdown}
          </div>
        </div>

        {/* Right 6 cols: Interactive Brewing Ratio Calculator */}
        <div className="lg:col-span-6 bg-white rounded-3xl border border-stone-200 p-6 sm:p-8 space-y-5 shadow-sm flex flex-col justify-between">
          <div className="space-y-4">
            <div className="flex items-center justify-between border-b border-stone-100 pb-3">
              <div>
                <h3 className="text-base font-black text-stone-900">
                  Máy Tính Công Thức Pha Chế (Brewing Calculator)
                </h3>
                <p className="text-xs text-stone-500 mt-0.5">
                  Tự động tính lượng hạt & lượng nước theo số tách bạn muốn pha (Tỷ lệ vàng 1:15)
                </p>
              </div>
              <Coffee className="w-5 h-5 text-amber-800 shrink-0" />
            </div>

            {/* Cup & Brew Method Selector */}
            <div className="space-y-2">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <label className="text-xs font-bold text-stone-700">
                  Phương pháp &amp; số tách:
                </label>
                <div className="flex items-center gap-1.5">
                  {(
                    [
                      { id: 'V60', label: 'V60 (1:15)' },
                      { id: 'ESPRESSO', label: 'Espresso (1:2)' },
                      { id: 'COLD_BREW', label: 'Cold Brew (1:8)' },
                    ] as const
                  ).map((m) => (
                    <button
                      key={m.id}
                      type="button"
                      onClick={() => setBrewMode(m.id)}
                      className={`px-2.5 py-1 rounded-lg border text-[11px] font-bold transition ${
                        brewMode === m.id
                          ? 'bg-stone-900 text-white border-stone-900'
                          : 'bg-white text-stone-600 border-stone-200 hover:border-amber-800'
                      }`}
                    >
                      {m.label}
                    </button>
                  ))}
                </div>
              </div>
              <div className="grid grid-cols-4 gap-2.5">
                {[1, 2, 3, 4].map((cups) => {
                  const gramsPerCup = brewMode === 'ESPRESSO' ? 18 : brewMode === 'COLD_BREW' ? 20 : 15;
                  return (
                    <button
                      key={cups}
                      type="button"
                      onClick={() => setBrewCups(cups)}
                      className={`py-2.5 rounded-xl border text-xs font-bold transition ${
                        brewCups === cups
                          ? 'bg-amber-800 text-white border-amber-800 shadow-sm'
                          : 'bg-stone-50 text-stone-700 border-stone-200 hover:border-amber-800'
                      }`}
                    >
                      {cups} Tách ({cups * gramsPerCup}g)
                    </button>
                  );
                })}
              </div>
            </div>

            {/* Calculated Recipe Metrics */}
            {(() => {
              const grams = brewCups * (brewMode === 'ESPRESSO' ? 18 : brewMode === 'COLD_BREW' ? 20 : 15);
              const waterMl =
                brewMode === 'ESPRESSO' ? grams * 2 : brewMode === 'COLD_BREW' ? grams * 8 : grams * 15;
              const tempLabel = brewMode === 'ESPRESSO' ? '93°C' : brewMode === 'COLD_BREW' ? '20°C (Ủ lạnh)' : '92°C';
              return (
                <>
                  <div className="grid grid-cols-3 gap-3 text-center pt-1">
                    <div className="p-3.5 rounded-2xl bg-amber-50/70 border border-amber-200">
                      <div className="text-[11px] text-amber-900 font-semibold">Lượng cà phê</div>
                      <div className="text-xl font-black text-amber-900 mt-0.5">{grams}g</div>
                    </div>
                    <div className="p-3.5 rounded-2xl bg-amber-50/70 border border-amber-200">
                      <div className="text-[11px] text-amber-900 font-semibold">Tổng lượng nước</div>
                      <div className="text-xl font-black text-amber-900 mt-0.5">{waterMl}ml</div>
                    </div>
                    <div className="p-3.5 rounded-2xl bg-amber-50/70 border border-amber-200">
                      <div className="text-[11px] text-amber-900 font-semibold">Nhiệt độ nước</div>
                      <div className="text-lg font-black text-amber-900 mt-0.5">{tempLabel}</div>
                    </div>
                  </div>

                  <div className="space-y-2 pt-1 text-xs">
                    <div className="font-bold text-stone-800">
                      Các bước chiết xuất ({brewMode === 'ESPRESSO' ? 'Espresso' : brewMode === 'COLD_BREW' ? 'Cold Brew 12–14h' : 'V60'}):
                    </div>
                    <div className="p-3 rounded-xl bg-stone-50 border border-stone-200 flex items-center justify-between">
                      <span>1. <strong>{brewMode === 'COLD_BREW' ? 'Ngâm ủ lạnh:' : 'Ủ cà phê (Bloom):'}</strong> Làm ướt đều bột</span>
                      <span className="font-mono font-bold text-amber-800">{Math.round(waterMl * 0.2)}ml</span>
                    </div>
                    <div className="p-3 rounded-xl bg-stone-50 border border-stone-200 flex items-center justify-between">
                      <span>2. <strong>{brewMode === 'ESPRESSO' ? 'Chiết xuất chính (25–30s):' : 'Rót / Ủ chính:'}</strong> Hoàn tất chiết xuất</span>
                      <span className="font-mono font-bold text-amber-800">đến {waterMl}ml</span>
                    </div>
                  </div>
                </>
              );
            })()}
          </div>
        </div>
      </div>

      {/* Customer Cupping Reviews Section (Task 2.5) */}
      <div className="bg-white rounded-3xl border border-stone-200 p-6 sm:p-8 space-y-6 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-4 border-b border-stone-100 pb-4">
          <div>
            <h3 className="text-lg font-black text-stone-900">
              Đánh giá hương vị từ Khách hàng ({productReviews.length})
            </h3>
            <p className="text-xs text-stone-500 mt-0.5">
              Chia sẻ trải nghiệm chiết xuất thực tế của bạn với mẻ rang này (lưu trên hệ thống)
            </p>
          </div>
          <div className="px-3.5 py-1.5 rounded-full bg-amber-50 border border-amber-200 text-amber-900 text-xs font-extrabold">
            {averageRating ? `★ ${averageRating} / 5.0 (${productReviews.length} đánh giá)` : 'Chưa có đánh giá'}
          </div>
        </div>

        {/* Review List */}
        <div className="space-y-4">
          {isLoadingReviews ? (
            <p className="text-xs text-stone-400 py-4 text-center">Đang tải đánh giá sản phẩm...</p>
          ) : productReviews.length === 0 ? (
            <p className="text-xs text-stone-500 py-4 text-center">
              Chưa có đánh giá nào cho dòng hạt này. Hãy là người đầu tiên chia sẻ cảm nhận!
            </p>
          ) : (
            productReviews.map((rev) => (
              <div key={rev.id} className="p-4 rounded-2xl bg-stone-50 border border-stone-200/80 space-y-1.5">
                <div className="flex items-center justify-between text-xs">
                  <div className="flex items-center gap-2">
                    <span className="font-bold text-stone-900">{rev.authorName}</span>
                    {rev.verifiedPurchase && (
                      <span className="px-2 py-0.5 rounded bg-emerald-50 border border-emerald-200 text-emerald-700 font-bold text-[10px]">
                        Đã mua hàng
                      </span>
                    )}
                    <span className="px-2 py-0.5 rounded bg-white border border-stone-200 text-amber-800 font-semibold text-[11px]">
                      {rev.brewMethod}
                    </span>
                  </div>
                  <span className="text-stone-400">
                    {new Date(rev.createdAt).toLocaleDateString('vi-VN')}
                  </span>
                </div>
                <div className="text-amber-500 text-xs">{'★'.repeat(rev.rating)}</div>
                <p className="text-xs text-stone-600 leading-relaxed">{rev.comment}</p>
              </div>
            ))
          )}
        </div>

        {/* Submit New Review Form */}
        <form
          onSubmit={async (e) => {
            e.preventDefault();
            if (!reviewComment.trim() || isSubmittingReview) return;
            setIsSubmittingReview(true);
            try {
              const created = await addProductReview(
                selectedProduct.id,
                reviewRating,
                reviewBrewMethod,
                reviewComment.trim()
              );
              if (created) {
                setProductReviews((prev) => [created, ...prev]);
                setReviewComment('');
              }
            } finally {
              setIsSubmittingReview(false);
            }
          }}
          className="pt-4 border-t border-stone-100 space-y-3 text-xs"
        >
          <div className="flex items-center justify-between">
            <div className="font-bold text-stone-800">Gửi nhận xét hương vị của bạn</div>
            {!currentUser && (
              <button
                type="button"
                onClick={() => setActivePage('LOGIN')}
                className="text-amber-800 font-bold hover:underline"
              >
                Đăng nhập để đánh giá →
              </button>
            )}
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="text-stone-600 font-medium block mb-1">Dụng cụ pha bạn sử dụng</label>
              <input
                type="text"
                value={reviewBrewMethod}
                onChange={(e) => setReviewBrewMethod(e.target.value)}
                placeholder="VD: Pour Over V60, Espresso..."
                className="w-full px-3 py-2 rounded-xl border border-stone-300 bg-white"
              />
            </div>
            <div>
              <label className="text-stone-600 font-medium block mb-1">Chấm điểm hương vị</label>
              <CustomDropdown
                value={reviewRating}
                options={RATING_DROPDOWN_OPTIONS}
                onChange={(val) => setReviewRating(Number(val))}
                align="left"
                buttonClassName="h-10 px-3.5 rounded-xl text-xs font-semibold text-amber-800 shadow-sm"
              />
            </div>
          </div>
          <div className="flex gap-2">
            <input
              type="text"
              value={reviewComment}
              onChange={(e) => setReviewComment(e.target.value)}
              placeholder="Cảm nhận của bạn về hương thơm, độ chua thanh và hậu vị..."
              className="flex-1 px-3.5 py-2.5 rounded-xl border border-stone-300 bg-white"
            />
            <button
              type="submit"
              disabled={isSubmittingReview}
              className="px-5 py-2.5 rounded-xl bg-amber-800 hover:bg-amber-900 disabled:bg-stone-300 text-white font-bold transition shrink-0"
            >
              {isSubmittingReview ? 'Đang gửi...' : 'Gửi đánh giá'}
            </button>
          </div>
        </form>
      </div>

      {/* Related Products */}
      <div className="space-y-4">
        <h3 className="text-lg font-black text-stone-900">Các dòng hạt Đặc sản khác bạn có thể thích</h3>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          {relatedProducts.map((item) => (
            <div
              key={item.id}
              onClick={() => openProductDetail(item)}
              className="rounded-2xl bg-white border border-stone-200 p-4 flex items-center gap-4 cursor-pointer hover:border-amber-800 transition"
            >
              <img
                src={item.thumbnailUrl}
                alt={item.name}
                className="w-16 h-16 rounded-xl object-cover bg-stone-100 shrink-0"
              />
              <div className="min-w-0">
                <div className="text-xs text-amber-800 font-bold">{item.coffeeMetadata.originCountry}</div>
                <div className="text-sm font-bold text-stone-900 truncate">{item.name}</div>
                <div className="text-xs font-black text-stone-800 mt-0.5">
                  {formatVnd(item.skus[0].basePriceVnd)}
                </div>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};

