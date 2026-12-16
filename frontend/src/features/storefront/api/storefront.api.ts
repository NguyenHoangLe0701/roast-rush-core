import { axiosClient } from '../../../lib/http/axiosClient';
import { ApiResponse, CartItem, Order } from '../../../types/domain.types';

export interface ProductReviewDto {
  id: string;
  productId: string;
  userId?: string;
  authorName: string;
  rating: number;
  brewMethod: string;
  comment: string;
  verifiedPurchase?: boolean;
  createdAt: string;
}

export interface CreateReviewPayload {
  rating: number;
  brewMethod: string;
  comment: string;
  authorName?: string;
}

export interface NewsletterSubscriberDto {
  id: string;
  email: string;
  createdAt: string;
}

export interface VnPayReturnResultDto {
  verified: boolean;
  success: boolean;
  orderCode?: string | null;
  transactionRef?: string | null;
  providerTransactionNo?: string | null;
  responseCode?: string | null;
  amountVnd: number;
  message: string;
}

export const storefrontApi = {
  getProductReviewsApi: async (productId: string): Promise<ApiResponse<ProductReviewDto[]>> => {
    const { data } = await axiosClient.get<ApiResponse<ProductReviewDto[]>>(
      `/products/${productId}/reviews`
    );
    return data;
  },

  createProductReviewApi: async (
    productId: string,
    payload: CreateReviewPayload
  ): Promise<ApiResponse<ProductReviewDto>> => {
    const { data } = await axiosClient.post<ApiResponse<ProductReviewDto>>(
      `/products/${productId}/reviews`,
      payload
    );
    return data;
  },

  subscribeNewsletterApi: async (
    email: string
  ): Promise<ApiResponse<NewsletterSubscriberDto>> => {
    const { data } = await axiosClient.post<ApiResponse<NewsletterSubscriberDto>>(
      '/newsletter/subscribe',
      { email }
    );
    return data;
  },

  getWishlistApi: async (): Promise<ApiResponse<string[]>> => {
    const { data } = await axiosClient.get<ApiResponse<string[]>>('/users/wishlist');
    return data;
  },

  addWishlistApi: async (productId: string): Promise<ApiResponse<string[]>> => {
    const { data } = await axiosClient.post<ApiResponse<string[]>>(`/users/wishlist/${productId}`);
    return data;
  },

  removeWishlistApi: async (productId: string): Promise<ApiResponse<string[]>> => {
    const { data } = await axiosClient.delete<ApiResponse<string[]>>(
      `/users/wishlist/${productId}`
    );
    return data;
  },

  getCartApi: async (): Promise<ApiResponse<CartItem[]>> => {
    const { data } = await axiosClient.get<ApiResponse<CartItem[]>>('/cart');
    return data;
  },

  syncCartApi: async (items: CartItem[]): Promise<ApiResponse<CartItem[]>> => {
    const { data } = await axiosClient.put<ApiResponse<CartItem[]>>('/cart', { items });
    return data;
  },

  clearCartApi: async (): Promise<ApiResponse<void>> => {
    const { data } = await axiosClient.delete<ApiResponse<void>>('/cart');
    return data;
  },

  trackPublicOrderApi: async (orderCode: string, phone: string): Promise<ApiResponse<Order>> => {
    const { data } = await axiosClient.get<ApiResponse<Order>>('/orders/track', {
      params: { orderCode, phone },
    });
    return data;
  },

  verifyVnPayReturnApi: async (queryString: string): Promise<ApiResponse<VnPayReturnResultDto>> => {
    const cleanQuery = queryString.startsWith('?') ? queryString.slice(1) : queryString;
    const { data } = await axiosClient.get<ApiResponse<VnPayReturnResultDto>>(
      `/payments/vnpay-return${cleanQuery ? `?${cleanQuery}` : ''}`
    );
    return data;
  },
};

