import { axiosClient } from '../../../lib/http/axiosClient';
import {
  ApiResponse,
  FlashSaleCampaign,
  FlashSaleItem,
  Order,
  OrderStatus,
  PageResponse,
  PaymentProvider,
  PaymentTransaction,
  ProcessMethod,
  Product,
  RoastLevel,
} from '../../../types/domain.types';

/**
 * ============================================================================
 * ADMIN BACKOFFICE REST API CLIENT (Ready for Spring Boot 3 DDD Backend)
 * ============================================================================
 */

export type AnalyticsRange = 'TODAY' | '7D' | '30D';

export interface AdminAnalyticsOverview {
  totalRevenueVnd: number;
  revenueGrowthPercent: number;
  totalOrders: number;
  flashSaleRemainingUnits: number;
  catalogAvailableUnits: number;
  dailyRevenue: Array<{ label: string; amountVnd: number; percent: number }>;
  originBreakdown: Array<{ origin: string; revenueSharePercent: number; totalVnd: number }>;
}

export interface AdminOrdersQuery {
  page?: number;
  size?: number;
  status?: 'ALL' | OrderStatus;
  keyword?: string;
  sort?: 'CREATED_DESC' | 'CREATED_ASC' | 'TOTAL_DESC' | 'TOTAL_ASC';
}

export interface AdminCustomersQuery {
  page?: number;
  size?: number;
  keyword?: string;
  tier?: 'ALL' | 'MEMBER' | 'GOLD' | 'ROASTER_VIP';
  status?: 'ALL' | 'ACTIVE' | 'LOCKED';
  sort?: 'SPENT_DESC' | 'ORDERS_DESC' | 'JOINED_DESC';
}

export interface AdminProductsQuery {
  page?: number;
  size?: number;
  keyword?: string;
  active?: 'ALL' | 'ACTIVE' | 'INACTIVE';
  lowStockOnly?: boolean;
  sort?: 'UPDATED_DESC' | 'PRICE_ASC' | 'PRICE_DESC' | 'STOCK_ASC' | 'SCA_DESC';
}

export interface AdminPaymentsQuery {
  page?: number;
  size?: number;
  keyword?: string;
  provider?: 'ALL' | PaymentProvider;
  status?: 'ALL' | 'SUCCESS' | 'PENDING' | 'FAILED' | 'REFUNDED';
  sort?: 'PROCESSED_DESC' | 'AMOUNT_DESC' | 'CREATED_DESC';
}

export interface CreateFlashSaleItemPayload {
  productId: string;
  salePriceVnd: number;
  totalAllocatedStock: number;
  maxPerCustomer: number;
}

export interface CreateBackendProductPayload {
  name: string;
  originCountry: string;
  region: string;
  varietal?: string;
  altitudeMasl?: string;
  cuppingScore?: number;
  roastLevel?: RoastLevel;
  processMethod?: ProcessMethod;
  skuCode: string;
  basePriceVnd: number;
  availableStock: number;
  shortDescription?: string;
  thumbnailUrl?: string;
  tastingNotes?: string[];
  category?: string;
  supplierName?: string;
}

export interface ProductImportResultDto {
  totalRows: number;
  importedCount: number;
  skippedCount: number;
  errors: string[];
  importedProducts: Product[];
}

export interface UpdateBackendProductPayload {
  name?: string;
  originCountry?: string;
  region?: string;
  varietal?: string;
  altitudeMasl?: string;
  cuppingScore?: number;
  roastLevel?: RoastLevel;
  processMethod?: ProcessMethod;
  basePriceVnd?: number;
  availableStock?: number;
  active?: boolean;
  shortDescription?: string;
  thumbnailUrl?: string;
  tastingNotes?: string[];
  category?: string;
  supplierName?: string;
}

