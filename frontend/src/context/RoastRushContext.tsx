import React, { createContext, useContext, useEffect, useMemo, useRef, useState } from 'react';
import axios from 'axios';
import {
  CartItem,
  FlashSaleCampaign,
  FlashSaleItem,
  FlashSaleStatus,
  GrindOption,
  Order,
  OrderStatus,
  PaymentProvider,
  PaymentTransaction,
  ProcessMethod,
  Product,
  ProductSku,
  ReservationStatus,
  RoastLevel,
  StockReservation,
  UserAddress,
} from '../types/domain.types';
import { formatVnd } from '../utils/format';
import {
  clearAuthTokens,
  generateIdempotencyKey,
  getStoredAccessToken,
  getStoredRefreshToken,
  saveAuthTokens,
  SESSION_EXPIRED_EVENT,
} from '../lib/http/axiosClient';
import { authApi } from '../features/auth/api/auth.api';
import { adminApi, InitiatePaymentResponseDto } from '../features/admin/api/admin.api';
import { storefrontApi } from '../features/storefront/api/storefront.api';
import { AdminTab } from '../components/layout/admin/AdminSidebar';

export type ActivePage =
  | 'HOME'
  | 'FLASH_SALE'
  | 'CATALOG'
  | 'PRODUCT_DETAIL'
  | 'CHECKOUT'
  | 'ORDERS'
  | 'PROFILE'
  | 'LOGIN'
  | 'REGISTER'
  | 'ADMIN_DASHBOARD'
  | 'NOT_FOUND';

export interface UserProfile {
  id: string;
  fullName: string;
  email: string;
  phone: string;
  defaultAddress: string;
  role: 'CUSTOMER' | 'ADMIN';
  memberTier: 'MEMBER' | 'GOLD' | 'ROASTER_VIP';
}

export interface CustomerMember {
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

export interface SystemSettingsConfig {
  reservationTtlMinutes: number;
  freeShippingThresholdVnd: number;
  vnpayEnabled: boolean;
  vnpayVerifyHmac: boolean;
  momoEnabled: boolean;
  momoVerifyHmac: boolean;
  codEnabled: boolean;
  vietqrEnabled: boolean;
}

export interface ToastNotification {
  type: 'success' | 'error' | 'warn';
  text: string;
}

export interface NewProductInput {
  name: string;
  originCountry: string;
  region: string;
  varietal: string;
  altitudeMasl: string;
  cuppingScore: number;
  basePriceVnd: number;
  availableStock: number;
  shortDescription: string;
  tastingNotes: string[];
  roastLevel?: RoastLevel;
  processMethod?: ProcessMethod;
  skuCode?: string;
  category?: string;
  supplierName?: string;
  thumbnailUrl: string;
}

export interface CustomerReview {
  id: string;
  productId: string;
  authorName: string;
  rating: number;
  brewMethod: string;
  comment: string;
  createdAt: string;
  verifiedPurchase?: boolean;
}

export interface CatalogPresetFilter {
  roastLevel?: RoastLevel | 'ALL';
  originCountry?: string | 'ALL';
  processMethod?: ProcessMethod | 'ALL';
}

export interface VoucherInfo {
  code: string;
  description: string;
  discountType: 'FIXED' | 'PERCENT';
  value: number;
  minOrderVnd: number;
  maxDiscountVnd?: number;
  usageLimit?: number;
  usedCount?: number;
  startsAt?: string;
  expiresAt?: string;
  active?: boolean;
}

const DEFAULT_SYSTEM_SETTINGS: SystemSettingsConfig = {
  reservationTtlMinutes: 15,
  freeShippingThresholdVnd: 500000,
  vnpayEnabled: true,
  vnpayVerifyHmac: true,
  momoEnabled: true,
  momoVerifyHmac: true,
  codEnabled: true,
  vietqrEnabled: true,
};

const EMPTY_LIVE_CAMPAIGN: FlashSaleCampaign = {
  id: 'camp-geisha-2026',
  title: 'Flash Sale Cà Phê Đặc Sản',
  bannerUrl: '',
  startTime: new Date().toISOString(),
  endTime: new Date(Date.now() + 7200 * 1000).toISOString(),
  serverCurrentTime: new Date().toISOString(),
  status: FlashSaleStatus.ACTIVE,
  items: [],
};

const extractBackendApiError = (
  err: unknown
): { isBackendError: boolean; message?: string; errorCode?: string } => {
  if (!axios.isAxiosError(err) || !err.response?.data) {
    return { isBackendError: false };
  }
  const body = err.response.data as {
    success?: boolean;
    errorCode?: string;
    code?: string;
    message?: string;
  };
  if (body.success === false && (body.errorCode || body.code)) {
    return {
      isBackendError: true,
      message: body.message,
      errorCode: body.errorCode || body.code,
    };
  }
  return { isBackendError: false };
};

const loadFromStorage = <T,>(key: string, fallback: T): T => {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
};

export interface NewFlashSaleItemInput {
  campaignId?: string;
  productId: string;
  salePriceVnd: number;
  totalAllocatedStock: number;
  maxPerCustomer: number;
}

interface RoastRushContextValue {
  activePage: ActivePage;
  setActivePage: (page: ActivePage) => void;
  adminActiveTab: AdminTab;
  setAdminActiveTab: (tab: AdminTab) => void;
  selectedProduct: Product | null;
  openProductDetail: (product: Product) => void;
  searchQuery: string;
  setSearchQuery: (q: string) => void;
  catalogPreset: CatalogPresetFilter | null;
  openCatalogWithPreset: (preset: CatalogPresetFilter) => void;
  // Wishlist
  wishlistIds: string[];
  toggleWishlist: (productId: string) => void;
  // Mini Cart Drawer
  isMiniCartOpen: boolean;
  setIsMiniCartOpen: (open: boolean) => void;
  // Auth & Profile
  currentUser: UserProfile | null;
  loginUser: (email: string, password: string, rememberMe?: boolean) => Promise<void>;
  registerUser: (fullName: string, email: string, phone: string, password: string) => Promise<void>;
  updateUserProfile: (updates: Partial<UserProfile>) => Promise<void>;
  logoutUser: (options?: { skipRemote?: boolean; targetPage?: ActivePage; silent?: boolean }) => void;
  refreshCustomersFromBackend: () => Promise<void>;
  userAddresses: UserAddress[];
  refreshUserAddresses: () => Promise<void>;
  // Products & Flash Sale
  storefrontLoading: boolean;
  storefrontError: string | null;
  campaign: FlashSaleCampaign;
  products: Product[];
  selectedGrind: Record<string, GrindOption>;
  setGrindForProduct: (productId: string, grind: GrindOption) => void;
  updateProductStock: (productId: string, newAvailableStock: number) => Promise<void>;
  updateProductPriceAndStatus: (productId: string, newPriceVnd: number, active: boolean) => Promise<void>;
  updateFullProduct: (
    productId: string,
    updates: Partial<Product>,
    skuUpdates?: { basePriceVnd?: number; availableStock?: number }
  ) => Promise<void>;
  createNewProduct: (input: NewProductInput) => Promise<boolean>;
  updateFlashSaleStock: (flashSaleItemId: string, newRemainingStock: number) => Promise<void>;
  updateFlashSaleItemConfig: (
    flashSaleItemId: string,
    salePriceVnd: number,
    maxPerCustomer: number
  ) => Promise<void>;
  createNewFlashSaleItem: (input: NewFlashSaleItemInput) => Promise<boolean>;
  warmupFlashSaleRedis: () => Promise<void>;
  // Reviews
  reviews: CustomerReview[];
  addProductReview: (
    productId: string,
    rating: number,
    brewMethod: string,
    comment: string
  ) => Promise<CustomerReview | null>;
  // Cart, Voucher, Payments & Order
  cartItems: CartItem[];
  cartSubtotal: number;
  vouchers: VoucherInfo[];
  createVoucher: (v: VoucherInfo) => Promise<void>;
  deleteVoucher: (code: string) => Promise<void>;
  appliedVoucher: VoucherInfo | null;
  voucherDiscountAmount: number;
  applyVoucherCode: (code: string) => Promise<boolean>;
  removeVoucher: () => void;
  totalCartQuantity: number;
  updateCartItemQuantity: (itemTarget: CartItem, delta: number) => Promise<void>;
  removeCartItem: (itemTarget: CartItem) => Promise<void>;
  userFlashSaleQuota: Record<string, number>;
  activeReservation: StockReservation | null;
  currentOrder: Order | null;
  orderHistory: Order[];
  paymentTransactions: PaymentTransaction[];
  customers: CustomerMember[];
  createCustomerMember: (input: {
    name: string;
    email: string;
    phone: string;
    address: string;
    tier?: CustomerMember['tier'];
  }) => Promise<boolean>;
  updateCustomerTierAndStatus: (
    customerId: string,
    tier: CustomerMember['tier'],
    status: CustomerMember['status']
  ) => Promise<void>;
  systemSettings: SystemSettingsConfig;
  updateSystemSettings: (updates: Partial<SystemSettingsConfig>) => Promise<boolean>;
  updateOrderStatus: (orderId: string, status: OrderStatus) => Promise<void>;
  bulkUpdateOrderStatus: (orderIds: string[], status: OrderStatus) => Promise<void>;
  cancelOrderByCustomer: (orderId: string) => Promise<void>;
  selectedProvider: PaymentProvider;
  setSelectedProvider: (provider: PaymentProvider) => void;
  toastMessage: ToastNotification | null;
  showToast: (type: ToastNotification['type'], text: string) => void;
  dismissToast: () => void;
  reloadStorefrontData: () => Promise<void>;
  reloadAdminData: () => Promise<void>;
  // Core Actions
  rushFlashSaleItem: (item: FlashSaleItem) => void;
  addCatalogProductToCart: (
    product: Product,
    customQuantity?: number,
    customWeight?: number,
    selectedSku?: ProductSku
  ) => void;
  manualReleaseReservation: () => void;
  initiateCheckoutPayment: (customShipping?: {
    recipientName: string;
    recipientPhone: string;
    streetAddress: string;
    province?: string;
    deliveryNote?: string;
  }) => Promise<{ orderCode: string; payment: InitiatePaymentResponseDto } | null>;
  completePaidCheckout: (orderCode: string, mode?: 'PAID' | 'COD') => Promise<void>;
  resumeOrderPayment: (
    order: Order,
    provider?: PaymentProvider
  ) => Promise<{ orderCode: string; payment: InitiatePaymentResponseDto } | null>;
  reorderFromOrder: (order: Order) => void;
}

const PAGE_TO_PATH: Record<ActivePage, string> = {
  HOME: '/',
  FLASH_SALE: '/flash-sale',
  CATALOG: '/catalog',
  PRODUCT_DETAIL: '/products',
  CHECKOUT: '/checkout',
  ORDERS: '/orders',
  PROFILE: '/profile',
  LOGIN: '/login',
  REGISTER: '/register',
  ADMIN_DASHBOARD: '/admin',
  NOT_FOUND: '/404',
};

const ADMIN_TAB_TO_PATH: Record<AdminTab, string> = {
  OVERVIEW: '/admin',
  ORDERS: '/admin/orders',
  PRODUCTS: '/admin/products',
  FLASH_SALE: '/admin/flash-sale',
  PAYMENTS: '/admin/payments',
  VOUCHERS: '/admin/vouchers',
  CUSTOMERS: '/admin/customers',
  REVIEWS: '/admin/reviews',
  AUDIT_LOGS: '/admin/audit-logs',
  SETTINGS: '/admin/settings',
};

const parseAdminSubRoute = (cleanPath: string): AdminTab => {
  if (cleanPath === '/admin/orders') return 'ORDERS';
  if (cleanPath === '/admin/products') return 'PRODUCTS';
  if (cleanPath === '/admin/flash-sale') return 'FLASH_SALE';
  if (cleanPath === '/admin/payments') return 'PAYMENTS';
  if (cleanPath === '/admin/vouchers') return 'VOUCHERS';
  if (cleanPath === '/admin/customers') return 'CUSTOMERS';
  if (cleanPath === '/admin/reviews') return 'REVIEWS';
  if (cleanPath === '/admin/audit-logs') return 'AUDIT_LOGS';
  if (cleanPath === '/admin/settings') return 'SETTINGS';
  return 'OVERVIEW';
};

const parsePathToPageAndSlug = (
  pathname: string,
  allProducts: Product[]
): { page: ActivePage; product: Product | null; adminTab: AdminTab } => {
  const clean = pathname.replace(/\/+$/, '') || '/';
  if (clean === '/flash-sale') return { page: 'FLASH_SALE', product: null, adminTab: 'OVERVIEW' };
  if (clean === '/catalog') return { page: 'CATALOG', product: null, adminTab: 'OVERVIEW' };
  if (clean === '/checkout') return { page: 'CHECKOUT', product: null, adminTab: 'OVERVIEW' };
  if (clean === '/orders') return { page: 'ORDERS', product: null, adminTab: 'OVERVIEW' };
  if (clean === '/profile') return { page: 'PROFILE', product: null, adminTab: 'OVERVIEW' };
  if (clean === '/login') return { page: 'LOGIN', product: null, adminTab: 'OVERVIEW' };
  if (clean === '/register') return { page: 'REGISTER', product: null, adminTab: 'OVERVIEW' };
  if (clean === '/admin' || clean.startsWith('/admin/')) {
    return { page: 'ADMIN_DASHBOARD', product: null, adminTab: parseAdminSubRoute(clean) };
  }
  if (clean.startsWith('/products/')) {
    const slug = clean.replace('/products/', '');
    const found = allProducts.find((p) => p.slug === slug || p.id === slug) || null;
    return { page: 'PRODUCT_DETAIL', product: found, adminTab: 'OVERVIEW' };
  }
  if (clean === '/') {
    return { page: 'HOME', product: null, adminTab: 'OVERVIEW' };
  }
  return { page: 'NOT_FOUND', product: null, adminTab: 'OVERVIEW' };
};

const RoastRushContext = createContext<RoastRushContextValue | undefined>(undefined);

export const RoastRushProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [products, setProducts] = useState<Product[]>([]);
  const [storefrontLoading, setStorefrontLoading] = useState<boolean>(true);
  const [storefrontError, setStorefrontError] = useState<string | null>(null);

