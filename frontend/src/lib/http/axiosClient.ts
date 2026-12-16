import axios, { AxiosError, AxiosInstance, InternalAxiosRequestConfig } from 'axios';

const ACCESS_TOKEN_KEY = 'roastrush_access_token';
const REFRESH_TOKEN_KEY = 'roastrush_refresh_token';
const REMEMBER_ME_KEY = 'roastrush_remember_me';

export const SESSION_EXPIRED_EVENT = 'roastrush:session-expired';

export const getStoredAccessToken = (): string | null => {
  if (typeof window === 'undefined') return null;
  return localStorage.getItem(ACCESS_TOKEN_KEY) || sessionStorage.getItem(ACCESS_TOKEN_KEY);
};

export const getStoredRefreshToken = (): string | null => {
  if (typeof window === 'undefined') return null;
  return localStorage.getItem(REFRESH_TOKEN_KEY) || sessionStorage.getItem(REFRESH_TOKEN_KEY);
};

export const isRememberMeSession = (): boolean => {
  if (typeof window === 'undefined') return true;
  return localStorage.getItem(REMEMBER_ME_KEY) !== 'false';
};

export const saveAuthTokens = (
  accessToken: string,
  refreshToken: string | undefined,
  rememberMe = true
): void => {
  if (typeof window === 'undefined') return;
  localStorage.removeItem(ACCESS_TOKEN_KEY);
  localStorage.removeItem(REFRESH_TOKEN_KEY);
  sessionStorage.removeItem(ACCESS_TOKEN_KEY);
  sessionStorage.removeItem(REFRESH_TOKEN_KEY);
  localStorage.setItem(REMEMBER_ME_KEY, String(rememberMe));

  const storage = rememberMe ? localStorage : sessionStorage;
  storage.setItem(ACCESS_TOKEN_KEY, accessToken);
  if (refreshToken) {
    storage.setItem(REFRESH_TOKEN_KEY, refreshToken);
  }
};

export const clearAuthTokens = (): void => {
  if (typeof window === 'undefined') return;
  localStorage.removeItem(ACCESS_TOKEN_KEY);
  localStorage.removeItem(REFRESH_TOKEN_KEY);
  localStorage.removeItem('roastrush_user');
  sessionStorage.removeItem(ACCESS_TOKEN_KEY);
  sessionStorage.removeItem(REFRESH_TOKEN_KEY);
};

/**
 * Sinh mã Idempotency-Key (UUID v4) cho các request quan trọng (Đặt hàng, Thanh toán VNPay/MoMo)
 * giúp Backend chặn đứng tình trạng double-click hoặc retry gây trừ tiền 2 lần.
 */
export const generateIdempotencyKey = (): string => {
  if (typeof crypto !== 'undefined' && crypto.randomUUID) {
    return crypto.randomUUID();
  }
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    const v = c === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
};

const BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api/v1';

export const axiosClient: AxiosInstance = axios.create({
  baseURL: BASE_URL,
  timeout: 10000,
  headers: {
    'Content-Type': 'application/json',
  },
});

axiosClient.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    const token = getStoredAccessToken();
    if (token && config.headers) {
      config.headers.Authorization = `Bearer ${token}`;
    }

    // Tự động gắn X-Idempotency-Key cho các mutation POST/PUT nếu chưa truyền
    if (
      config.method &&
      ['post', 'put', 'patch'].includes(config.method.toLowerCase()) &&
      config.headers &&
      !config.headers['X-Idempotency-Key']
    ) {
      config.headers['X-Idempotency-Key'] = generateIdempotencyKey();
    }

    return config;
  },
  (error) => Promise.reject(error)
);

type RetryableRequestConfig = InternalAxiosRequestConfig & { _retry?: boolean };

const SKIP_REFRESH_PATHS = [
  '/auth/login',
  '/auth/register',
  '/auth/refresh',
  '/auth/logout',
  '/auth/forgot-password',
  '/auth/reset-password',
];

let refreshPromise: Promise<string | null> | null = null;

const requestTokenRefresh = async (): Promise<string | null> => {
  const refreshToken = getStoredRefreshToken();
  if (!refreshToken) return null;

  try {
    const { data } = await axios.post<{
      success: boolean;
      data?: { accessToken: string; refreshToken?: string };
    }>(`${BASE_URL}/auth/refresh`, { refreshToken });
    if (data?.success && data.data?.accessToken) {
      saveAuthTokens(data.data.accessToken, data.data.refreshToken, isRememberMeSession());
      return data.data.accessToken;
    }
    return null;
  } catch {
    return null;
  }
};

axiosClient.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const originalConfig = error.config as RetryableRequestConfig | undefined;
    const status = error.response?.status;
    const url = originalConfig?.url || '';

    const shouldAttemptRefresh =
      status === 401 &&
      originalConfig &&
      !originalConfig._retry &&
      !SKIP_REFRESH_PATHS.some((p) => url.includes(p)) &&
      Boolean(getStoredRefreshToken());

    if (!shouldAttemptRefresh) {
      return Promise.reject(error);
    }

    originalConfig._retry = true;
    if (!refreshPromise) {
      refreshPromise = requestTokenRefresh().finally(() => {
        refreshPromise = null;
      });
    }

    const nextAccessToken = await refreshPromise;
    if (nextAccessToken && originalConfig.headers) {
      originalConfig.headers.Authorization = `Bearer ${nextAccessToken}`;
      return axiosClient(originalConfig);
    }

    clearAuthTokens();
    if (typeof window !== 'undefined') {
      window.dispatchEvent(new CustomEvent(SESSION_EXPIRED_EVENT));
    }
    return Promise.reject(error);
  }
);
