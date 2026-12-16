import { axiosClient } from '../../../lib/http/axiosClient';
import { ApiResponse } from '../../../types/domain.types';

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
  tokenType: string;
  user: AuthUserDto;
}

export interface LoginPayload {
  email: string;
  password: string;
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

  getMeApi: async (): Promise<ApiResponse<AuthUserDto>> => {
    const { data } = await axiosClient.get<ApiResponse<AuthUserDto>>('/auth/me');
    return data;
  },

  updateProfileApi: async (payload: UpdateProfilePayload): Promise<ApiResponse<AuthUserDto>> => {
    const { data } = await axiosClient.put<ApiResponse<AuthUserDto>>('/users/profile', payload);
    return data;
  },
};