export interface CreateOrderReservationPayload {
  userId: string;
  skuId: string;
  flashSaleItemId?: string;
  productName?: string;
  skuCode?: string;
  quantity: number;
  recipientName: string;
  recipientPhone: string;
  streetAddress: string;
  province?: string;
  district?: string;
  ward?: string;
  deliveryNote?: string;
  subtotalAmountVnd?: number;
  shippingFeeVnd?: number;
  discountAmountVnd?: number;
  totalPayableVnd: number;
  ttlMinutes?: number;
  voucherCode?: string;
  paymentMethod?: PaymentProvider;
  items?: Array<{
    skuId: string;
    productName: string;
    skuCode: string;
    weightGrams: number;
    grindOption: string;
    quantity: number;
    unitPriceVnd: number;
    subtotalVnd: number;
    flashSaleItemId?: string;
  }>;
}

export interface ReserveOrderResponseDto {
  orderCode: string;
  reservationId: string;
  reservationToken: string;
  orderStatus: OrderStatus;
  reservationStatus: string;
  expiresAt: string;
  totalPayableVnd?: number;
}

export interface UpdateOrderCheckoutPayload {
  recipientName: string;
  recipientPhone: string;
  streetAddress: string;
  province?: string;
  district?: string;
  ward?: string;
  deliveryNote?: string;
  voucherCode?: string;
  paymentMethod?: PaymentProvider;
  items?: CreateOrderReservationPayload['items'];
}

export interface InitiatePaymentResponseDto {
  transactionRef: string;
  provider: PaymentProvider;
  paymentUrl: string;
  qrImageUrl: string;
  amountVnd: number;
  bankName: string;
  accountNo: string;
  accountName: string;
  transferContent: string;
  idempotencyKey: string;
  expiresAt: string;
  codConfirmed?: boolean;
  status?: string;
}

export interface PaymentStatusDto {
  orderCode: string;
  transactionRef: string;
  provider: PaymentProvider;
  amountVnd: number;
  status: 'INITIATED' | 'PROCESSING' | 'PENDING' | 'SUCCESS' | 'FAILED' | 'REFUNDED';
  processedAt?: string | null;
}

export interface PublicSettingsDto {
  reservationTtlMinutes: number;
  freeShippingThresholdVnd: number;
  vnpayEnabled: boolean;
  momoEnabled: boolean;
  codEnabled?: boolean;
  vietqrEnabled?: boolean;
}

export interface SystemSettingsDto extends PublicSettingsDto {
  vnpayVerifyHmac: boolean;
  momoVerifyHmac: boolean;
}

export interface BackendReservationDto {
  id: string;
  reservationToken: string;
  orderCode: string;
  skuId: string;
  flashSaleItemId?: string;
  userId: string;
  quantity: number;
  status: string;
  expiresAt: string;
  createdAt?: string;
}

export interface AdminCustomerDto {
  id: string;
  name: string;
  email: string;
  phone: string;
  address: string;
  tier: 'MEMBER' | 'GOLD' | 'ROASTER_VIP';
  status: 'ACTIVE' | 'LOCKED';
  ordersCount: number;
  totalSpent: number;
  joinedAt: string;
}

export interface CreateAdminCustomerPayload {
  name: string;
  email: string;
  phone: string;
  address: string;
  tier?: 'MEMBER' | 'GOLD' | 'ROASTER_VIP';
}

export interface AdminAuditLogDto {
  id: string;
  actorId: string;
  actorEmail: string;
  action: string;
  targetType: string;
  targetId: string;
  summary: string;
  beforeValue?: string | null;
  afterValue?: string | null;
  createdAt: string;
}

export interface AdminAuditLogsQuery {
  page?: number;
  size?: number;
  keyword?: string;
  targetType?: string;
  action?: string;
}

export interface AdminVoucherDto {
  code: string;
  description: string;
  discountType: 'FIXED' | 'PERCENT';
  discountValue: number;
  minOrderVnd: number;
  maxDiscountVnd?: number | null;
  usageLimit?: number | null;
  usedCount?: number;
  startsAt?: string | null;
  expiresAt?: string | null;
  active?: boolean;
}

