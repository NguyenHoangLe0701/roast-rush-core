import React, { useEffect, useState } from 'react';
import axios from 'axios';
import {
  Award,
  BookMarked,
  CheckCircle2,
  Edit3,
  KeyRound,
  Lock,
  LogOut,
  Mail,
  MapPin,
  Monitor,
  Package,
  Phone,
  Plus,
  Save,
  ShieldCheck,
  Trash2,
  User,
} from 'lucide-react';
import { useRoastRush } from '../../context/RoastRushContext';
import { UserAddress } from '../../types/domain.types';
import { authApi, UserSessionDto } from './api/auth.api';

export const ProfilePage: React.FC = () => {
  const {
    currentUser,
    updateUserProfile,
    logoutUser,
    setActivePage,
    orderHistory,
    userAddresses,
    refreshUserAddresses,
    showToast,
  } = useRoastRush();

  const [fullName, setFullName] = useState(currentUser?.fullName || '');
  const [phone, setPhone] = useState(currentUser?.phone || '');
  const [defaultAddress, setDefaultAddress] = useState(currentUser?.defaultAddress || '');
  const [isSavingProfile, setIsSavingProfile] = useState(false);

  useEffect(() => {
    if (currentUser) {
      setFullName(currentUser.fullName || '');
      setPhone(currentUser.phone || '');
      setDefaultAddress(currentUser.defaultAddress || '');
      setAddrRecipientName((prev) => prev || currentUser.fullName || '');
      setAddrRecipientPhone((prev) => prev || currentUser.phone || '');
    }
  }, [currentUser?.id, currentUser?.fullName, currentUser?.phone, currentUser?.defaultAddress]);

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmNewPassword, setConfirmNewPassword] = useState('');
  const [isChangingPassword, setIsChangingPassword] = useState(false);
  const [passwordFeedback, setPasswordFeedback] = useState<{ type: 'success' | 'error'; text: string } | null>(null);

  // Address Book state
  const [showAddressForm, setShowAddressForm] = useState(false);
  const [editingAddressId, setEditingAddressId] = useState<string | null>(null);
  const [addrLabel, setAddrLabel] = useState('Nhà riêng');
  const [addrRecipientName, setAddrRecipientName] = useState(currentUser?.fullName || '');
  const [addrRecipientPhone, setAddrRecipientPhone] = useState(currentUser?.phone || '');
  const [addrProvince, setAddrProvince] = useState('TP. Hồ Chí Minh');
  const [addrDistrict, setAddrDistrict] = useState('');
  const [addrWard, setAddrWard] = useState('');
  const [addrStreet, setAddrStreet] = useState('');
  const [addrIsDefault, setAddrIsDefault] = useState(true);
  const [isSavingAddress, setIsSavingAddress] = useState(false);

  // Active Sessions state
  const [sessions, setSessions] = useState<UserSessionDto[]>([]);
  const [isLoadingSessions, setIsLoadingSessions] = useState(false);

  const loadSessions = async () => {
    if (!currentUser) return;
    setIsLoadingSessions(true);
    try {
      const res = await authApi.getSessionsApi();
      if (res.success && Array.isArray(res.data)) {
        setSessions(res.data);
      }
    } catch {
      // Keep current session list
    } finally {
      setIsLoadingSessions(false);
    }
  };

  useEffect(() => {
    if (currentUser?.id) {
      void loadSessions();
    }
  }, [currentUser?.id]);

  const handleRevokeSession = async (sessionId: string) => {
    try {
      await authApi.revokeSessionApi(sessionId);
      setSessions((prev) => prev.filter((s) => s.id !== sessionId));
      showToast('success', 'Đã thu hồi phiên đăng nhập trên thiết bị.');
    } catch {
      showToast('error', 'Không thể thu hồi phiên đăng nhập.');
    }
  };

  const handleRevokeOtherSessions = async () => {
    try {
      const res = await authApi.revokeOtherSessionsApi();
      await loadSessions();
      showToast('success', `Đã đăng xuất khỏi ${res.data ?? 0} thiết bị khác.`);
    } catch {
      showToast('error', 'Không thể thu hồi các phiên đăng nhập khác.');
    }
  };

  const openNewAddressForm = () => {
    setEditingAddressId(null);
    setAddrLabel('Nhà riêng');
    setAddrRecipientName(currentUser?.fullName || '');
    setAddrRecipientPhone(currentUser?.phone || '');
    setAddrProvince('TP. Hồ Chí Minh');
    setAddrDistrict('');
    setAddrWard('');
    setAddrStreet('');
    setAddrIsDefault(userAddresses.length === 0);
    setShowAddressForm(true);
  };

  const openEditAddressForm = (addr: UserAddress) => {
    setEditingAddressId(addr.id);
    setAddrLabel(addr.label || 'Nhà riêng');
    setAddrRecipientName(addr.recipientName);
    setAddrRecipientPhone(addr.recipientPhone);
    setAddrProvince(addr.province);
    setAddrDistrict(addr.district || '');
    setAddrWard(addr.ward || '');
    setAddrStreet(addr.streetAddress);
    setAddrIsDefault(addr.defaultAddress);
    setShowAddressForm(true);
  };

  const handleSaveAddress = async (e: React.FormEvent) => {
    e.preventDefault();
    if (isSavingAddress) return;
    setIsSavingAddress(true);
    try {
      const payload = {
        label: addrLabel.trim() || 'Nhà riêng',
        recipientName: addrRecipientName.trim(),
        recipientPhone: addrRecipientPhone.trim(),
        province: addrProvince.trim(),
        district: addrDistrict.trim() || undefined,
        ward: addrWard.trim() || undefined,
        streetAddress: addrStreet.trim(),
        defaultAddress: addrIsDefault,
      };
      if (editingAddressId) {
        await authApi.updateAddressApi(editingAddressId, payload);
        showToast('success', 'Đã cập nhật địa chỉ giao hàng.');
      } else {
        await authApi.createAddressApi(payload);
        showToast('success', 'Đã thêm địa chỉ giao hàng mới.');
      }
      await refreshUserAddresses();
      setShowAddressForm(false);
    } catch (err) {
      let msg = 'Không thể lưu địa chỉ. Vui lòng kiểm tra số điện thoại và thông tin.';
      if (axios.isAxiosError(err) && err.response?.data?.message) {
        msg = String(err.response.data.message);
      }
      showToast('error', msg);
    } finally {
      setIsSavingAddress(false);
    }
  };

  const handleSetDefaultAddress = async (addressId: string) => {
    try {
      await authApi.setDefaultAddressApi(addressId);
      await refreshUserAddresses();
      showToast('success', 'Đã đặt địa chỉ giao hàng mặc định.');
    } catch {
      showToast('error', 'Không thể đặt địa chỉ mặc định.');
    }
  };

  const handleDeleteAddress = async (addressId: string) => {
    try {
      await authApi.deleteAddressApi(addressId);
      await refreshUserAddresses();
      showToast('warn', 'Đã xóa địa chỉ khỏi sổ địa chỉ.');
    } catch {
      showToast('error', 'Không thể xóa địa chỉ.');
    }
  };

  if (!currentUser) {
    return (
      <div className="max-w-md mx-auto text-center py-16 space-y-4">
        <p className="text-sm text-stone-600">Vui lòng đăng nhập để quản lý hồ sơ cá nhân của bạn.</p>
        <button
          onClick={() => setActivePage('LOGIN')}
          className="px-6 py-2.5 rounded-full bg-amber-800 text-white text-xs font-bold"
        >
          Đăng nhập ngay
        </button>
      </div>
    );
  }

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (isSavingProfile) return;
    setIsSavingProfile(true);
    try {
      await updateUserProfile({
        fullName: fullName.trim() || currentUser.fullName,
        phone: phone.trim() || currentUser.phone,
        defaultAddress: defaultAddress.trim(),
      });
    } finally {
      setIsSavingProfile(false);
    }
  };

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    if (isChangingPassword) return;
    setPasswordFeedback(null);

    if (newPassword.length < 8 || !/(?=.*[A-Za-z])(?=.*\d)/.test(newPassword)) {
      setPasswordFeedback({
        type: 'error',
        text: 'Mật khẩu mới cần tối thiểu 8 ký tự, gồm cả chữ cái và chữ số.',
      });
      return;
    }

    if (newPassword !== confirmNewPassword) {
      setPasswordFeedback({
        type: 'error',
        text: 'Mật khẩu xác nhận không khớp.',
      });
      return;
    }

    setIsChangingPassword(true);
    try {
      const res = await authApi.changePasswordApi({
        currentPassword,
        newPassword,
      });
      if (res.success) {
        setCurrentPassword('');
        setNewPassword('');
        setConfirmNewPassword('');
        setPasswordFeedback({
          type: 'success',
          text: 'Đổi mật khẩu thành công! Phiên cũ đã được thu hồi để bảo mật — đang chuyển sang trang đăng nhập...',
        });
        setTimeout(() => {
          logoutUser({ skipRemote: true, targetPage: 'LOGIN', silent: true });
        }, 1600);
      }
    } catch (err) {
      let msg = 'Không thể đổi mật khẩu. Vui lòng kiểm tra lại.';
      if (axios.isAxiosError(err) && err.response?.data?.message) {
        msg = String(err.response.data.message);
      }
      setPasswordFeedback({ type: 'error', text: msg });
    } finally {
      setIsChangingPassword(false);
    }
  };

  return (
    <div className="max-w-4xl mx-auto space-y-8">
      <div className="flex flex-wrap items-center justify-between gap-4 border-b border-stone-200 pb-4">
        <div>
          <h1 className="text-2xl font-black text-stone-900">Hồ Sơ Tài Khoản Của Tôi</h1>
          <p className="text-sm text-stone-500 mt-1">
            Quản lý thông tin liên hệ, sổ địa chỉ nhận hàng mặc định, bảo mật mật khẩu và hạng thành viên
          </p>
        </div>

        <button
          onClick={() => void logoutUser()}
          className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-rose-50 hover:bg-rose-100 text-rose-700 border border-rose-200 text-xs font-bold transition"
        >
          <LogOut className="w-4 h-4" />
          <span>Đăng xuất tài khoản</span>
        </button>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-12 gap-8">
        {/* Left: Member Card */}
        <div className="md:col-span-4 space-y-4">
          <div className="rounded-2xl bg-gradient-to-br from-stone-900 via-amber-950 to-stone-900 text-white p-6 space-y-4 shadow-md">
            <div className="flex items-center justify-between">
              <span className="text-xs font-bold uppercase tracking-widest text-amber-300">
                RoastRush Club
              </span>
              <Award className="w-5 h-5 text-amber-400" />
            </div>

            <div>
              <div className="text-lg font-black">{currentUser.fullName}</div>
              <div className="text-xs text-stone-300">{currentUser.email}</div>
            </div>

            <div className="pt-2 border-t border-white/15 flex items-center justify-between text-xs">
              <span className="text-stone-300">Hạng thành viên:</span>
              <span className="px-2.5 py-0.5 rounded-full bg-amber-400 text-stone-950 font-extrabold">
                {currentUser.memberTier}
              </span>
            </div>
          </div>

          <button
            onClick={() => setActivePage('ORDERS')}
            className="w-full p-4 rounded-2xl bg-white border border-stone-200 hover:border-amber-800 flex items-center justify-between text-xs font-bold text-stone-800 transition shadow-sm"
          >
            <span className="flex items-center gap-2">
              <Package className="w-4 h-4 text-amber-800" />
              Đơn hàng đã đặt ({orderHistory.filter((o) => o.userId === currentUser.id).length})
            </span>
            <span className="text-amber-800">Xem chi tiết →</span>
          </button>
        </div>

        {/* Right: Edit Profile + Change Password */}
        <div className="md:col-span-8 space-y-6">
          <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm">
            <form onSubmit={(e) => void handleSave(e)} className="space-y-4">
              <h3 className="text-base font-bold text-stone-900 border-b border-stone-100 pb-3">
                Thông tin cá nhân &amp; Địa chỉ giao hàng mặc định
              </h3>

              <div className="space-y-1.5">
                <label className="text-xs font-semibold text-stone-700">Họ và tên</label>
                <div className="relative">
                  <User className="w-4 h-4 text-stone-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                  <input
                    type="text"
                    required
                    value={fullName}
                    onChange={(e) => setFullName(e.target.value)}
                    className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-stone-300 text-sm text-stone-900 focus:outline-none focus:border-amber-800"
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div className="space-y-1.5">
                  <label className="text-xs font-semibold text-stone-700">Email đăng nhập</label>
                  <div className="relative">
                    <Mail className="w-4 h-4 text-stone-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                    <input
                      type="email"
                      disabled
                      value={currentUser.email}
                      className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-stone-200 bg-stone-100 text-sm text-stone-500"
                    />
                  </div>
                </div>

                <div className="space-y-1.5">
                  <label className="text-xs font-semibold text-stone-700">Số điện thoại nhận hàng</label>
                  <div className="relative">
                    <Phone className="w-4 h-4 text-stone-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                    <input
                      type="tel"
                      required
                      value={phone}
                      onChange={(e) => setPhone(e.target.value)}
                      className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-stone-300 text-sm text-stone-900 focus:outline-none focus:border-amber-800"
                    />
                  </div>
                </div>
              </div>

              <div className="space-y-1.5">
                <label className="text-xs font-semibold text-stone-700">Địa chỉ giao hàng mặc định</label>
                <div className="relative">
                  <MapPin className="w-4 h-4 text-stone-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                  <input
                    type="text"
                    required
                    value={defaultAddress}
                    onChange={(e) => setDefaultAddress(e.target.value)}
                    placeholder="Số nhà, tên đường, phường/xã, quận/huyện..."
                    className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-stone-300 text-sm text-stone-900 focus:outline-none focus:border-amber-800"
                  />
                </div>
              </div>

              <div className="pt-2">
                <button
                  type="submit"
                  disabled={isSavingProfile}
                  className="inline-flex items-center gap-2 px-6 py-3 rounded-xl bg-amber-800 hover:bg-amber-900 disabled:bg-stone-300 text-white text-xs font-bold transition shadow-sm"
                >
                  <Save className="w-4 h-4" />
                  <span>{isSavingProfile ? 'Đang lưu...' : 'Lưu thay đổi'}</span>
                </button>
              </div>
            </form>
          </div>

          {/* Address Book Card */}
          <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-stone-100 pb-3">
              <div>
                <h3 className="text-base font-bold text-stone-900 flex items-center gap-2">
                  <BookMarked className="w-4 h-4 text-amber-800" />
                  <span>Sổ Địa Chỉ Giao Hàng ({userAddresses.length})</span>
                </h3>
                <p className="text-xs text-stone-500 mt-0.5">
                  Lưu sẵn nhiều địa chỉ nhà riêng / văn phòng để chọn nhanh 1 chạm khi Checkout
                </p>
              </div>
              <button
                type="button"
                onClick={openNewAddressForm}
                className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-amber-800 hover:bg-amber-900 text-white text-xs font-bold transition"
              >
                <Plus className="w-3.5 h-3.5" />
                <span>Thêm địa chỉ mới</span>
              </button>
            </div>

            {showAddressForm && (
              <form
                onSubmit={(e) => void handleSaveAddress(e)}
                className="p-4 rounded-2xl bg-stone-50 border border-stone-200 space-y-3"
              >
                <div className="text-xs font-extrabold text-stone-800 uppercase tracking-wide">
                  {editingAddressId ? 'Chỉnh sửa địa chỉ' : 'Thêm địa chỉ nhận hàng mới'}
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                  <div>
                    <label className="text-[11px] font-semibold text-stone-600">Nhãn gợi nhớ</label>
                    <input
                      type="text"
                      value={addrLabel}
                      onChange={(e) => setAddrLabel(e.target.value)}
                      placeholder="Nhà riêng / Văn phòng"
                      className="w-full mt-1 px-3 py-2 rounded-xl border border-stone-300 bg-white text-xs text-stone-900"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] font-semibold text-stone-600">Người nhận</label>
                    <input
                      type="text"
                      required
                      value={addrRecipientName}
                      onChange={(e) => setAddrRecipientName(e.target.value)}
                      className="w-full mt-1 px-3 py-2 rounded-xl border border-stone-300 bg-white text-xs text-stone-900"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] font-semibold text-stone-600">Số điện thoại</label>
                    <input
                      type="tel"
                      required
                      value={addrRecipientPhone}
                      onChange={(e) => setAddrRecipientPhone(e.target.value)}
                      placeholder="0908123456"
                      className="w-full mt-1 px-3 py-2 rounded-xl border border-stone-300 bg-white text-xs text-stone-900"
                    />
                  </div>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                  <div>
                    <label className="text-[11px] font-semibold text-stone-600">Tỉnh / Thành phố</label>
                    <input
                      type="text"
                      required
                      value={addrProvince}
                      onChange={(e) => setAddrProvince(e.target.value)}
                      className="w-full mt-1 px-3 py-2 rounded-xl border border-stone-300 bg-white text-xs text-stone-900"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] font-semibold text-stone-600">Quận / Huyện</label>
                    <input
                      type="text"
                      value={addrDistrict}
                      onChange={(e) => setAddrDistrict(e.target.value)}
                      placeholder="VD: Quận 1"
                      className="w-full mt-1 px-3 py-2 rounded-xl border border-stone-300 bg-white text-xs text-stone-900"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] font-semibold text-stone-600">Phường / Xã</label>
                    <input
                      type="text"
                      value={addrWard}
                      onChange={(e) => setAddrWard(e.target.value)}
                      placeholder="VD: Phường Bến Nghé"
                      className="w-full mt-1 px-3 py-2 rounded-xl border border-stone-300 bg-white text-xs text-stone-900"
                    />
                  </div>
                </div>

                <div>
                  <label className="text-[11px] font-semibold text-stone-600">Số nhà, tên đường</label>
                  <input
                    type="text"
                    required
                    value={addrStreet}
                    onChange={(e) => setAddrStreet(e.target.value)}
                    placeholder="VD: 68 Nguyễn Huệ"
                    className="w-full mt-1 px-3 py-2 rounded-xl border border-stone-300 bg-white text-xs text-stone-900"
                  />
                </div>

                <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
                  <label className="inline-flex items-center gap-2 text-xs font-semibold text-stone-700 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={addrIsDefault}
                      onChange={(e) => setAddrIsDefault(e.target.checked)}
                      className="rounded border-stone-300 text-amber-800 focus:ring-amber-800"
                    />
                    <span>Đặt làm địa chỉ giao hàng mặc định</span>
                  </label>
                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      onClick={() => setShowAddressForm(false)}
                      className="px-3.5 py-2 rounded-xl border border-stone-300 bg-white text-xs font-bold text-stone-600 hover:bg-stone-100"
                    >
                      Hủy
                    </button>
                    <button
                      type="submit"
                      disabled={isSavingAddress}
                      className="px-4 py-2 rounded-xl bg-stone-900 hover:bg-amber-800 disabled:bg-stone-300 text-white text-xs font-bold"
                    >
                      {isSavingAddress ? 'Đang lưu...' : 'Lưu địa chỉ'}
                    </button>
                  </div>
                </div>
              </form>
            )}

            {userAddresses.length === 0 ? (
              <div className="text-xs text-stone-500 py-4 text-center border border-dashed border-stone-200 rounded-xl">
                Bạn chưa lưu địa chỉ nào trong sổ địa chỉ. Hãy thêm địa chỉ đầu tiên để thanh toán nhanh hơn.
              </div>
            ) : (
              <div className="space-y-2.5">
                {userAddresses.map((addr) => (
                  <div
                    key={addr.id}
                    className={`p-4 rounded-xl border flex flex-col sm:flex-row sm:items-center justify-between gap-3 ${
                      addr.defaultAddress
                        ? 'bg-amber-50/50 border-amber-300'
                        : 'bg-stone-50/60 border-stone-200'
                    }`}
                  >
                    <div className="space-y-1">
                      <div className="flex items-center gap-2">
                        <span className="text-xs font-extrabold text-stone-900">{addr.label}</span>
                        {addr.defaultAddress && (
                          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-amber-800 text-white text-[10px] font-bold">
                            <CheckCircle2 className="w-3 h-3" />
                            Mặc định
                          </span>
                        )}
                      </div>
                      <div className="text-xs font-semibold text-stone-700">
                        {addr.recipientName} • {addr.recipientPhone}
                      </div>
                      <div className="text-xs text-stone-500">{addr.fullAddress}</div>
                    </div>

                    <div className="flex items-center gap-2 shrink-0">
                      {!addr.defaultAddress && (
                        <button
                          type="button"
                          onClick={() => void handleSetDefaultAddress(addr.id)}
                          className="px-2.5 py-1.5 rounded-lg bg-white border border-stone-200 hover:border-amber-700 text-[11px] font-bold text-stone-700"
                        >
                          Đặt mặc định
                        </button>
                      )}
                      <button
                        type="button"
                        onClick={() => openEditAddressForm(addr)}
                        className="p-1.5 rounded-lg bg-white border border-stone-200 hover:border-amber-700 text-stone-600"
                        title="Sửa địa chỉ"
                      >
                        <Edit3 className="w-3.5 h-3.5" />
                      </button>
                      <button
                        type="button"
                        onClick={() => void handleDeleteAddress(addr.id)}
                        className="p-1.5 rounded-lg bg-white border border-stone-200 hover:border-rose-300 hover:text-rose-600 text-stone-500"
                        title="Xóa địa chỉ"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>

          {/* Change Password Security Form */}
          <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm">
            <form onSubmit={(e) => void handleChangePassword(e)} className="space-y-4">
              <div className="flex items-center justify-between border-b border-stone-100 pb-3">
                <h3 className="text-base font-bold text-stone-900 flex items-center gap-2">
                  <KeyRound className="w-4 h-4 text-amber-800" />
                  <span>Đổi mật khẩu bảo mật</span>
                </h3>
                <span className="inline-flex items-center gap-1 text-[11px] text-emerald-700 font-semibold">
                  <ShieldCheck className="w-3.5 h-3.5" />
                  Thu hồi phiên cũ tự động
                </span>
              </div>

              {passwordFeedback && (
                <div
                  className={`p-3 rounded-xl border text-xs font-semibold ${
                    passwordFeedback.type === 'success'
                      ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
                      : 'bg-rose-50 border-rose-200 text-rose-700'
                  }`}
                >
                  {passwordFeedback.text}
                </div>
              )}

              <div className="space-y-1.5">
                <label className="text-xs font-semibold text-stone-700">Mật khẩu hiện tại</label>
                <div className="relative">
                  <Lock className="w-4 h-4 text-stone-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                  <input
                    type="password"
                    required
                    value={currentPassword}
                    onChange={(e) => setCurrentPassword(e.target.value)}
                    placeholder="Nhập mật khẩu hiện tại"
                    className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-stone-300 text-sm text-stone-900 focus:outline-none focus:border-amber-800"
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div className="space-y-1.5">
                  <label className="text-xs font-semibold text-stone-700">Mật khẩu mới</label>
                  <div className="relative">
                    <Lock className="w-4 h-4 text-stone-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                    <input
                      type="password"
                      required
                      value={newPassword}
                      onChange={(e) => setNewPassword(e.target.value)}
                      placeholder="Tối thiểu 8 ký tự (chữ + số)"
                      className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-stone-300 text-sm text-stone-900 focus:outline-none focus:border-amber-800"
                    />
                  </div>
                </div>

                <div className="space-y-1.5">
                  <label className="text-xs font-semibold text-stone-700">Xác nhận mật khẩu mới</label>
                  <div className="relative">
                    <Lock className="w-4 h-4 text-stone-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                    <input
                      type="password"
                      required
                      value={confirmNewPassword}
                      onChange={(e) => setConfirmNewPassword(e.target.value)}
                      placeholder="Nhập lại mật khẩu mới"
                      className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-stone-300 text-sm text-stone-900 focus:outline-none focus:border-amber-800"
                    />
                  </div>
                </div>
              </div>

              <div className="pt-2">
                <button
                  type="submit"
                  disabled={isChangingPassword}
                  className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-stone-900 hover:bg-amber-800 disabled:bg-stone-300 text-white text-xs font-bold transition shadow-sm"
                >
                  <KeyRound className="w-4 h-4" />
                  <span>{isChangingPassword ? 'Đang cập nhật...' : 'Cập nhật mật khẩu mới'}</span>
                </button>
              </div>
            </form>
          </div>

          {/* Active Sessions Security Card */}
          <div className="bg-white rounded-2xl border border-stone-200 p-6 shadow-sm space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3 border-b border-stone-100 pb-3">
              <div>
                <h3 className="text-base font-bold text-stone-900 flex items-center gap-2">
                  <Monitor className="w-4 h-4 text-amber-800" />
                  <span>Phiên đăng nhập đang hoạt động ({sessions.length})</span>
                </h3>
                <p className="text-xs text-stone-500 mt-0.5">
                  Kiểm soát các thiết bị đang giữ Refresh Token và thu hồi từ xa nếu nghi ngờ bất thường
                </p>
              </div>
              {sessions.length > 1 && (
                <button
                  type="button"
                  onClick={() => void handleRevokeOtherSessions()}
                  className="px-3 py-1.5 rounded-xl bg-rose-50 hover:bg-rose-100 text-rose-700 border border-rose-200 text-xs font-bold transition"
                >
                  Đăng xuất tất cả thiết bị khác
                </button>
              )}
            </div>

            {isLoadingSessions ? (
              <div className="py-6 text-center text-xs text-stone-400">Đang tải danh sách thiết bị...</div>
            ) : sessions.length === 0 ? (
              <div className="py-5 text-center text-xs text-stone-400 border border-dashed border-stone-200 rounded-xl">
                Chưa ghi nhận phiên đăng nhập nào đang mở.
              </div>
            ) : (
              <div className="space-y-2.5">
                {sessions.map((s) => (
                  <div
                    key={s.id}
                    className="p-3.5 rounded-xl border border-stone-200 bg-stone-50/70 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
                  >
                    <div className="space-y-0.5 min-w-0">
                      <div className="flex items-center gap-2">
                        <span className="text-xs font-bold text-stone-900 truncate">{s.userAgent}</span>
                        {s.currentSession && (
                          <span className="px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200 text-[10px] font-bold shrink-0">
                            Thiết bị hiện tại
                          </span>
                        )}
                      </div>
                      <div className="text-[11px] text-stone-500">
                        IP: <strong className="font-mono text-stone-700">{s.ipAddress}</strong>
                        {s.createdAt && ` • Đăng nhập: ${new Date(s.createdAt).toLocaleString('vi-VN')}`}
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={() => void handleRevokeSession(s.id)}
                      className="px-3 py-1.5 rounded-lg bg-white hover:bg-rose-50 text-rose-700 border border-rose-200 text-xs font-bold shrink-0 transition"
                    >
                      Thu hồi phiên
                    </button>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
