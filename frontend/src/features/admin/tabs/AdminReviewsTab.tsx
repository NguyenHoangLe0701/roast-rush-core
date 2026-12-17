import React, { useEffect, useState } from 'react';
import { Mail, MessageSquare, Star, Trash2 } from 'lucide-react';
import { useRoastRush } from '../../../context/RoastRushContext';
import { useDebounce } from '../../../hooks/useDebounce';
import { PaginationBar } from '../../../components/common/PaginationBar';
import { adminApi, AdminReviewDto } from '../api/admin.api';

interface AdminReviewsTabProps {
  searchKeyword: string;
}

export const AdminReviewsTab: React.FC<AdminReviewsTabProps> = ({ searchKeyword }) => {
  const { showToast } = useRoastRush();
  const [subTab, setSubTab] = useState<'REVIEWS' | 'NEWSLETTER'>('REVIEWS');
  const [ratingFilter, setRatingFilter] = useState<number | 'ALL'>('ALL');
  const [reviews, setReviews] = useState<AdminReviewDto[]>([]);
  const [subscribers, setSubscribers] = useState<
    Array<{ id: string; email: string; createdAt: string }>
  >([]);
  const [isLoading, setIsLoading] = useState(false);
  const [reloadTick, setReloadTick] = useState(0);
  const [page, setPage] = useState(0);
  const pageSize = 8;
  const debouncedKeyword = useDebounce(searchKeyword, 300);

  useEffect(() => {
    setPage(0);
  }, [subTab, debouncedKeyword, ratingFilter]);

  useEffect(() => {
    let cancelled = false;
    setIsLoading(true);
    if (subTab === 'REVIEWS') {
      adminApi
        .getAdminReviewsApi({
          keyword: debouncedKeyword,
          rating: ratingFilter === 'ALL' ? undefined : ratingFilter,
        })
        .then((res) => {
          if (!cancelled && res.success && Array.isArray(res.data)) {
            setReviews(res.data);
          }
        })
        .catch(() => {
          if (!cancelled) setReviews([]);
        })
        .finally(() => {
          if (!cancelled) setIsLoading(false);
        });
    } else {
      adminApi
        .getAdminNewsletterApi()
        .then((res) => {
          if (!cancelled && res.success && Array.isArray(res.data)) {
            const kw = debouncedKeyword.trim().toLowerCase();
            setSubscribers(
              kw ? res.data.filter((s) => s.email.toLowerCase().includes(kw)) : res.data
            );
          }
        })
        .catch(() => {
          if (!cancelled) setSubscribers([]);
        })
        .finally(() => {
          if (!cancelled) setIsLoading(false);
        });
    }
    return () => {
      cancelled = true;
    };
  }, [subTab, debouncedKeyword, ratingFilter, reloadTick]);

  const handleDeleteReview = async (reviewId: string) => {
    try {
      await adminApi.deleteAdminReviewApi(reviewId);
      showToast('warn', 'Đã xóa đánh giá vi phạm / không phù hợp khỏi sản phẩm.');
      setReloadTick((t) => t + 1);
    } catch {
      showToast('error', 'Không thể xóa đánh giá này.');
    }
  };

  return (
    <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-bold text-stone-900">
            Kiểm duyệt Đánh giá &amp; Danh sách Đăng ký Bản tin
          </h2>
          <p className="text-xs text-stone-500">
            Quản lý đánh giá hương vị của khách hàng theo sản phẩm và danh sách email nhận Flash Sale
          </p>
        </div>

        <div className="flex items-center gap-2 bg-stone-100 p-1 rounded-xl">
          <button
            type="button"
            onClick={() => setSubTab('REVIEWS')}
            className={`inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg text-xs font-bold transition ${
              subTab === 'REVIEWS'
                ? 'bg-white text-stone-900 shadow-xs'
                : 'text-stone-600 hover:text-stone-900'
            }`}
          >
            <MessageSquare className="w-3.5 h-3.5 text-amber-800" />
            <span>Đánh giá sản phẩm</span>
          </button>
          <button
            type="button"
            onClick={() => setSubTab('NEWSLETTER')}
            className={`inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg text-xs font-bold transition ${
              subTab === 'NEWSLETTER'
                ? 'bg-white text-stone-900 shadow-xs'
                : 'text-stone-600 hover:text-stone-900'
            }`}
          >
            <Mail className="w-3.5 h-3.5 text-emerald-700" />
            <span>Email Bản tin ({subscribers.length})</span>
          </button>
        </div>
      </div>

      {subTab === 'REVIEWS' ? (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center gap-1.5">
            {(['ALL', 5, 4, 3, 2, 1] as Array<'ALL' | number>).map((r) => (
              <button
                key={r}
                type="button"
                onClick={() => setRatingFilter(r)}
                className={`px-3 py-1.5 rounded-lg text-xs font-bold transition ${
                  ratingFilter === r
                    ? 'bg-amber-800 text-white'
                    : 'bg-stone-100 text-stone-600 hover:bg-stone-200'
                }`}
              >
                {r === 'ALL' ? 'Tất cả số sao' : `${r} ★`}
              </button>
            ))}
          </div>

          {isLoading ? (
            <div className="py-10 text-center text-xs text-stone-400">Đang tải danh sách đánh giá...</div>
          ) : reviews.length === 0 ? (
            <div className="py-10 text-center text-xs text-stone-400 border border-dashed border-stone-200 rounded-2xl">
              Không có đánh giá nào khớp bộ lọc hiện tại.
            </div>
          ) : (
            <div className="divide-y divide-stone-100 border border-stone-200 rounded-2xl overflow-hidden">
              {reviews
                .slice(page * pageSize, page * pageSize + pageSize)
                .map((rev) => (
                <div
                  key={rev.id}
                  className="p-4 flex flex-col sm:flex-row sm:items-start justify-between gap-4 hover:bg-stone-50/70"
                >
                  <div className="space-y-1.5">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="text-xs font-extrabold text-stone-900">
                        {rev.productName || rev.productId}
                      </span>
                      <span className="inline-flex items-center gap-0.5 px-2 py-0.5 rounded-full bg-amber-50 border border-amber-200 text-amber-800 text-[11px] font-bold">
                        {rev.rating}
                        <Star className="w-3 h-3 fill-amber-500 text-amber-500" />
                      </span>
                      <span className="px-2 py-0.5 rounded-md bg-stone-100 text-stone-600 text-[10px] font-semibold">
                        {rev.brewMethod}
                      </span>
                    </div>
                    <p className="text-xs text-stone-700 leading-relaxed">{rev.comment}</p>
                    <div className="text-[11px] text-stone-400">
                      Tác giả: <strong className="text-stone-600">{rev.authorName}</strong> •{' '}
                      {new Date(rev.createdAt).toLocaleString('vi-VN')}
                    </div>
                  </div>

                  <button
                    type="button"
                    onClick={() => void handleDeleteReview(rev.id)}
                    className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-rose-50 hover:bg-rose-100 text-rose-700 border border-rose-200 text-xs font-bold shrink-0 transition"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                    <span>Xóa đánh giá</span>
                  </button>
                </div>
              ))}
            </div>
          )}
          {reviews.length > pageSize && (
            <PaginationBar
              page={page}
              totalElements={reviews.length}
              size={pageSize}
              onPageChange={setPage}
            />
          )}
        </div>
      ) : (
        <div className="space-y-4">
        <div className="overflow-x-auto border border-stone-200 rounded-2xl">
          <table className="w-full text-left text-xs">
            <thead className="bg-stone-50 border-b border-stone-200 text-stone-500 uppercase text-[11px]">
              <tr>
                <th className="py-3 px-4 font-bold">ID</th>
                <th className="py-3 px-4 font-bold">Email đăng ký</th>
                <th className="py-3 px-4 font-bold text-right">Thời gian đăng ký</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-stone-100">
              {isLoading ? (
                <tr>
                  <td colSpan={3} className="py-8 text-center text-stone-400">
                    Đang tải danh sách đăng ký bản tin...
                  </td>
                </tr>
              ) : subscribers.length === 0 ? (
                <tr>
                  <td colSpan={3} className="py-8 text-center text-stone-400">
                    Chưa có email đăng ký nhận bản tin.
                  </td>
                </tr>
              ) : (
                subscribers
                  .slice(page * pageSize, page * pageSize + pageSize)
                  .map((sub) => (
                  <tr key={sub.id} className="hover:bg-stone-50/70">
                    <td className="py-3 px-4 font-mono text-stone-500">{sub.id}</td>
                    <td className="py-3 px-4 font-bold text-stone-900">{sub.email}</td>
                    <td className="py-3 px-4 text-right text-stone-500">
                      {new Date(sub.createdAt).toLocaleString('vi-VN')}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
        {subscribers.length > pageSize && (
          <PaginationBar
            page={page}
            totalElements={subscribers.length}
            size={pageSize}
            onPageChange={setPage}
          />
        )}
      </div>
      )}
    </div>
  );
};

