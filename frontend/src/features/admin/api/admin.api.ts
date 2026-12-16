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
  tastingNotes?: string[];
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
        q: query.keyword || undefined,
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

  // 4. Flash Sale & Redis Stock Reservation
  getActiveFlashSaleCampaignApi: async (): Promise<ApiResponse<FlashSaleCampaign>> => {
    const { data } = await axiosClient.get<ApiResponse<FlashSaleCampaign>>('/flash-sales/active');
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
  getPaymentTransactionsApi: async (): Promise<ApiResponse<PageResponse<PaymentTransaction>>> => {
    const { data } = await axiosClient.get<ApiResponse<PageResponse<PaymentTransaction>>>(
      '/admin/payments/transactions'
    );
    return data;
  },

  // 6. Customer CRM Management (auth-service)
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

  getVouchersApi: async (): Promise<
    ApiResponse<
      Array<{
        code: string;
        description: string;
        discountType: 'FIXED' | 'PERCENT';
        discountValue: number;
        minOrderVnd: number;
      }>
    >
  > => {
    const { data } = await axiosClient.get('/vouchers');
    return data;
  },

  createVoucherApi: async (payload: {
    code: string;
    description: string;
    discountType: 'FIXED' | 'PERCENT';
    discountValue: number;
    minOrderVnd: number;
  }): Promise<ApiResponse<unknown>> => {
    const { data } = await axiosClient.post('/admin/vouchers', payload);
    return data;
  },

  deleteVoucherApi: async (code: string): Promise<ApiResponse<void>> => {
    const { data } = await axiosClient.delete(`/admin/vouchers/${code}`);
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
  }): Promise<ApiResponse<unknown>> => {
    const { data } = await axiosClient.put('/admin/settings', payload);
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