  const getGuestSessionId = (): string => {
    if (typeof window === 'undefined') return 'guest-ssr';
    const existing = localStorage.getItem('roastrush_guest_id');
    if (existing) return existing;
    const generated = `guest-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
    localStorage.setItem('roastrush_guest_id', generated);
    return generated;
  };

  const initialRoute = useMemo(
    () =>
      typeof window !== 'undefined'
        ? parsePathToPageAndSlug(window.location.pathname, products)
        : { page: 'HOME' as ActivePage, product: null, adminTab: 'OVERVIEW' as AdminTab },
    []
  );

  const [activePage, setActivePageState] = useState<ActivePage>(initialRoute.page);
  const [adminActiveTab, setAdminActiveTabState] = useState<AdminTab>(initialRoute.adminTab);
  const [selectedProduct, setSelectedProduct] = useState<Product | null>(initialRoute.product);
  const [searchQuery, setSearchQuery] = useState<string>('');
  const [catalogPreset, setCatalogPreset] = useState<CatalogPresetFilter | null>(null);
  const [isMiniCartOpen, setIsMiniCartOpen] = useState<boolean>(false);

  const [currentUser, setCurrentUser] = useState<UserProfile | null>(() => {
    const token = getStoredAccessToken();
    if (!token || token.startsWith('mock-jwt-')) {
      clearAuthTokens();
      return null;
    }
    return loadFromStorage<UserProfile | null>('roastrush_user', null);
  });
  const [authInitialized, setAuthInitialized] = useState<boolean>(false);

  // Sync activePage -> Browser URL (pushState) with Admin Role Guard
  const setActivePage = (page: ActivePage) => {
    if (page === 'ADMIN_DASHBOARD' && currentUser?.role !== 'ADMIN') {
      const fallbackPage: ActivePage = currentUser ? 'HOME' : 'LOGIN';
      showToast(
        'error',
        'Bạn cần đăng nhập bằng tài khoản Quản trị viên để truy cập trang quản trị.'
      );
      setActivePageState(fallbackPage);
      if (typeof window !== 'undefined') {
        window.history.pushState({ page: fallbackPage }, '', PAGE_TO_PATH[fallbackPage]);
        window.scrollTo({ top: 0, behavior: 'smooth' });
      }
      return;
    }
    setActivePageState(page);
    if (typeof window !== 'undefined') {
      const targetPath =
        page === 'PRODUCT_DETAIL' && selectedProduct
          ? `/products/${selectedProduct.slug}`
          : page === 'ADMIN_DASHBOARD'
          ? ADMIN_TAB_TO_PATH[adminActiveTab] || '/admin'
          : PAGE_TO_PATH[page] || '/';
      if (window.location.pathname !== targetPath) {
        window.history.pushState({ page }, '', targetPath);
      }
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  };

  // Sync adminActiveTab -> Browser Sub-route URL with Admin Role Guard
  const setAdminActiveTab = (tab: AdminTab) => {
    if (currentUser?.role !== 'ADMIN') {
      setActivePage('ADMIN_DASHBOARD');
      return;
    }
    setAdminActiveTabState(tab);
    setActivePageState('ADMIN_DASHBOARD');
    if (typeof window !== 'undefined') {
      const targetPath = ADMIN_TAB_TO_PATH[tab] || '/admin';
      if (window.location.pathname !== targetPath) {
        window.history.pushState({ page: 'ADMIN_DASHBOARD', adminTab: tab }, '', targetPath);
      }
    }
  };

  // Listen to Browser Back / Forward buttons (popstate)
  useEffect(() => {
    const handlePopState = () => {
      const parsed = parsePathToPageAndSlug(window.location.pathname, products);
      setActivePageState(parsed.page);
      setAdminActiveTabState(parsed.adminTab);
      if (parsed.product) {
        setSelectedProduct(parsed.product);
      }
    };
    window.addEventListener('popstate', handlePopState);
    return () => window.removeEventListener('popstate', handlePopState);
  }, [products]);

  const [campaign, setCampaign] = useState<FlashSaleCampaign>(EMPTY_LIVE_CAMPAIGN);
  const [cartItems, setCartItems] = useState<CartItem[]>(() =>
    loadFromStorage<CartItem[]>('roastrush_cart', [])
  );
  const [userFlashSaleQuota, setUserFlashSaleQuota] = useState<Record<string, number>>(() =>
    loadFromStorage<Record<string, number>>('roastrush_fs_quota', {})
  );
  const [orderHistory, setOrderHistory] = useState<Order[]>([]);
  const [reviews, setReviews] = useState<CustomerReview[]>([]);
  const [wishlistIds, setWishlistIds] = useState<string[]>(() =>
    loadFromStorage<string[]>('roastrush_wishlist', [])
  );
  const cartHydratedForUserRef = useRef<string | null>(null);
  const [vouchers, setVouchers] = useState<VoucherInfo[]>([]);
  const [paymentTransactions, setPaymentTransactions] = useState<PaymentTransaction[]>([]);
  const [customers, setCustomers] = useState<CustomerMember[]>([]);
  const [systemSettings, setSystemSettings] = useState<SystemSettingsConfig>(DEFAULT_SYSTEM_SETTINGS);
  const [userAddresses, setUserAddresses] = useState<UserAddress[]>([]);
  const [activeReservation, setActiveReservation] = useState<StockReservation | null>(() => {
    const saved = loadFromStorage<StockReservation | null>('roastrush_reservation', null);
    if (!saved || saved.status !== ReservationStatus.HOLDING) return null;
    const diffSec = Math.floor((new Date(saved.expiresAt).getTime() - Date.now()) / 1000);
    if (diffSec <= 0) return null;
    return { ...saved, remainingSeconds: diffSec };
  });

  const [selectedGrind, setSelectedGrind] = useState<Record<string, GrindOption>>({});
  const [appliedVoucher, setAppliedVoucher] = useState<VoucherInfo | null>(null);
  const [currentOrder, setCurrentOrder] = useState<Order | null>(null);
  const [selectedProvider, setSelectedProvider] = useState<PaymentProvider>(PaymentProvider.VNPAY);
  const [currentIdempotencyKey, setCurrentIdempotencyKey] = useState<string>(generateIdempotencyKey());
  const [processedIdempotencyKeys, setProcessedIdempotencyKeys] = useState<Set<string>>(new Set());
  const [toastMessage, setToastMessage] = useState<ToastNotification | null>(null);

  // Sync only safe user/cart preferences to localStorage (never persist Admin/Mock lists)
  useEffect(() => {
    if (currentUser) localStorage.setItem('roastrush_user', JSON.stringify(currentUser));
    else localStorage.removeItem('roastrush_user');
  }, [currentUser]);

  useEffect(() => {
    localStorage.setItem('roastrush_cart', JSON.stringify(cartItems));
  }, [cartItems]);

  useEffect(() => {
    localStorage.setItem('roastrush_fs_quota', JSON.stringify(userFlashSaleQuota));
  }, [userFlashSaleQuota]);

  useEffect(() => {
    if (!currentUser?.id || cartHydratedForUserRef.current !== currentUser.id) {
      return;
    }
    const timer = setTimeout(() => {
      void storefrontApi.syncCartApi(cartItems).catch(() => {});
    }, 350);
    return () => clearTimeout(timer);
  }, [cartItems, currentUser?.id]);

  useEffect(() => {
    localStorage.setItem('roastrush_wishlist', JSON.stringify(wishlistIds));
  }, [wishlistIds]);

  useEffect(() => {
    if (activeReservation) {
      localStorage.setItem('roastrush_reservation', JSON.stringify(activeReservation));
    } else {
      localStorage.removeItem('roastrush_reservation');
    }
  }, [activeReservation]);

  const showToast = (type: ToastNotification['type'], text: string) => {
    setToastMessage({ type, text });
    setTimeout(() => {
      setToastMessage((prev) => (prev?.text === text ? null : prev));
    }, 4000);
  };

  const dismissToast = () => setToastMessage(null);

  const openCatalogWithPreset = (preset: CatalogPresetFilter) => {
    setCatalogPreset(preset);
    setActivePage('CATALOG');
  };

  const openProductDetail = (product: Product) => {
    setSelectedProduct(product);
    setActivePageState('PRODUCT_DETAIL');
    if (typeof window !== 'undefined') {
      const targetPath = `/products/${product.slug}`;
      if (window.location.pathname !== targetPath) {
        window.history.pushState({ page: 'PRODUCT_DETAIL', slug: product.slug }, '', targetPath);
      }
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  };

  // ============================================================================
  // AUTHENTICATION, USER PROFILE & ROLE-BASED BACKEND SYNC
  // ============================================================================
  const loadPublicStorefrontData = async () => {
    setStorefrontLoading(true);
    setStorefrontError(null);
    try {
      const results = await Promise.allSettled([
        adminApi.getProductsApi(),
        adminApi.getActiveFlashSaleCampaignApi(),
        adminApi.getVouchersApi(),
        adminApi.getPublicSettingsApi(),
      ]);
      const [prodRes, campRes, vouchRes, pubSetRes] = results;

      if (prodRes.status === 'fulfilled' && prodRes.value.success && Array.isArray(prodRes.value.data)) {
        const nextProducts = prodRes.value.data;
        setProducts(nextProducts);
        if (typeof window !== 'undefined' && window.location.pathname.startsWith('/products/')) {
          const slug = window.location.pathname.replace('/products/', '').replace(/\/+$/, '');
          let found = nextProducts.find((p) => p.slug === slug || p.id === slug) || null;
          if (!found && slug) {
            try {
              const singleRes = await adminApi.getProductBySlugApi(slug);
              if (singleRes.success && singleRes.data) {
                found = singleRes.data;
              }
            } catch {
              found = null;
            }
          }
          if (found) {
            setSelectedProduct(found);
          } else {
            setActivePageState('NOT_FOUND');
          }
        }
      } else {
        setStorefrontError('Không thể tải danh mục sản phẩm từ máy chủ.');
      }
      if (campRes.status === 'fulfilled' && campRes.value.success && campRes.value.data) {
        setCampaign(campRes.value.data);
      }
      if (vouchRes.status === 'fulfilled' && vouchRes.value.success && Array.isArray(vouchRes.value.data)) {
        setVouchers(
          vouchRes.value.data.map((v) => ({
            code: v.code,
            description: v.description,
            discountType: v.discountType,
            value: v.discountValue,
            minOrderVnd: v.minOrderVnd,
            maxDiscountVnd: v.maxDiscountVnd ?? undefined,
            usageLimit: v.usageLimit ?? undefined,
            usedCount: v.usedCount ?? 0,
            startsAt: v.startsAt ?? undefined,
            expiresAt: v.expiresAt ?? undefined,
            active: v.active !== false,
          }))
        );
      }
      if (pubSetRes.status === 'fulfilled' && pubSetRes.value.success && pubSetRes.value.data) {
        setSystemSettings((prev) => ({
          ...prev,
          reservationTtlMinutes: pubSetRes.value.data.reservationTtlMinutes,
          freeShippingThresholdVnd: pubSetRes.value.data.freeShippingThresholdVnd,
          vnpayEnabled: pubSetRes.value.data.vnpayEnabled,
          momoEnabled: pubSetRes.value.data.momoEnabled,
          codEnabled: pubSetRes.value.data.codEnabled !== false,
          vietqrEnabled: pubSetRes.value.data.vietqrEnabled !== false,
        }));
      }
    } finally {
      setStorefrontLoading(false);
    }
  };

  const loadCustomerOrdersData = async (userId: string) => {
    try {
      const res = await adminApi.getMyOrdersApi(userId);
      if (res.success && Array.isArray(res.data)) {
        setOrderHistory(res.data);
      }
    } catch {
      // Keep current orders if transient network error
    }
  };

  const loadAdminDashboardData = async () => {
    await loadPublicStorefrontData();
    const results = await Promise.allSettled([
      adminApi.getCustomersApi(),
      adminApi.getOrdersListApi(),
      adminApi.getPaymentTransactionsListApi(),
      adminApi.getSystemSettingsApi(),
    ]);
    const [custRes, ordRes, payRes, setRes] = results;

    if (custRes.status === 'fulfilled' && custRes.value.success && Array.isArray(custRes.value.data)) {
      setCustomers(custRes.value.data);
    }
    if (ordRes.status === 'fulfilled' && ordRes.value.success && Array.isArray(ordRes.value.data)) {
      setOrderHistory(ordRes.value.data);
    }
    if (payRes.status === 'fulfilled' && payRes.value.success && Array.isArray(payRes.value.data)) {
      setPaymentTransactions(payRes.value.data);
    }
    if (setRes.status === 'fulfilled' && setRes.value.success && setRes.value.data) {
      setSystemSettings((prev) => ({
        ...prev,
        ...setRes.value.data,
        codEnabled: setRes.value.data.codEnabled !== false,
      }));
    }
  };

  const refreshCustomersFromBackend = async (userOverride?: UserProfile | null) => {
    const activeUser = userOverride !== undefined ? userOverride : currentUser;
    if (activeUser?.role === 'ADMIN') {
      await loadAdminDashboardData();
      return;
    }
    await loadPublicStorefrontData();
    if (activeUser?.id) {
      await loadCustomerOrdersData(activeUser.id);
    } else {
      setOrderHistory([]);
      setCustomers([]);
      setPaymentTransactions([]);
    }
  };

  const refreshUserAddresses = async () => {
    try {
      const addrRes = await authApi.getAddressesApi();
      if (addrRes.success && Array.isArray(addrRes.data)) {
        setUserAddresses(addrRes.data);
      }
    } catch {
      // Keep current address list on transient error
    }
  };

  const hydrateUserEngagementData = async (userId: string) => {
    void refreshUserAddresses();
    try {
      const wlRes = await storefrontApi.getWishlistApi();
      if (wlRes.success && Array.isArray(wlRes.data)) {
        const localGuestWl = loadFromStorage<string[]>('roastrush_wishlist', []);
        const missingLocal = localGuestWl.filter((pid) => !wlRes.data.includes(pid));
        let finalWishlist = wlRes.data;
        for (const pid of missingLocal) {
          try {
            const added = await storefrontApi.addWishlistApi(pid);
            if (added.success && Array.isArray(added.data)) {
              finalWishlist = added.data;
            }
          } catch {
            // Keep existing server list
          }
        }
        setWishlistIds(finalWishlist);
      }
    } catch {
      // Keep local wishlist fallback on transient failure
    }

    try {
      const cartRes = await storefrontApi.getCartApi();
      if (cartRes.success && Array.isArray(cartRes.data)) {
        const serverItems = cartRes.data;
        const guestItems = loadFromStorage<CartItem[]>('roastrush_cart', []);
        if (guestItems.length > 0 && serverItems.length === 0) {
          cartHydratedForUserRef.current = userId;
          setCartItems(guestItems);
          void storefrontApi.syncCartApi(guestItems).catch(() => {});
        } else {
          cartHydratedForUserRef.current = userId;
          setCartItems(serverItems);
        }
      } else {
        cartHydratedForUserRef.current = userId;
      }
    } catch {
      cartHydratedForUserRef.current = userId;
    }
  };

  useEffect(() => {
    let mounted = true;
    const bootstrap = async () => {
      await loadPublicStorefrontData();
      const token = getStoredAccessToken();
      if (token && !token.startsWith('mock-jwt-')) {
        try {
          const res = await authApi.getMeApi();
          if (mounted && res.success && res.data) {
            setCurrentUser(res.data);
            await hydrateUserEngagementData(res.data.id);
            if (res.data.role === 'ADMIN') {
              await loadAdminDashboardData();
            } else {
              await loadCustomerOrdersData(res.data.id);
            }
          }
        } catch (err) {
          const apiErr = extractBackendApiError(err);
          if (mounted && (apiErr.isBackendError || (axios.isAxiosError(err) && err.response?.status === 401))) {
            clearAuthTokens();
            setCurrentUser(null);
            setOrderHistory([]);
          }
        }
      } else {
        clearAuthTokens();
        if (mounted) {
          setCurrentUser(null);
          setOrderHistory([]);
        }
      }
      if (mounted) {
        setAuthInitialized(true);
      }
    };
    void bootstrap();
    return () => {
      mounted = false;
    };
  }, []);

  useEffect(() => {
    if (typeof window === 'undefined') return;
    const handleSessionExpired = () => {
      clearAuthTokens();
      setCurrentUser(null);
      setOrderHistory([]);
      setCustomers([]);
      setPaymentTransactions([]);
      setUserAddresses([]);
      setActiveReservation(null);
      setAppliedVoucher(null);
      localStorage.removeItem('roastrush_reservation');
      showToast('warn', 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.');
      setActivePage('LOGIN');
    };
    window.addEventListener(SESSION_EXPIRED_EVENT, handleSessionExpired);
    return () => window.removeEventListener(SESSION_EXPIRED_EVENT, handleSessionExpired);
  }, []);

  useEffect(() => {
    if (!authInitialized) return;
    if (activePage === 'ADMIN_DASHBOARD' && currentUser?.role !== 'ADMIN') {
      const target: ActivePage = currentUser ? 'HOME' : 'LOGIN';
      showToast('error', 'Bạn cần đăng nhập bằng tài khoản Quản trị viên để truy cập trang này.');
      setActivePageState(target);
      if (typeof window !== 'undefined') {
        window.history.replaceState({ page: target }, '', PAGE_TO_PATH[target]);
      }
    }
  }, [authInitialized, activePage, currentUser]);

  const loginUser = async (email: string, password: string, rememberMe = true) => {
    try {
      const res = await authApi.loginApi({ email: email.trim(), password, rememberMe });
      if (res.success && res.data) {
        const { accessToken, refreshToken, user } = res.data;
        saveAuthTokens(accessToken, refreshToken, rememberMe);
        setCurrentUser(user);
        showToast('success', `Xin chào ${user.fullName}! Đăng nhập thành công.`);
        void hydrateUserEngagementData(user.id);
        void refreshCustomersFromBackend(user);
        setActivePage(user.role === 'ADMIN' ? 'ADMIN_DASHBOARD' : 'HOME');
        return;
      }
      showToast('error', 'Đăng nhập không thành công. Vui lòng thử lại.');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError
          ? apiErr.message || 'Email hoặc mật khẩu không chính xác.'
          : 'Không thể kết nối đến máy chủ xác thực. Vui lòng kiểm tra Backend.'
      );
    }
  };

  const registerUser = async (
    fullName: string,
    email: string,
    phone: string,
    password: string
  ) => {
    try {
      const res = await authApi.registerApi({
        fullName: fullName.trim(),
        email: email.trim(),
        phone: phone.trim(),
        password,
      });
      if (res.success && res.data) {
        const { accessToken, refreshToken, user } = res.data;
        saveAuthTokens(accessToken, refreshToken, true);
        setCurrentUser(user);
        await hydrateUserEngagementData(user.id);
        await refreshCustomersFromBackend(user);
        showToast('success', `Đăng ký tài khoản thành công! Chào mừng ${user.fullName}.`);
        setActivePage('HOME');
        return;
      }
      showToast('error', 'Không thể đăng ký tài khoản. Vui lòng thử lại.');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError
          ? apiErr.message || 'Không thể đăng ký tài khoản. Vui lòng thử lại.'
          : 'Không thể kết nối đến máy chủ đăng ký. Vui lòng thử lại sau.'
      );
    }
  };

  const updateUserProfile = async (updates: Partial<UserProfile>) => {
    if (!currentUser) return;
    const merged: UserProfile = { ...currentUser, ...updates };
    try {
      const res = await authApi.updateProfileApi({
        fullName: merged.fullName,
        phone: merged.phone,
        defaultAddress: merged.defaultAddress,
      });
      if (res.success && res.data) {
        setCurrentUser(res.data);
        void refreshCustomersFromBackend(res.data);
        showToast('success', 'Đã lưu thông tin hồ sơ tài khoản!');
        return;
      }
      showToast('error', 'Không thể lưu thông tin hồ sơ.');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError
          ? apiErr.message || 'Không thể cập nhật hồ sơ.'
          : 'Mất kết nối máy chủ khi cập nhật hồ sơ.'
      );
    }
  };

  const createCustomerMember = async (input: {
    name: string;
    email: string;
    phone: string;
    address: string;
    tier?: CustomerMember['tier'];
  }): Promise<boolean> => {
    const emailNormalized = input.email.trim().toLowerCase();
    if (!input.name.trim() || !emailNormalized) return false;

    try {
      const res = await adminApi.createCustomerApi({
        name: input.name.trim(),
        email: emailNormalized,
        phone: input.phone.trim() || '0900000000',
        address: input.address.trim() || 'TP. Hồ Chí Minh',
        tier: input.tier || 'MEMBER',
      });
      if (res.success && res.data) {
        setCustomers((prev) => [res.data, ...prev.filter((c) => c.id !== res.data.id)]);
        showToast('success', `Đã thêm hội viên "${res.data.name}" vào hệ thống!`);
        return true;
      }
      showToast('error', 'Không thể thêm hội viên.');
      return false;
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        apiErr.isBackendError ? 'warn' : 'error',
        apiErr.isBackendError
          ? apiErr.message || `Email ${emailNormalized} đã tồn tại trong hệ thống.`
          : 'Không thể kết nối máy chủ để tạo hội viên.'
      );
      return false;
    }
  };

  const updateCustomerTierAndStatus = async (
    customerId: string,
    tier: CustomerMember['tier'],
    status: CustomerMember['status']
  ) => {
    try {
      const res = await adminApi.updateCustomerTierStatusApi(customerId, tier, status);
      if (res.success && res.data) {
        setCustomers((prev) => prev.map((c) => (c.id === customerId ? res.data : c)));
        showToast('success', 'Đã cập nhật hạng thẻ & trạng thái hội viên!');
        return;
      }
      showToast('error', 'Không thể cập nhật thông tin hội viên.');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError
          ? apiErr.message || 'Không thể cập nhật hội viên.'
          : 'Mất kết nối máy chủ khi cập nhật hội viên.'
      );
    }
  };

  const updateSystemSettings = async (updates: Partial<SystemSettingsConfig>): Promise<boolean> => {
    const next = { ...systemSettings, ...updates };
    try {
      const res = await adminApi.updateSystemSettingsApi(next);
      if (res.success) {
        if (res.data) {
          setSystemSettings({
            reservationTtlMinutes: res.data.reservationTtlMinutes,
            freeShippingThresholdVnd: res.data.freeShippingThresholdVnd,
            vnpayEnabled: res.data.vnpayEnabled,
            vnpayVerifyHmac: res.data.vnpayVerifyHmac,
            momoEnabled: res.data.momoEnabled,
            momoVerifyHmac: res.data.momoVerifyHmac,
            codEnabled: res.data.codEnabled !== false,
            vietqrEnabled: res.data.vietqrEnabled !== false,
          });
        } else {
          setSystemSettings(next);
        }
        showToast('success', 'Đã lưu cấu hình vận hành hệ thống!');
        return true;
      }
      showToast('error', 'Không thể lưu cấu hình hệ thống.');
      return false;
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError
          ? apiErr.message || 'Không có quyền hoặc dữ liệu cấu hình không hợp lệ.'
          : 'Mất kết nối máy chủ khi lưu cấu hình.'
      );
      return false;
    }
  };

  const logoutUser = (options?: {
    skipRemote?: boolean;
    targetPage?: ActivePage;
    silent?: boolean;
  }) => {
    const refreshToken = getStoredRefreshToken();
    const accessToken = getStoredAccessToken();
    if (!options?.skipRemote && (refreshToken || accessToken)) {
      void authApi.logoutApi(refreshToken, accessToken).catch(() => {});
    }
    clearAuthTokens();
    cartHydratedForUserRef.current = null;
    setCurrentUser(null);
    setOrderHistory([]);
    setCustomers([]);
    setPaymentTransactions([]);
    setUserAddresses([]);
    setWishlistIds([]);
    setCartItems([]);
    setUserFlashSaleQuota({});
    setActiveReservation(null);
    setAppliedVoucher(null);
    localStorage.removeItem('roastrush_wishlist');
    localStorage.removeItem('roastrush_cart');
    localStorage.removeItem('roastrush_fs_quota');
    localStorage.removeItem('roastrush_reservation');
    if (!options?.silent) {
      showToast('warn', 'Bạn đã đăng xuất khỏi hệ thống.');
    }
    setActivePage(options?.targetPage || 'HOME');
  };

  const setGrindForProduct = (productId: string, grind: GrindOption) => {
    setSelectedGrind((prev) => ({ ...prev, [productId]: grind }));
  };

  const toggleWishlist = (productId: string) => {
    const exists = wishlistIds.includes(productId);
    const prod = products.find((p) => p.id === productId);
    setWishlistIds((prev) =>
      exists ? prev.filter((id) => id !== productId) : [productId, ...prev]
    );
    if (currentUser?.id) {
      if (exists) {
        void storefrontApi.removeWishlistApi(productId).catch(() => {});
      } else {
        void storefrontApi.addWishlistApi(productId).catch(() => {});
      }
    }
    if (exists) {
      showToast('warn', `Đã bỏ "${prod?.name || 'sản phẩm'}" khỏi danh sách Yêu thích.`);
    } else {
      showToast('success', `Đã lưu "${prod?.name || 'sản phẩm'}" vào danh sách Yêu thích!`);
    }
  };

  // ============================================================================
  // REVIEWS & ADMIN OPERATIONS
  // ============================================================================
  const addProductReview = async (
    productId: string,
    rating: number,
    brewMethod: string,
    comment: string
  ): Promise<CustomerReview | null> => {
    if (!currentUser) {
      showToast('warn', 'Vui lòng đăng nhập tài khoản để gửi đánh giá sản phẩm.');
      return null;
    }
    try {
      const res = await storefrontApi.createProductReviewApi(productId, {
        rating,
        brewMethod,
        comment,
        authorName: currentUser.fullName,
      });
      if (res.success && res.data) {
        const created: CustomerReview = {
          id: res.data.id,
          productId: res.data.productId,
          authorName: res.data.authorName,
          rating: res.data.rating,
          brewMethod: res.data.brewMethod,
          comment: res.data.comment,
          createdAt: res.data.createdAt,
        };
        setReviews((prev) => [created, ...prev]);
        showToast('success', 'Cảm ơn bạn đã gửi đánh giá hương vị cho mẻ rang này!');
        return created;
      }
      showToast('error', 'Không thể gửi đánh giá lúc này.');
      return null;
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Không thể lưu đánh giá.' : 'Lỗi kết nối máy chủ đánh giá.'
      );
      return null;
    }
  };

  const updateProductStock = async (productId: string, newAvailableStock: number) => {
    const nextStock = Math.max(0, newAvailableStock);
    try {
      const res = await adminApi.updateSkuInventoryApi(productId, nextStock);
      if (res.success && res.data) {
        setProducts((prev) => prev.map((p) => (p.id === productId ? res.data : p)));
        showToast('success', 'Đã cập nhật tồn kho sản phẩm thành công!');
        return;
      }
      showToast('error', 'Không thể cập nhật tồn kho sản phẩm.');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Không thể cập nhật tồn kho.' : 'Mất kết nối máy chủ khi cập nhật tồn kho.'
      );
    }
  };

  const updateProductPriceAndStatus = async (productId: string, newPriceVnd: number, active: boolean) => {
    const safePrice = Math.max(10000, newPriceVnd);
    try {
      const res = await adminApi.updateProductApi(productId, { basePriceVnd: safePrice, active });
      if (res.success && res.data) {
        setProducts((prev) => prev.map((p) => (p.id === productId ? res.data : p)));
        showToast('success', 'Đã cập nhật giá bán và trạng thái kinh doanh!');
        return;
      }
      showToast('error', 'Không thể cập nhật giá bán.');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Không thể cập nhật sản phẩm.' : 'Mất kết nối máy chủ khi cập nhật sản phẩm.'
      );
    }
  };

  const updateFullProduct = async (
    productId: string,
    updates: Partial<Product>,
    skuUpdates?: { basePriceVnd?: number; availableStock?: number }
  ) => {
    try {
      const res = await adminApi.updateProductApi(productId, {
        name: updates.name,
        originCountry: updates.coffeeMetadata?.originCountry,
        region: updates.coffeeMetadata?.region,
        varietal: updates.coffeeMetadata?.varietal,
        altitudeMasl: updates.coffeeMetadata?.altitudeMasl,
        cuppingScore: updates.coffeeMetadata?.cuppingScore,
        roastLevel: updates.coffeeMetadata?.roastLevel,
        processMethod: updates.coffeeMetadata?.processMethod,
        basePriceVnd: skuUpdates?.basePriceVnd,
        availableStock: skuUpdates?.availableStock,
        active: updates.active,
        shortDescription: updates.shortDescription,
        tastingNotes: updates.coffeeMetadata?.tastingNotes,
      });
      if (res.success && res.data) {
        setProducts((prev) => prev.map((p) => (p.id === productId ? res.data : p)));
        showToast('success', 'Đã lưu thông tin chi tiết sản phẩm!');
        return;
      }
      showToast('error', 'Không thể lưu chi tiết sản phẩm.');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Không thể lưu sản phẩm.' : 'Mất kết nối máy chủ khi lưu sản phẩm.'
      );
    }
  };

  const createNewProduct = async (input: NewProductInput): Promise<boolean> => {
    const skuCode =
      input.skuCode?.trim() ||
      `RR-${input.originCountry.slice(0, 3).toUpperCase()}-${Math.floor(100 + Math.random() * 900)}`;
    try {
      const res = await adminApi.createProductApi({
        name: input.name,
        originCountry: input.originCountry,
        region: input.region,
        varietal: input.varietal,
        altitudeMasl: input.altitudeMasl,
        cuppingScore: input.cuppingScore,
        roastLevel: input.roastLevel,
        processMethod: input.processMethod,
        basePriceVnd: input.basePriceVnd,
        availableStock: input.availableStock,
        shortDescription: input.shortDescription,
        thumbnailUrl: input.thumbnailUrl,
        tastingNotes: input.tastingNotes,
        category: input.category,
        supplierName: input.supplierName,
        skuCode,
      });
      if (res.success && res.data) {
        setProducts((prev) => [
          res.data,
          ...prev.filter(
            (p) => p.skus[0]?.skuCode !== res.data.skus[0]?.skuCode && p.id !== res.data.id
          ),
        ]);
        showToast('success', `Đã thêm sản phẩm "${res.data.name}" vào danh mục!`);
        return true;
      }
      showToast('error', 'Không thể tạo sản phẩm mới.');
      return false;
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Không thể tạo sản phẩm.' : 'Mất kết nối máy chủ khi tạo sản phẩm.'
      );
      return false;
    }
  };

  const updateFlashSaleStock = async (flashSaleItemId: string, newRemainingStock: number) => {
    const safeStock = Math.max(0, newRemainingStock);
    try {
      const res = await adminApi.updateFlashSaleItemApi(flashSaleItemId, { remainingStock: safeStock });
      if (res.success && res.data) {
        setCampaign((prev) => ({
          ...prev,
          items: prev.items.map((item) => (item.id === flashSaleItemId ? res.data : item)),
        }));
        showToast('success', 'Đã cập nhật số suất Flash Sale trên Redis!');
        return;
      }
      showToast('error', 'Không thể cập nhật số suất Flash Sale.');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Không thể cập nhật Flash Sale.' : 'Mất kết nối máy chủ Flash Sale.'
      );
    }
  };

  const updateFlashSaleItemConfig = async (
    flashSaleItemId: string,
    salePriceVnd: number,
    maxPerCustomer: number
  ) => {
    const safePrice = Math.max(10000, salePriceVnd);
    const safeMax = Math.max(1, maxPerCustomer);
    try {
      const res = await adminApi.updateFlashSaleItemApi(flashSaleItemId, {
        salePriceVnd: safePrice,
        maxPerCustomer: safeMax,
      });
      if (res.success && res.data) {
        setCampaign((prev) => ({
          ...prev,
          items: prev.items.map((item) => (item.id === flashSaleItemId ? res.data : item)),
        }));
        showToast('success', 'Đã lưu cấu hình giá Flash Sale và hạn mức mua!');
        return;
      }
      showToast('error', 'Không thể lưu cấu hình Flash Sale.');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Không thể lưu cấu hình Flash Sale.' : 'Mất kết nối máy chủ Flash Sale.'
      );
    }
  };

  const createNewFlashSaleItem = async (input: NewFlashSaleItemInput): Promise<boolean> => {
    const prod = products.find((p) => p.id === input.productId);
    if (!prod || !prod.skus[0]) {
      showToast('error', 'Không tìm thấy sản phẩm hoặc SKU hợp lệ.');
      return false;
    }
    const sku = prod.skus[0];
    const safeSalePrice = Math.min(sku.basePriceVnd - 10000, Math.max(10000, input.salePriceVnd));
    const safeStock = Math.max(1, input.totalAllocatedStock);
    const safeMax = Math.max(1, input.maxPerCustomer);

    try {
      await adminApi.addFlashSaleItemApi(input.campaignId || campaign.id, {
        productId: prod.id,
        salePriceVnd: safeSalePrice,
        totalAllocatedStock: safeStock,
        maxPerCustomer: safeMax,
      });
      const campRes = await adminApi.getActiveFlashSaleCampaignApi();
      if (campRes.success && campRes.data) {
        setCampaign(campRes.data);
      }
      showToast('success', `Đã kích hoạt Flash Sale cho "${prod.name}" lên Redis!`);
      return true;
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Không thể thêm sản phẩm Flash Sale.' : 'Mất kết nối máy chủ Flash Sale.'
      );
      return false;
    }
  };

  const warmupFlashSaleRedis = async () => {
    try {
      await adminApi.warmupFlashSaleRedisApi(campaign.id);
      const campRes = await adminApi.getActiveFlashSaleCampaignApi();
      if (campRes.success && campRes.data) {
        setCampaign(campRes.data);
      }
      setUserFlashSaleQuota({});
      showToast('success', 'Đã đồng bộ (Warm-up) toàn bộ suất tồn kho Flash Sale lên Redis Cluster!');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Không thể warm-up Redis.' : 'Mất kết nối máy chủ khi đồng bộ Redis.'
      );
    }
  };

  const updateOrderStatus = async (orderId: string, status: OrderStatus) => {
    const target = orderHistory.find((o) => o.id === orderId);
    if (!target) return;
    try {
      const res = await adminApi.updateOrderStatusApi(target.orderCode, status);
      if (res.success && res.data) {
        setOrderHistory((prev) => prev.map((ord) => (ord.id === orderId ? res.data : ord)));
        showToast('success', `Đã chuyển trạng thái đơn hàng sang ${status}.`);
        return;
      }
      showToast('error', 'Không thể cập nhật trạng thái đơn hàng.');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Không thể cập nhật đơn hàng.' : 'Mất kết nối máy chủ đơn hàng.'
      );
    }
  };

  const bulkUpdateOrderStatus = async (orderIds: string[], status: OrderStatus) => {
    if (orderIds.length === 0) return;
    const idSet = new Set(orderIds);
    const codes = orderHistory.filter((o) => idSet.has(o.id)).map((o) => o.orderCode);
    if (codes.length === 0) return;
    try {
      const res = await adminApi.bulkUpdateOrderStatusApi(codes, status);
      if (res.success) {
        setOrderHistory((prev) =>
          prev.map((ord) => (idSet.has(ord.id) ? { ...ord, status } : ord))
        );
        showToast('success', `Đã cập nhật hàng loạt ${codes.length} đơn hàng sang ${status}!`);
        return;
      }
      showToast('error', 'Không thể cập nhật hàng loạt đơn hàng.');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Cập nhật hàng loạt thất bại.' : 'Mất kết nối máy chủ đơn hàng.'
      );
    }
  };

  const createVoucher = async (v: VoucherInfo) => {
    const normalizedCode = v.code.trim().toUpperCase();
    if (!normalizedCode) return;
    try {
      const res = await adminApi.createVoucherApi({
        code: normalizedCode,
        description: v.description,
        discountType: v.discountType,
        discountValue: v.value,
        minOrderVnd: v.minOrderVnd,
        maxDiscountVnd: v.maxDiscountVnd ?? null,
        usageLimit: v.usageLimit ?? null,
        startsAt: v.startsAt ?? null,
        expiresAt: v.expiresAt ?? null,
        active: v.active !== false,
      });
      if (res.success) {
        setVouchers((prev) => {
          const filtered = prev.filter((item) => item.code !== normalizedCode);
          return [{ ...v, code: normalizedCode }, ...filtered];
        });
        showToast('success', `Đã tạo mới mã giảm giá ${normalizedCode}!`);
        return;
      }
      showToast('error', 'Không thể tạo mã giảm giá.');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Không thể tạo mã giảm giá.' : 'Mất kết nối máy chủ khuyến mãi.'
      );
    }
  };

  const deleteVoucher = async (code: string) => {
    try {
      const res = await adminApi.deleteVoucherApi(code);
      if (res.success) {
        setVouchers((prev) => prev.filter((v) => v.code !== code));
        if (appliedVoucher?.code === code) {
          setAppliedVoucher(null);
        }
        showToast('warn', `Đã xóa mã giảm giá ${code}.`);
        return;
      }
      showToast('error', 'Không thể xóa mã giảm giá.');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Không thể xóa mã giảm giá.' : 'Mất kết nối máy chủ khuyến mãi.'
      );
    }
  };

  const cancelOrderByCustomer = async (orderId: string) => {
    const target = orderHistory.find((o) => o.id === orderId);
    if (!target) return;
    try {
      const res = await adminApi.cancelOrderApi(target.orderCode);
      if (res.success && res.data) {
        setOrderHistory((prev) => prev.map((ord) => (ord.id === orderId ? res.data : ord)));
        if (activeReservation?.orderCode === target.orderCode) {
          setActiveReservation(null);
        }
        showToast('warn', 'Đã hủy đơn hàng theo yêu cầu của bạn.');
        return;
      }
      showToast('error', 'Không thể hủy đơn hàng.');
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Không thể hủy đơn hàng.' : 'Mất kết nối máy chủ đơn hàng.'
      );
    }
  };

  // ============================================================================
  // 15-MINUTE RESERVATION COUNTDOWN TIMER
  // ============================================================================
  useEffect(() => {
    if (!activeReservation || activeReservation.status !== ReservationStatus.HOLDING) {
      return;
    }

    const timer = setInterval(() => {
      setActiveReservation((prev) => {
        if (!prev || prev.status !== ReservationStatus.HOLDING) return prev;

        if (prev.remainingSeconds <= 1) {
          handleExpireReservation(prev);
          return {
            ...prev,
            remainingSeconds: 0,
            status: ReservationStatus.EXPIRED,
          };
        }

        return {
          ...prev,
          remainingSeconds: prev.remainingSeconds - 1,
        };
      });
    }, 1000);

    return () => clearInterval(timer);
  }, [activeReservation?.reservationId, activeReservation?.status]);

  const handleExpireReservation = (reservation: StockReservation) => {
    if (reservation.flashSaleItemId) {
      setCampaign((prev) => ({
        ...prev,
        items: prev.items.map((item) =>
          item.id === reservation.flashSaleItemId
            ? { ...item, remainingStock: item.remainingStock + reservation.quantity }
            : item
        ),
      }));

      setUserFlashSaleQuota((prev) => ({
        ...prev,
        [reservation.flashSaleItemId!]: Math.max(
          0,
          (prev[reservation.flashSaleItemId!] || 0) - reservation.quantity
        ),
      }));
    }

    setCurrentOrder((prev) =>
      prev ? { ...prev, status: OrderStatus.EXPIRED, expiredAt: new Date().toISOString() } : prev
    );
    showToast(
      'error',
      `Đã hết thời gian giữ đơn hàng (15 phút). Sản phẩm Flash Sale đã được hoàn lại kho.`
    );
  };

  // ============================================================================
  // FLASH SALE & SHOPPING CART ACTIONS (Bug 3 Fixed: Composite Item Identity)
  // ============================================================================
  const isSameCartLine = (a: CartItem, b: CartItem): boolean =>
    a.skuId === b.skuId &&
    a.isFlashSaleApplied === b.isFlashSaleApplied &&
    a.grindOption === b.grindOption &&
    a.weightGrams === b.weightGrams;

  const rushFlashSaleItem = async (item: FlashSaleItem) => {
    const boughtCount = userFlashSaleQuota[item.id] || 0;
    const actorUserId = currentUser?.id || getGuestSessionId();

    if (boughtCount + 1 > item.maxPerCustomer) {
      showToast('warn', `Sản phẩm ưu đãi này giới hạn tối đa ${item.maxPerCustomer} túi mỗi khách hàng.`);
      return;
    }

    if (item.remainingStock <= 0) {
      showToast('error', 'Sản phẩm này vừa hết suất Flash Sale.');
      return;
    }

    let backendRemaining: number | undefined;
    let backendOrderCode: string | undefined;
    let backendReservationId: string | undefined;
    let backendExpiresAt: string | undefined;

    try {
      const orderRes = await adminApi.createOrderReservationApi({
        userId: actorUserId,
        skuId: item.skuId,
        flashSaleItemId: item.id,
        productName: item.productName,
        skuCode: item.skuCode,
        quantity: 1,
        recipientName: currentUser?.fullName || 'Khách hàng RoastRush',
        recipientPhone: currentUser?.phone || '0900000000',
        streetAddress: currentUser?.defaultAddress || 'Chờ cập nhật địa chỉ giao hàng',
        totalPayableVnd: item.salePriceVnd,
        ttlMinutes: systemSettings.reservationTtlMinutes || 15,
      });
      if (orderRes.success && orderRes.data) {
        backendOrderCode = orderRes.data.orderCode;
        backendReservationId = orderRes.data.reservationId;
        backendExpiresAt = orderRes.data.expiresAt;
      }

      const campRes = await adminApi.getActiveFlashSaleCampaignApi();
      if (campRes.success && campRes.data) {
        const refreshedItem = campRes.data.items.find((x) => x.id === item.id);
        if (refreshedItem) {
          backendRemaining = refreshedItem.remainingStock;
        }
      }
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError
          ? apiErr.message || 'Không thể giữ suất Flash Sale lúc này.'
          : 'Không thể kết nối máy chủ Flash Sale. Vui lòng thử lại sau.'
      );
      return;
    }

    setCampaign((prev) => ({
      ...prev,
      items: prev.items.map((x) =>
        x.id === item.id
          ? {
              ...x,
              remainingStock:
                backendRemaining !== undefined ? backendRemaining : Math.max(0, x.remainingStock - 1),
            }
          : x
      ),
    }));

    setUserFlashSaleQuota((prev) => ({
      ...prev,
      [item.id]: (prev[item.id] || 0) + 1,
    }));

    const newLine: CartItem = {
      skuId: item.skuId,
      productId: item.id,
      productName: item.productName,
      skuCode: item.skuCode,
      thumbnailUrl: item.thumbnailUrl,
      weightGrams: 250,
      grindOption: GrindOption.WHOLE_BEAN,
      quantity: 1,
      unitPriceVnd: item.salePriceVnd,
      isFlashSaleApplied: true,
      flashSaleItemId: item.id,
      subtotalVnd: item.salePriceVnd,
      maxAllowedQuantity: item.maxPerCustomer,
    };

    setCartItems((prev) => {
      const existing = prev.find((c) => isSameCartLine(c, newLine));
      if (existing) {
        return prev.map((c) =>
          isSameCartLine(c, newLine)
            ? {
                ...c,
                quantity: c.quantity + 1,
                subtotalVnd: (c.quantity + 1) * c.unitPriceVnd,
              }
            : c
        );
      }
      return [...prev, newLine];
    });

    const ttlMinutes = systemSettings.reservationTtlMinutes || 15;
    const now = new Date();
    const expires = backendExpiresAt ? new Date(backendExpiresAt) : new Date(now.getTime() + ttlMinutes * 60 * 1000);
    const orderCode =
      backendOrderCode ||
      `RR${String(now.getMonth() + 1).padStart(2, '0')}${String(
        now.getDate()
      ).padStart(2, '0')}-${Math.floor(1000 + Math.random() * 9000)}`;

    const reservation: StockReservation = {
      reservationId: backendReservationId || `res-${Date.now()}`,
      orderCode,
      userId: actorUserId,
      skuId: item.skuId,
      flashSaleItemId: item.id,
      quantity: 1,
      status: ReservationStatus.HOLDING,
      lockedPriceVnd: item.salePriceVnd,
      reservedAt: now.toISOString(),
      expiresAt: expires.toISOString(),
      remainingSeconds: Math.max(1, Math.floor((expires.getTime() - now.getTime()) / 1000)),
    };

    if (
      activeReservation?.reservationId &&
      activeReservation.status === ReservationStatus.HOLDING &&
      !activeReservation.reservationId.startsWith('res-17')
    ) {
      void adminApi.cancelReservationApi(activeReservation.reservationId).catch(() => {});
    }

    setActiveReservation(reservation);
    setCurrentIdempotencyKey(generateIdempotencyKey());
    setIsMiniCartOpen(true);

    showToast(
      'success',
      `Đã thêm "${item.productName}" vào giỏ! Đơn hàng được giữ giá ưu đãi trong ${ttlMinutes} phút.`
    );
  };

  const addCatalogProductToCart = (
    product: Product,
    customQuantity = 1,
    customWeight = 250,
    selectedSku?: ProductSku
  ) => {
    const matchedByWeight = product.skus.find((s) => s.weightGrams === customWeight);
    const sku = selectedSku || matchedByWeight || product.skus[0];
    if (!sku || sku.availableStock <= 0) {
      showToast('error', `Sản phẩm "${product.name}" hiện đã hết hàng.`);
      return;
    }

    const grind = selectedGrind[product.id] || GrindOption.WHOLE_BEAN;
    const effectiveWeight = selectedSku ? sku.weightGrams : matchedByWeight ? matchedByWeight.weightGrams : customWeight;
    const weightMultiplier = !selectedSku && !matchedByWeight
      ? (customWeight === 500 ? 1.9 : customWeight === 1000 ? 3.6 : 1)
      : 1;
    const unitPrice = Math.round(sku.basePriceVnd * weightMultiplier);
    const safeQuantity = Math.max(1, Math.min(customQuantity, sku.availableStock));

    const newLine: CartItem = {
      skuId: sku.id,
      productId: product.id,
      productName: product.name,
      skuCode: sku.skuCode,
      thumbnailUrl: product.thumbnailUrl,
      weightGrams: effectiveWeight,
      grindOption: grind,
      quantity: safeQuantity,
      unitPriceVnd: unitPrice,
      isFlashSaleApplied: false,
      subtotalVnd: unitPrice * safeQuantity,
      maxAllowedQuantity: sku.availableStock,
    };

    setCartItems((prev) => {
      const existing = prev.find((c) => isSameCartLine(c, newLine));
      if (existing) {
        const nextQty = Math.min(sku.availableStock, existing.quantity + safeQuantity);
        return prev.map((c) =>
          isSameCartLine(c, newLine)
            ? { ...c, quantity: nextQty, subtotalVnd: nextQty * c.unitPriceVnd }
            : c
        );
      }
      return [...prev, newLine];
    });

    setIsMiniCartOpen(true);
    showToast('success', `Đã thêm ${safeQuantity} túi "${product.name}" (${effectiveWeight}g) vào giỏ hàng.`);
  };

  const updateCartItemQuantity = async (itemTarget: CartItem, delta: number) => {
    const nextQty = itemTarget.quantity + delta;

    if (nextQty <= 0) {
      await removeCartItem(itemTarget);
      return;
    }

    if (nextQty > itemTarget.maxAllowedQuantity) {
      showToast('warn', `Tối đa ${itemTarget.maxAllowedQuantity} sản phẩm cho mặt hàng này.`);
      return;
    }

    // If Flash Sale item, sync Redis remainingStock & userQuota with BE
    if (itemTarget.isFlashSaleApplied && itemTarget.flashSaleItemId) {
      const fsItem = campaign.items.find((x) => x.id === itemTarget.flashSaleItemId);
      if (delta > 0 && fsItem && fsItem.remainingStock < delta) {
        showToast('error', 'Đã hết suất Flash Sale tồn kho cho sản phẩm này!');
        return;
      }
      const actorUserId = currentUser?.id || getGuestSessionId();
      try {
        if (delta > 0) {
          await adminApi.reserveFlashSaleApi({
            flashSaleItemId: itemTarget.flashSaleItemId,
            userId: actorUserId,
            quantity: delta,
          });
        } else {
          await adminApi.releaseFlashSaleApi({
            flashSaleItemId: itemTarget.flashSaleItemId,
            userId: actorUserId,
            quantity: Math.abs(delta),
          });
        }
      } catch (err) {
        const apiErr = extractBackendApiError(err);
        showToast(
          'error',
          apiErr.isBackendError ? apiErr.message || 'Không thể cập nhật suất giữ chỗ Flash Sale.' : 'Mất kết nối máy chủ Flash Sale.'
        );
        return;
      }

      setCampaign((prev) => ({
        ...prev,
        items: prev.items.map((x) =>
          x.id === itemTarget.flashSaleItemId
            ? { ...x, remainingStock: Math.max(0, x.remainingStock - delta) }
            : x
        ),
      }));

      setUserFlashSaleQuota((prev) => ({
        ...prev,
        [itemTarget.flashSaleItemId!]: Math.max(
          0,
          (prev[itemTarget.flashSaleItemId!] || 0) + delta
        ),
      }));
    }

    setCartItems((prev) =>
      prev.map((item) =>
        isSameCartLine(item, itemTarget)
          ? {
              ...item,
              quantity: nextQty,
              subtotalVnd: nextQty * item.unitPriceVnd,
            }
          : item
      )
    );
    setCurrentIdempotencyKey(generateIdempotencyKey());
  };

  const removeCartItem = async (itemTarget: CartItem) => {
    const actorUserId = currentUser?.id || getGuestSessionId();
    if (itemTarget.isFlashSaleApplied && itemTarget.flashSaleItemId) {
      void adminApi
        .releaseFlashSaleApi({
          flashSaleItemId: itemTarget.flashSaleItemId,
          userId: actorUserId,
          quantity: itemTarget.quantity,
        })
        .catch(() => {});
      setCampaign((prev) => ({
        ...prev,
        items: prev.items.map((x) =>
          x.id === itemTarget.flashSaleItemId
            ? { ...x, remainingStock: x.remainingStock + itemTarget.quantity }
            : x
        ),
      }));
      setUserFlashSaleQuota((prev) => ({
        ...prev,
        [itemTarget.flashSaleItemId!]: Math.max(
          0,
          (prev[itemTarget.flashSaleItemId!] || 0) - itemTarget.quantity
        ),
      }));
    }

    const remainingLines = cartItems.filter((i) => !isSameCartLine(i, itemTarget));
    setCartItems(remainingLines);
    if (remainingLines.length === 0 && activeReservation?.reservationId && !activeReservation.reservationId.startsWith('res-17')) {
      void adminApi.cancelReservationApi(activeReservation.reservationId).catch(() => {});
      setActiveReservation(null);
    }
    setCurrentIdempotencyKey(generateIdempotencyKey());
  };

  const manualReleaseReservation = () => {
    if (activeReservation?.reservationId && !activeReservation.reservationId.startsWith('res-17')) {
      void adminApi.cancelReservationApi(activeReservation.reservationId).catch(() => {});
    }

    // Return all Flash Sale items in cart back to campaign stock + backend Redis
    const actorUserId = currentUser?.id || getGuestSessionId();
    cartItems.forEach((c) => {
      if (c.isFlashSaleApplied && c.flashSaleItemId) {
        void adminApi
          .releaseFlashSaleApi({
            flashSaleItemId: c.flashSaleItemId,
            userId: actorUserId,
            quantity: c.quantity,
          })
          .catch(() => {});
        setCampaign((prev) => ({
          ...prev,
          items: prev.items.map((item) =>
            item.id === c.flashSaleItemId
              ? { ...item, remainingStock: item.remainingStock + c.quantity }
              : item
          ),
        }));
      }
    });

    setUserFlashSaleQuota({});
    setActiveReservation(null);
    setCartItems([]);
    setAppliedVoucher(null);
    showToast('warn', 'Đã xóa giỏ hàng và hoàn lại các suất giữ chỗ.');
  };

  const cartSubtotal = useMemo(
    () => cartItems.reduce((sum, item) => sum + item.subtotalVnd, 0),
    [cartItems]
  );

  const totalCartQuantity = useMemo(
    () => cartItems.reduce((sum, item) => sum + item.quantity, 0),
    [cartItems]
  );

  // ============================================================================
  // VOUCHER / COUPON SYSTEM
  // ============================================================================
  const voucherDiscountAmount = useMemo(() => {
    if (!appliedVoucher || cartSubtotal < appliedVoucher.minOrderVnd) return 0;
    if (appliedVoucher.discountType === 'FIXED') {
      return Math.min(appliedVoucher.value, cartSubtotal);
    }
    const rawPercent = Math.round((cartSubtotal * appliedVoucher.value) / 100);
    return appliedVoucher.maxDiscountVnd
      ? Math.min(rawPercent, appliedVoucher.maxDiscountVnd)
      : rawPercent;
  }, [appliedVoucher, cartSubtotal]);

  const applyVoucherCode = async (code: string): Promise<boolean> => {
    const normalized = code.trim().toUpperCase();
    if (!normalized) {
      showToast('warn', 'Vui lòng nhập mã giảm giá.');
      return false;
    }

    try {
      const res = await adminApi.validateVoucherApi({
        code: normalized,
        orderSubtotalVnd: cartSubtotal,
      });
      if (res.success && res.data?.valid) {
        const matched = vouchers.find((v) => v.code === normalized) || {
          code: normalized,
          description: res.data.description || `Giảm ${formatVnd(res.data.discountAmountVnd)}`,
          discountType: 'FIXED' as const,
          value: res.data.discountAmountVnd,
          minOrderVnd: 0,
        };
        setAppliedVoucher(matched);
        setCurrentIdempotencyKey(generateIdempotencyKey());
        showToast('success', `Áp dụng mã ${matched.code} thành công!`);
        return true;
      }
      showToast('error', res.message || `Mã giảm giá "${normalized}" không hợp lệ hoặc đã hết hạn.`);
      return false;
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError
          ? apiErr.message || `Mã giảm giá "${normalized}" không hợp lệ hoặc đã hết lượt.`
          : 'Không thể kiểm tra mã giảm giá với máy chủ.'
      );
      return false;
    }
  };

  const removeVoucher = () => {
    setAppliedVoucher(null);
    showToast('warn', 'Đã gỡ mã giảm giá.');
  };

  const initiateCheckoutPayment = async (customShipping?: {
    recipientName: string;
    recipientPhone: string;
    streetAddress: string;
    province?: string;
    deliveryNote?: string;
  }): Promise<{ orderCode: string; payment: InitiatePaymentResponseDto } | null> => {
    if (cartItems.length === 0) {
      showToast('error', 'Giỏ hàng của bạn đang trống!');
      return null;
    }

    if (activeReservation && activeReservation.status === ReservationStatus.EXPIRED) {
      showToast('error', 'Thời gian giữ chỗ ưu đãi 15 phút đã hết hạn. Vui lòng đặt lại.');
      return null;
    }

    if (processedIdempotencyKeys.has(currentIdempotencyKey)) {
      showToast('warn', 'Đơn hàng đang được xử lý, vui lòng không bấm thanh toán nhiều lần.');
      return null;
    }

    const shippingFee =
      cartSubtotal >= systemSettings.freeShippingThresholdVnd ? 0 : 30000;
    const clientEstimateTotal = Math.max(0, cartSubtotal + shippingFee - voucherDiscountAmount);

    const buyerName = (customShipping?.recipientName || currentUser?.fullName || '').trim();
    const buyerPhone = (customShipping?.recipientPhone || currentUser?.phone || '').trim();
    const buyerStreet = (customShipping?.streetAddress || currentUser?.defaultAddress || '').trim();
    const buyerProvince = customShipping?.province || 'TP. Hồ Chí Minh';

    if (!buyerName || !buyerPhone || !buyerStreet) {
      showToast('warn', 'Vui lòng điền đầy đủ Họ tên, Số điện thoại và Địa chỉ nhận hàng.');
      return null;
    }

    const mappedItems = cartItems.map((c) => ({
      skuId: c.skuId,
      productName: c.productName,
      skuCode: c.skuCode,
      weightGrams: c.weightGrams,
      grindOption: c.grindOption,
      quantity: c.quantity,
      unitPriceVnd: c.unitPriceVnd,
      subtotalVnd: c.subtotalVnd,
      flashSaleItemId: c.flashSaleItemId,
    }));

    try {
      let orderCode = activeReservation?.orderCode;
      let authoritativeTotal = clientEstimateTotal;

      if (orderCode && activeReservation?.status === ReservationStatus.HOLDING) {
        const updateRes = await adminApi.updateOrderCheckoutApi(orderCode, {
          recipientName: buyerName,
          recipientPhone: buyerPhone,
          streetAddress: buyerStreet,
          province: buyerProvince,
          deliveryNote: customShipping?.deliveryNote,
          voucherCode: appliedVoucher?.code,
          paymentMethod: selectedProvider,
          items: mappedItems,
        });
        if (updateRes.success && updateRes.data) {
          orderCode = updateRes.data.orderCode;
          authoritativeTotal = updateRes.data.totalPayableVnd;
        }
      } else {
        const orderRes = await adminApi.createOrderReservationApi({
          userId: currentUser?.id || getGuestSessionId(),
          skuId: cartItems[0].skuId,
          flashSaleItemId: cartItems.find((i) => i.flashSaleItemId)?.flashSaleItemId,
          productName: cartItems[0].productName,
          skuCode: cartItems[0].skuCode,
          quantity: cartItems[0].quantity,
          recipientName: buyerName,
          recipientPhone: buyerPhone,
          streetAddress: buyerStreet,
          province: buyerProvince,
          deliveryNote: customShipping?.deliveryNote,
          subtotalAmountVnd: cartSubtotal,
          shippingFeeVnd: shippingFee,
          discountAmountVnd: voucherDiscountAmount,
          totalPayableVnd: clientEstimateTotal,
          ttlMinutes: systemSettings.reservationTtlMinutes || 15,
          voucherCode: appliedVoucher?.code,
          paymentMethod: selectedProvider,
          items: mappedItems,
        });
        if (orderRes.success && orderRes.data?.orderCode) {
          orderCode = orderRes.data.orderCode;
          if (typeof orderRes.data.totalPayableVnd === 'number') {
            authoritativeTotal = orderRes.data.totalPayableVnd;
          }
          const now = new Date();
          const ttlMinutes = systemSettings.reservationTtlMinutes || 15;
          const expiresAt = orderRes.data.expiresAt || new Date(now.getTime() + ttlMinutes * 60 * 1000).toISOString();
          setActiveReservation({
            reservationId: orderRes.data.reservationId || `order-${orderCode}`,
            orderCode,
            userId: currentUser?.id || getGuestSessionId(),
            skuId: cartItems[0].skuId,
            flashSaleItemId: cartItems.find((i) => i.flashSaleItemId)?.flashSaleItemId,
            quantity: cartItems[0].quantity,
            status: ReservationStatus.HOLDING,
            lockedPriceVnd: authoritativeTotal,
            reservedAt: now.toISOString(),
            expiresAt,
            remainingSeconds: Math.max(1, Math.floor((new Date(expiresAt).getTime() - now.getTime()) / 1000)),
          });
        }
      }

      if (!orderCode) {
        showToast('error', 'Không tạo được mã đơn hàng để thanh toán.');
        return null;
      }

      const initRes = await adminApi.initiatePaymentApi({
        orderCode,
        provider: selectedProvider,
        amountVnd: authoritativeTotal,
        idempotencyKey: currentIdempotencyKey,
        userId: currentUser?.id,
      });

      if (initRes.success && initRes.data) {
        if (initRes.data.codConfirmed) {
          await completePaidCheckout(orderCode, 'COD');
        }
        return { orderCode, payment: initRes.data };
      }

      showToast('error', 'Không thể khởi tạo phiên thanh toán.');
      return null;
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError
          ? apiErr.message || 'Khởi tạo thanh toán bị từ chối bởi hệ thống.'
          : 'Không thể kết nối máy chủ thanh toán. Vui lòng thử lại sau.'
      );
      return null;
    }
  };

  const completePaidCheckout = async (orderCode: string, mode: 'PAID' | 'COD' = 'PAID') => {
    await refreshCustomersFromBackend();
    if (currentUser?.id) {
      void storefrontApi.clearCartApi().catch(() => {});
    }
    setProcessedIdempotencyKeys((prev) => new Set(prev).add(currentIdempotencyKey));
    setActiveReservation(null);
    setCartItems([]);
    setAppliedVoucher(null);
    setCurrentIdempotencyKey(generateIdempotencyKey());
    showToast(
      'success',
      mode === 'COD'
        ? `Đặt hàng COD #${orderCode} thành công! Đơn đang được xưởng rang chuẩn bị.`
        : `Đơn hàng #${orderCode} đã được xác nhận thanh toán thành công!`
    );
    setActivePage('ORDERS');
  };

  const resumeOrderPayment = async (
    order: Order,
    providerOverride?: PaymentProvider
  ): Promise<{ orderCode: string; payment: InitiatePaymentResponseDto } | null> => {
    const provider = providerOverride || order.paymentMethod || selectedProvider;
    const idemKey = generateIdempotencyKey();
    try {
      const initRes = await adminApi.initiatePaymentApi({
        orderCode: order.orderCode,
        provider,
        amountVnd: order.totalPayableVnd,
        idempotencyKey: idemKey,
        userId: currentUser?.id,
      });
      if (initRes.success && initRes.data) {
        if (initRes.data.codConfirmed) {
          await completePaidCheckout(order.orderCode, 'COD');
        }
        return { orderCode: order.orderCode, payment: initRes.data };
      }
      showToast('error', 'Không thể khởi tạo thanh toán cho đơn hàng này.');
      return null;
    } catch (err) {
      const apiErr = extractBackendApiError(err);
      showToast(
        'error',
        apiErr.isBackendError ? apiErr.message || 'Không thể tiếp tục thanh toán đơn hàng.' : 'Mất kết nối máy chủ thanh toán.'
      );
      return null;
    }
  };

  const reorderFromOrder = (order: Order) => {
    let addedCount = 0;
    let skippedCount = 0;
    const linesToAdd: CartItem[] = [];

    for (const ordItem of order.items) {
      let matchedProduct: Product | undefined;
      let matchedSku: ProductSku | undefined;
      for (const prod of products) {
        const sku = prod.skus.find((s) => s.id === ordItem.skuId || s.skuCode === ordItem.skuCode);
        if (sku) {
          matchedProduct = prod;
          matchedSku = sku;
          break;
        }
      }
      if (!matchedProduct || !matchedSku) {
        matchedProduct = products.find(
          (p) => p.name.toLowerCase() === ordItem.productName.toLowerCase()
        );
        matchedSku = matchedProduct?.skus.find((s) => s.availableStock > 0) || matchedProduct?.skus[0];
      }

      if (!matchedProduct || !matchedSku || matchedSku.availableStock <= 0) {
        skippedCount += 1;
        continue;
      }

      const qty = Math.max(1, Math.min(ordItem.quantity, matchedSku.availableStock));
      linesToAdd.push({
        skuId: matchedSku.id,
        productId: matchedProduct.id,
        productName: matchedProduct.name,
        skuCode: matchedSku.skuCode,
        thumbnailUrl: matchedProduct.thumbnailUrl,
        weightGrams: matchedSku.weightGrams || ordItem.weightGrams || 250,
        grindOption: (ordItem.grindOption as GrindOption) || GrindOption.WHOLE_BEAN,
        quantity: qty,
        unitPriceVnd: matchedSku.basePriceVnd,
        isFlashSaleApplied: false,
        subtotalVnd: matchedSku.basePriceVnd * qty,
        maxAllowedQuantity: matchedSku.availableStock,
      });
      addedCount += 1;
    }

    if (linesToAdd.length === 0) {
      showToast('error', 'Các sản phẩm trong đơn hàng này hiện đã hết hàng hoặc ngừng kinh doanh.');
      return;
    }

    setCartItems((prev) => {
      let next = [...prev];
      for (const line of linesToAdd) {
        const idx = next.findIndex((c) => isSameCartLine(c, line));
        if (idx >= 0) {
          const updatedQty = Math.min(line.maxAllowedQuantity, next[idx].quantity + line.quantity);
          next[idx] = {
            ...next[idx],
            quantity: updatedQty,
            subtotalVnd: updatedQty * next[idx].unitPriceVnd,
          };
        } else {
          next.push(line);
        }
      }
      return next;
    });

    if (skippedCount > 0) {
      showToast('warn', `Đã thêm ${addedCount} món vào giỏ (${skippedCount} món đã hết hàng).`);
    } else {
      showToast('success', `Đã thêm lại ${addedCount} sản phẩm từ đơn #${order.orderCode} vào giỏ hàng.`);
    }
    setActivePage('CHECKOUT');
  };

  return (
    <RoastRushContext.Provider
      value={{
        activePage,
        setActivePage,
        adminActiveTab,
        setAdminActiveTab,
        selectedProduct,
        openProductDetail,
        searchQuery,
        setSearchQuery,
        catalogPreset,
        openCatalogWithPreset,
        wishlistIds,
        toggleWishlist,
        isMiniCartOpen,
        setIsMiniCartOpen,
        currentUser,
        loginUser,
        registerUser,
        updateUserProfile,
        logoutUser,
        refreshCustomersFromBackend,
        userAddresses,
        refreshUserAddresses,
        storefrontLoading,
        storefrontError,
        campaign,
        products,
        selectedGrind,
        setGrindForProduct,
        updateProductStock,
        updateProductPriceAndStatus,
        updateFullProduct,
        createNewProduct,
        updateFlashSaleStock,
        updateFlashSaleItemConfig,
        createNewFlashSaleItem,
        warmupFlashSaleRedis,
        reviews,
        addProductReview,
        cartItems,
        cartSubtotal,
        vouchers,
        createVoucher,
        deleteVoucher,
        appliedVoucher,
        voucherDiscountAmount,
        applyVoucherCode,
        removeVoucher,
        totalCartQuantity,
        updateCartItemQuantity,
        removeCartItem,
        userFlashSaleQuota,
        activeReservation,
        currentOrder,
        orderHistory,
        paymentTransactions,
        customers,
        createCustomerMember,
        updateCustomerTierAndStatus,
        systemSettings,
        updateSystemSettings,
        updateOrderStatus,
        bulkUpdateOrderStatus,
        cancelOrderByCustomer,
        selectedProvider,
        setSelectedProvider: (provider: PaymentProvider) => {
          setSelectedProvider(provider);
          setCurrentIdempotencyKey(generateIdempotencyKey());
        },
        toastMessage,
        showToast,
        dismissToast,
        reloadStorefrontData: loadPublicStorefrontData,
        reloadAdminData: loadAdminDashboardData,
        rushFlashSaleItem,
        addCatalogProductToCart,
        manualReleaseReservation,
        initiateCheckoutPayment,
        completePaidCheckout,
        resumeOrderPayment,
        reorderFromOrder,
      }}
    >
      {children}
    </RoastRushContext.Provider>
  );
};

export const useRoastRush = (): RoastRushContextValue => {
  const context = useContext(RoastRushContext);
  if (!context) {
    throw new Error('useRoastRush must be used within a RoastRushProvider');
  }
  return context;
};
