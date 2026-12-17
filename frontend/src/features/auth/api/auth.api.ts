import { axiosClient, getStoredRefreshToken } from '../../../lib/http/axiosClient';
import { ApiResponse, UserAddress } from '../../../types/domain.types';

export interface AuthUserDto {
  id: string;
  fullName: string;
  email: string;
  phone: string;
  defaultAddress: string;
  role: 'CUSTOMER' | 'ADMIN';
  memberTier: 'MEMBER' | 'GOLD' | 'ROASTER_VIP';
}

export interface AuthResponseDto {
  accessToken: string;
  refreshToken?: string;
  tokenType: string;
  expiresInSeconds?: number;
  user: AuthUserDto;
}

export interface LoginPayload {
  email: string;
  password: string;
  rememberMe?: boolean;
}

export interface RegisterPayload {
  fullName: string;
  email: string;
  phone: string;
  password: string;
  defaultAddress?: string;
}

export interface UpdateProfilePayload {
  fullName: string;
  phone: string;
  defaultAddress: string;
}

export interface ChangePasswordPayload {
  currentPassword: string;
  newPassword: string;
}

export interface ResetPasswordPayload {
  email: string;
  otp: string;
  newPassword: string;
}

export interface UpsertUserAddressPayload {
  label?: string;
  recipientName: string;
  recipientPhone: string;
  province: string;
  district?: string;
  ward?: string;
  streetAddress: string;
  defaultAddress?: boolean;
}

export interface UserSessionDto {
  id: string;
  userAgent: string;
  ipAddress: string;
  rememberMe: boolean;
  currentSession?: boolean;
  createdAt?: string | null;
  expiresAt?: string | null;
}

export const authApi = {
  loginApi: async (payload: LoginPayload): Promise<ApiResponse<AuthResponseDto>> => {
    const { data } = await axiosClient.post<ApiResponse<AuthResponseDto>>('/auth/login', payload);
    return data;
  },

  registerApi: async (payload: RegisterPayload): Promise<ApiResponse<AuthResponseDto>> => {
    const { data } = await axiosClient.post<ApiResponse<AuthResponseDto>>(
      '/auth/register',
      payload
    );
    return data;
  },

  refreshApi: async (refreshToken: string): Promise<ApiResponse<AuthResponseDto>> => {
    const { data } = await axiosClient.post<ApiResponse<AuthResponseDto>>('/auth/refresh', {
      refreshToken,
    });
    return data;
  },

  logoutApi: async (
    refreshToken?: string | null,
    accessToken?: string | null
  ): Promise<ApiResponse<void>> => {
    const { data } = await axiosClient.post<ApiResponse<void>>(
      '/auth/logout',
      {
        refreshToken: refreshToken || undefined,
      },
      accessToken ? { headers: { Authorization: `Bearer ${accessToken}` } } : undefined
    );
    return data;
  },

  getMeApi: async (): Promise<ApiResponse<AuthUserDto>> => {
    const { data } = await axiosClient.get<ApiResponse<AuthUserDto>>('/auth/me');
    return data;
  },

  updateProfileApi: async (payload: UpdateProfilePayload): Promise<ApiResponse<AuthUserDto>> => {
    const { data } = await axiosClient.put<ApiResponse<AuthUserDto>>('/users/profile', payload);
    return data;
  },

  changePasswordApi: async (payload: ChangePasswordPayload): Promise<ApiResponse<void>> => {
    const { data } = await axiosClient.put<ApiResponse<void>>('/users/password', payload);
    return data;
  },

  forgotPasswordApi: async (email: string): Promise<ApiResponse<void>> => {
    const { data } = await axiosClient.post<ApiResponse<void>>('/auth/forgot-password', { email });
    return data;
  },

  resetPasswordApi: async (payload: ResetPasswordPayload): Promise<ApiResponse<void>> => {
    const { data } = await axiosClient.post<ApiResponse<void>>('/auth/reset-password', payload);
    return data;
  },

  getAddressesApi: async (): Promise<ApiResponse<UserAddress[]>> => {
    const { data } = await axiosClient.get<ApiResponse<UserAddress[]>>('/users/addresses');
    return data;
  },

  createAddressApi: async (payload: UpsertUserAddressPayload): Promise<ApiResponse<UserAddress>> => {
    const { data } = await axiosClient.post<ApiResponse<UserAddress>>('/users/addresses', payload);
    return data;
  },

  updateAddressApi: async (
    addressId: string,
    payload: UpsertUserAddressPayload
  ): Promise<ApiResponse<UserAddress>> => {
    const { data } = await axiosClient.put<ApiResponse<UserAddress>>(
      `/users/addresses/${addressId}`,
      payload
    );
    return data;
  },

  setDefaultAddressApi: async (addressId: string): Promise<ApiResponse<UserAddress[]>> => {
    const { data } = await axiosClient.patch<ApiResponse<UserAddress[]>>(
      `/users/addresses/${addressId}/default`
    );
    return data;
  },

  deleteAddressApi: async (addressId: string): Promise<ApiResponse<UserAddress[]>> => {
    const { data } = await axiosClient.delete<ApiResponse<UserAddress[]>>(
      `/users/addresses/${addressId}`
    );
    return data;
  },

  getSessionsApi: async (): Promise<ApiResponse<UserSessionDto[]>> => {
    const refreshToken = getStoredRefreshToken();
    const { data } = await axiosClient.get<ApiResponse<UserSessionDto[]>>('/users/sessions', {
      headers: refreshToken ? { 'X-Refresh-Token': refreshToken } : undefined,
    });
    return data;
  },

  revokeOtherSessionsApi: async (): Promise<ApiResponse<number>> => {
    const refreshToken = getStoredRefreshToken();
    const { data } = await axiosClient.delete<ApiResponse<number>>('/users/sessions/others', {
      headers: refreshToken ? { 'X-Refresh-Token': refreshToken } : undefined,
    });
    return data;
  },

  revokeSessionApi: async (sessionId: string): Promise<ApiResponse<void>> => {
    const { data } = await axiosClient.delete<ApiResponse<void>>(`/users/sessions/${sessionId}`);
    return data;
  },
};