export interface SettlementOutboxDto {
  id: string;
  orderCode: string;
  userId?: string | null;
  amountVnd: number;
  status: 'PENDING' | 'DELIVERED' | 'FAILED' | string;
  attempts: number;
  lastError?: string | null;
  nextRetryAt: string;
  createdAt?: string;
}

export interface AdminReviewDto {
  id: string;
  productId: string;
  productName?: string | null;
  userId?: string | null;
  authorName: string;
  rating: number;
  brewMethod: string;
  comment: string;
  verifiedPurchase?: boolean;
  createdAt: string;
}

/**
 * Helper kiểm tra nhanh trạng thái kết nối tới Backend API (Spring Boot Actuator / Health)
 */
export const checkBackendHealth = async (): Promise<boolean> => {
  try {
    const res = await axiosClient.get('/actuator/health', { timeout: 2000 });
    return res.status === 200;
  } catch {
    return false;
  }
};

export const adminApi = {
  // 1. Analytics
  getAnalyticsOverview: async (
    range: AnalyticsRange = '7D'
  ): Promise<ApiResponse<AdminAnalyticsOverview>> => {
    const { data } = await axiosClient.get<ApiResponse<AdminAnalyticsOverview>>(
      '/admin/analytics/overview',
      { params: { range } }
    );
    return data;
  },

  // 2. Orders Management
  getOrdersPage: async (
    query: AdminOrdersQuery
  ): Promise<ApiResponse<PageResponse<Order>>> => {
    const { data } = await axiosClient.get<ApiResponse<PageResponse<Order>>>('/admin/orders', {
      params: {
        page: query.page ?? 0,
        size: query.size ?? 10,
        status: query.status && query.status !== 'ALL' ? query.status : undefined,
        keyword: query.keyword?.trim() || undefined,
        sort: query.sort ?? 'CREATED_DESC',
      },
    });
    return data;
  },

  getAdminProductsPage: async (
    query: AdminProductsQuery
  ): Promise<ApiResponse<PageResponse<Product>>> => {
    const { data } = await axiosClient.get<ApiResponse<PageResponse<Product>>>('/admin/products', {
      params: {
        page: query.page ?? 0,
        size: query.size ?? 10,
        keyword: query.keyword?.trim() || undefined,
        active:
          query.active === 'ACTIVE' ? true : query.active === 'INACTIVE' ? false : undefined,
        lowStockOnly: query.lowStockOnly ? true : undefined,
        sort: query.sort ?? 'UPDATED_DESC',
      },
    });
    return data;
  },

  updateOrderStatusApi: async (
    orderCode: string,
    status: OrderStatus
  ): Promise<ApiResponse<Order>> => {
    const { data } = await axiosClient.patch<ApiResponse<Order>>(
      `/admin/orders/${orderCode}/status`,
      { status }
    );
    return data;
  },

  bulkUpdateOrderStatusApi: async (
    orderCodes: string[],
    status: OrderStatus
  ): Promise<ApiResponse<number>> => {
    const { data } = await axiosClient.post<ApiResponse<number>>('/admin/orders/bulk-status', {
      orderCodes,
      status,
    });
    return data;
  },

  getProductBySlugApi: async (slug: string): Promise<ApiResponse<Product>> => {
    const { data } = await axiosClient.get<ApiResponse<Product>>(`/products/${slug}`);
    return data;
  },

  // 3. Catalog & Inventory Management
  createProductApi: async (
    payload: CreateBackendProductPayload | Partial<Product>
  ): Promise<ApiResponse<Product>> => {
    const { data } = await axiosClient.post<ApiResponse<Product>>('/admin/products', payload);
    return data;
  },

  updateProductApi: async (
    productId: string,
    payload: UpdateBackendProductPayload | Partial<Product>
  ): Promise<ApiResponse<Product>> => {
    const { data } = await axiosClient.put<ApiResponse<Product>>(
      `/admin/products/${productId}`,
      payload
    );
    return data;
  },

  updateSkuInventoryApi: async (
    productId: string,
    availableStock: number,
    version?: number
  ): Promise<ApiResponse<Product>> => {
    const { data } = await axiosClient.patch<ApiResponse<Product>>(
      `/admin/skus/${productId}/stock`,
      {
        availableStock,
        version,
      }
    );
    return data;
  },

  uploadProductImageApi: async (
    file: File
  ): Promise<ApiResponse<{ url: string; filename: string; sizeBytes: number; contentType: string }>> => {
    const formData = new FormData();
    formData.append('file', file);
    const { data } = await axiosClient.post('/admin/products/upload-image', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    return data;
  },

  importProductsCsvApi: async (file: File): Promise<ApiResponse<ProductImportResultDto>> => {
    const formData = new FormData();
    formData.append('file', file);
    const { data } = await axiosClient.post<ApiResponse<ProductImportResultDto>>(
      '/admin/products/import',
      formData,
      { headers: { 'Content-Type': 'multipart/form-data' } }
    );
    return data;
  },

  exportProductsCsvApi: async (query: { keyword?: string; active?: string }): Promise<Blob> => {
    const { data } = await axiosClient.get('/admin/products/export', {
      params: {
        keyword: query.keyword?.trim() || undefined,
        active: query.active === 'ACTIVE' ? true : query.active === 'INACTIVE' ? false : undefined,
      },
      responseType: 'blob',
    });
    return data;
  },

  downloadProductImportTemplateApi: async (): Promise<Blob> => {
    const { data } = await axiosClient.get('/admin/products/import-template', {
      responseType: 'blob',
    });
    return data;
  },

  discontinueProductApi: async (productId: string): Promise<ApiResponse<Product>> => {
    const { data } = await axiosClient.delete<ApiResponse<Product>>(
      `/admin/products/${productId}`
    );
    return data;
  },

  addProductSkuApi: async (
    productId: string,
    payload: {
      skuCode: string;
      weightGrams: number;
      grindOption: string;
      basePriceVnd: number;
      availableStock: number;
    }
  ): Promise<ApiResponse<Product>> => {
    const { data } = await axiosClient.post<ApiResponse<Product>>(
      `/admin/products/${productId}/skus`,
      payload
    );
    return data;
  },

  updateProductSkuApi: async (
    productId: string,
    skuId: string,
    payload: {
      weightGrams?: number;
      grindOption?: string;
      basePriceVnd?: number;
      availableStock?: number;
      active?: boolean;
    }
  ): Promise<ApiResponse<Product>> => {
    const { data } = await axiosClient.put<ApiResponse<Product>>(
      `/admin/products/${productId}/skus/${skuId}`,
      payload
    );
    return data;
  },

  deleteProductSkuApi: async (productId: string, skuId: string): Promise<ApiResponse<Product>> => {
    const { data } = await axiosClient.delete<ApiResponse<Product>>(
      `/admin/products/${productId}/skus/${skuId}`
    );
    return data;
  },

  // 4. Flash Sale & Redis Stock Reservation
  getActiveFlashSaleCampaignApi: async (): Promise<ApiResponse<FlashSaleCampaign>> => {
    const { data } = await axiosClient.get<ApiResponse<FlashSaleCampaign>>('/flash-sales/active');
    return data;
  },

  getAdminFlashSaleCampaignsApi: async (): Promise<ApiResponse<FlashSaleCampaign[]>> => {
    const { data } = await axiosClient.get<ApiResponse<FlashSaleCampaign[]>>(
      '/admin/flash-sales/campaigns'
    );
    return data;
  },

  createFlashSaleCampaignApi: async (payload: {
    title: string;
    bannerUrl?: string;
    startTime: string;
    endTime: string;
    status?: string;
  }): Promise<ApiResponse<FlashSaleCampaign>> => {
    const { data } = await axiosClient.post<ApiResponse<FlashSaleCampaign>>(
      '/admin/flash-sales/campaigns',
      payload
    );
    return data;
  },

  updateFlashSaleCampaignApi: async (
    campaignId: string,
    payload: {
      title?: string;
      bannerUrl?: string;
      startTime?: string;
      endTime?: string;
      status?: string;
    }
  ): Promise<ApiResponse<FlashSaleCampaign>> => {
    const { data } = await axiosClient.put<ApiResponse<FlashSaleCampaign>>(
      `/admin/flash-sales/campaigns/${campaignId}`,
      payload
    );
    return data;
  },

  deleteFlashSaleItemApi: async (itemId: string): Promise<ApiResponse<void>> => {
    const { data } = await axiosClient.delete<ApiResponse<void>>(
      `/admin/flash-sales/items/${itemId}`
    );
    return data;
  },

  addFlashSaleItemApi: async (
    campaignId: string,
    payload: CreateFlashSaleItemPayload
  ): Promise<ApiResponse<FlashSaleItem>> => {
    const { data } = await axiosClient.post<ApiResponse<FlashSaleItem>>(
      `/admin/flash-sales/${campaignId}/items`,
      payload
    );
    return data;
  },

  updateFlashSaleItemApi: async (
    itemId: string,
    payload: { salePriceVnd?: number; maxPerCustomer?: number; remainingStock?: number }
  ): Promise<ApiResponse<FlashSaleItem>> => {
    const { data } = await axiosClient.patch<ApiResponse<FlashSaleItem>>(
      `/admin/flash-sales/items/${itemId}`,
      payload
    );
    return data;
  },

  reserveFlashSaleApi: async (payload: {
    flashSaleItemId: string;
    userId: string;
    quantity: number;
  }): Promise<
    ApiResponse<{ flashSaleItemId: string; remainingStock: number; soldQuantity: number; status: string }>
  > => {
    const { data } = await axiosClient.post('/flash-sales/reserve', payload);
    return data;
  },

  releaseFlashSaleApi: async (payload: {
    flashSaleItemId: string;
    userId: string;
    quantity: number;
  }): Promise<
    ApiResponse<{ flashSaleItemId: string; remainingStock: number; soldQuantity: number; status: string }>
  > => {
    const { data } = await axiosClient.post('/flash-sales/release', payload);
    return data;
  },

  warmupFlashSaleRedisApi: async (campaignId: string): Promise<ApiResponse<void>> => {
    const { data } = await axiosClient.post<ApiResponse<void>>(
      `/admin/flash-sales/${campaignId}/warmup-redis`
    );
    return data;
  },

  forceReleaseReservationApi: async (reservationId: string): Promise<ApiResponse<void>> => {
    const { data } = await axiosClient.post<ApiResponse<void>>(
      `/admin/reservations/${reservationId}/release`
    );
    return data;
  },

  cancelReservationApi: async (reservationId: string): Promise<ApiResponse<unknown>> => {
    const { data } = await axiosClient.post<ApiResponse<unknown>>(
      `/reservations/${reservationId}/cancel`
    );
    return data;
  },

  getActiveReservationsApi: async (): Promise<ApiResponse<BackendReservationDto[]>> => {
    const { data } = await axiosClient.get<ApiResponse<BackendReservationDto[]>>(
      '/admin/reservations/active'
    );
    return data;
  },

  sweepExpiredReservationsApi: async (): Promise<ApiResponse<{ expiredCount: number }>> => {
    const { data } = await axiosClient.post<ApiResponse<{ expiredCount: number }>>(
      '/admin/reservations/sweep-expired'
    );
    return data;
  },

  // 5. Payment & Webhook Audit
  getPaymentTransactionsPage: async (
    query: AdminPaymentsQuery = {}
  ): Promise<ApiResponse<PageResponse<PaymentTransaction>>> => {
    const { data } = await axiosClient.get<ApiResponse<PageResponse<PaymentTransaction>>>(
      '/admin/payments/transactions',
      {
        params: {
          page: query.page ?? 0,
          size: query.size ?? 10,
          keyword: query.keyword?.trim() || undefined,
          provider: query.provider && query.provider !== 'ALL' ? query.provider : undefined,
          status: query.status && query.status !== 'ALL' ? query.status : undefined,
          sort: query.sort ?? 'PROCESSED_DESC',
        },
      }
    );
    return data;
  },

  refundPaymentApi: async (
    transactionId: string,
    reason?: string
  ): Promise<ApiResponse<PaymentTransaction>> => {
    const { data } = await axiosClient.post<ApiResponse<PaymentTransaction>>(
      `/admin/payments/${transactionId}/refund`,
      { reason: reason?.trim() || undefined }
    );
    return data;
  },

  getAdminAuditLogsPage: async (
    query: AdminAuditLogsQuery = {}
  ): Promise<ApiResponse<PageResponse<AdminAuditLogDto>>> => {
    const { data } = await axiosClient.get<ApiResponse<PageResponse<AdminAuditLogDto>>>(
      '/admin/audit-logs',
      {
        params: {
          page: query.page ?? 0,
          size: query.size ?? 10,
          keyword: query.keyword?.trim() || undefined,
          targetType:
            query.targetType && query.targetType !== 'ALL' ? query.targetType : undefined,
          action: query.action && query.action !== 'ALL' ? query.action : undefined,
        },
      }
    );
    return data;
  },

  // 6. Customer CRM Management (auth-service)
  getCustomersPage: async (
    query: AdminCustomersQuery = {}
  ): Promise<ApiResponse<PageResponse<AdminCustomerDto>>> => {
    const { data } = await axiosClient.get<ApiResponse<PageResponse<AdminCustomerDto>>>(
      '/admin/customers',
      {
        params: {
          page: query.page ?? 0,
          size: query.size ?? 10,
          keyword: query.keyword?.trim() || undefined,
          tier: query.tier && query.tier !== 'ALL' ? query.tier : undefined,
          status: query.status && query.status !== 'ALL' ? query.status : undefined,
          sort: query.sort ?? 'SPENT_DESC',
        },
      }
    );
    return data;
  },

  getCustomersApi: async (): Promise<ApiResponse<AdminCustomerDto[]>> => {
    const { data } = await axiosClient.get<ApiResponse<AdminCustomerDto[]>>('/admin/customers');
    return data;
  },

  createCustomerApi: async (
    payload: CreateAdminCustomerPayload
  ): Promise<ApiResponse<AdminCustomerDto>> => {
    const { data } = await axiosClient.post<ApiResponse<AdminCustomerDto>>(
      '/admin/customers',
      payload
    );
    return data;
  },

  updateCustomerTierStatusApi: async (
    customerId: string,
    tier: 'MEMBER' | 'GOLD' | 'ROASTER_VIP',
    status: 'ACTIVE' | 'LOCKED'
  ): Promise<ApiResponse<AdminCustomerDto>> => {
    const { data } = await axiosClient.patch<ApiResponse<AdminCustomerDto>>(
      `/admin/customers/${customerId}/tier-status`,
      { tier, status }
    );
    return data;
  },

  // 7. Full-Stack Catalog, Vouchers, Orders, Payments & Settings Sync
  getProductsApi: async (): Promise<ApiResponse<Product[]>> => {
    const { data } = await axiosClient.get<ApiResponse<Product[]>>('/products');
    return data;
  },

  getVouchersApi: async (): Promise<ApiResponse<AdminVoucherDto[]>> => {
    const { data } = await axiosClient.get<ApiResponse<AdminVoucherDto[]>>('/vouchers');
    return data;
  },

  getAdminVouchersApi: async (): Promise<ApiResponse<AdminVoucherDto[]>> => {
    const { data } = await axiosClient.get<ApiResponse<AdminVoucherDto[]>>('/admin/vouchers');
    return data;
  },

  createVoucherApi: async (payload: {
    code: string;
    description: string;
    discountType: 'FIXED' | 'PERCENT';
    discountValue: number;
    minOrderVnd: number;
    maxDiscountVnd?: number | null;
    usageLimit?: number | null;
    startsAt?: string | null;
    expiresAt?: string | null;
    active?: boolean;
  }): Promise<ApiResponse<AdminVoucherDto>> => {
    const { data } = await axiosClient.post<ApiResponse<AdminVoucherDto>>('/admin/vouchers', payload);
    return data;
  },

  updateVoucherApi: async (
    code: string,
    payload: {
      description?: string;
      discountType?: 'FIXED' | 'PERCENT';
      discountValue?: number;
      minOrderVnd?: number;
      maxDiscountVnd?: number | null;
      usageLimit?: number | null;
      startsAt?: string | null;
      expiresAt?: string | null;
      active?: boolean;
    }
  ): Promise<ApiResponse<AdminVoucherDto>> => {
    const { data } = await axiosClient.put<ApiResponse<AdminVoucherDto>>(
      `/admin/vouchers/${code}`,
      payload
    );
    return data;
  },

  deleteVoucherApi: async (code: string): Promise<ApiResponse<void>> => {
    const { data } = await axiosClient.delete(`/admin/vouchers/${code}`);
    return data;
  },

  exportOrdersCsvApi: async (query: {
    keyword?: string;
    status?: OrderStatus | 'ALL';
    sort?: string;
  }): Promise<Blob> => {
    const { data } = await axiosClient.get<Blob>('/admin/orders/export', {
      params: {
        keyword: query.keyword?.trim() || undefined,
        status: query.status && query.status !== 'ALL' ? query.status : undefined,
        sort: query.sort ?? 'CREATED_DESC',
      },
      responseType: 'blob',
    });
    return data;
  },

  exportCustomersCsvApi: async (query: AdminCustomersQuery = {}): Promise<Blob> => {
    const { data } = await axiosClient.get<Blob>('/admin/customers/export', {
      params: {
        keyword: query.keyword?.trim() || undefined,
        tier: query.tier && query.tier !== 'ALL' ? query.tier : undefined,
        status: query.status && query.status !== 'ALL' ? query.status : undefined,
        sort: query.sort ?? 'SPENT_DESC',
      },
      responseType: 'blob',
    });
    return data;
  },

  getOutboxEntriesApi: async (
    status?: string
  ): Promise<ApiResponse<SettlementOutboxDto[]>> => {
    const { data } = await axiosClient.get<ApiResponse<SettlementOutboxDto[]>>(
      '/admin/payments/outbox',
      {
        params: status && status !== 'ALL' ? { status } : undefined,
      }
    );
    return data;
  },

  retryOutboxEntryApi: async (outboxId: string): Promise<ApiResponse<SettlementOutboxDto>> => {
    const { data } = await axiosClient.post<ApiResponse<SettlementOutboxDto>>(
      `/admin/payments/outbox/${outboxId}/retry`
    );
    return data;
  },

  getAdminReviewsApi: async (query?: {
    keyword?: string;
    rating?: number;
  }): Promise<ApiResponse<AdminReviewDto[]>> => {
    const { data } = await axiosClient.get<ApiResponse<AdminReviewDto[]>>('/admin/reviews', {
      params: {
        keyword: query?.keyword?.trim() || undefined,
        rating: query?.rating || undefined,
      },
    });
    return data;
  },

  deleteAdminReviewApi: async (reviewId: string): Promise<ApiResponse<void>> => {
    const { data } = await axiosClient.delete<ApiResponse<void>>(`/admin/reviews/${reviewId}`);
    return data;
  },

  getAdminNewsletterApi: async (): Promise<
    ApiResponse<Array<{ id: string; email: string; createdAt: string }>>
  > => {
    const { data } = await axiosClient.get('/admin/newsletter');
    return data;
  },

  getOrdersListApi: async (): Promise<ApiResponse<Order[]>> => {
    const { data } = await axiosClient.get<ApiResponse<Order[]>>('/admin/orders');
    return data;
  },

  getPaymentTransactionsListApi: async (): Promise<ApiResponse<PaymentTransaction[]>> => {
    const { data } = await axiosClient.get<ApiResponse<PaymentTransaction[]>>(
      '/admin/payments/transactions'
    );
    return data;
  },

  getPublicSettingsApi: async (): Promise<ApiResponse<PublicSettingsDto>> => {
    const { data } = await axiosClient.get<ApiResponse<PublicSettingsDto>>('/settings/public');
    return data;
  },

  getSystemSettingsApi: async (): Promise<
    ApiResponse<{
      reservationTtlMinutes: number;
      freeShippingThresholdVnd: number;
      vnpayEnabled: boolean;
      vnpayVerifyHmac: boolean;
      momoEnabled: boolean;
      momoVerifyHmac: boolean;
      codEnabled?: boolean;
    }>
  > => {
    const { data } = await axiosClient.get('/admin/settings');
    return data;
  },

  updateSystemSettingsApi: async (payload: {
    reservationTtlMinutes: number;
    freeShippingThresholdVnd: number;
    vnpayEnabled: boolean;
    vnpayVerifyHmac: boolean;
    momoEnabled: boolean;
    momoVerifyHmac: boolean;
    codEnabled?: boolean;
    vietqrEnabled?: boolean;
  }): Promise<ApiResponse<SystemSettingsDto>> => {
    const { data } = await axiosClient.put<ApiResponse<SystemSettingsDto>>('/admin/settings', payload);
    return data;
  },

  // 8. End-to-End Shopping, Reservation, Cancel & Payment Flow
  createOrderReservationApi: async (
    payload: CreateOrderReservationPayload
  ): Promise<ApiResponse<ReserveOrderResponseDto>> => {
    const { data } = await axiosClient.post<ApiResponse<ReserveOrderResponseDto>>(
      '/orders/reserve',
      payload
    );
    return data;
  },

  getMyOrdersApi: async (userId: string): Promise<ApiResponse<Order[]>> => {
    const { data } = await axiosClient.get<ApiResponse<Order[]>>('/orders/my', {
      params: { userId },
    });
    return data;
  },

  getOrderByCodeApi: async (orderCode: string): Promise<ApiResponse<Order>> => {
    const { data } = await axiosClient.get<ApiResponse<Order>>(`/orders/${orderCode}`);
    return data;
  },

  updateOrderCheckoutApi: async (
    orderCode: string,
    payload: UpdateOrderCheckoutPayload
  ): Promise<ApiResponse<Order>> => {
    const { data } = await axiosClient.put<ApiResponse<Order>>(
      `/orders/${orderCode}/checkout-details`,
      payload
    );
    return data;
  },

  cancelOrderApi: async (orderCode: string): Promise<ApiResponse<Order>> => {
    const { data } = await axiosClient.post<ApiResponse<Order>>(`/orders/${orderCode}/cancel`);
    return data;
  },

  validateVoucherApi: async (payload: {
    code: string;
    orderSubtotalVnd: number;
  }): Promise<
    ApiResponse<{ code: string; valid: boolean; discountAmountVnd: number; description: string }>
  > => {
    const { data } = await axiosClient.post('/vouchers/validate', payload);
    return data;
  },

  initiatePaymentApi: async (payload: {
    orderCode: string;
    provider: PaymentProvider;
    amountVnd: number;
    idempotencyKey?: string;
    userId?: string;
  }): Promise<ApiResponse<InitiatePaymentResponseDto>> => {
    const { data } = await axiosClient.post<ApiResponse<InitiatePaymentResponseDto>>(
      '/payments/initiate',
      payload
    );
    return data;
  },

  getPaymentStatusApi: async (orderCode: string): Promise<ApiResponse<PaymentStatusDto>> => {
    const { data } = await axiosClient.get<ApiResponse<PaymentStatusDto>>(
      `/payments/status/${orderCode}`
    );
    return data;
  },
};

