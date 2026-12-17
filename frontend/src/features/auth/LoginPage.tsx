import React, { useState } from 'react';
import axios from 'axios';
import {
  AlertCircle,
  ArrowLeft,
  Award,
  CheckCircle2,
  Coffee,
  Eye,
  EyeOff,
  KeyRound,
  Lock,
  Mail,
  X,
} from 'lucide-react';
import { useRoastRush } from '../../context/RoastRushContext';
import { authApi } from './api/auth.api';

const STRONG_PASSWORD_REGEX = /^(?=.*[A-Za-z])(?=.*\d).{8,}$/;

export const LoginPage: React.FC = () => {
  const { loginUser, setActivePage } = useRoastRush();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [rememberMe, setRememberMe] = useState(true);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const [isForgotOpen, setIsForgotOpen] = useState(false);
  const [forgotStep, setForgotStep] = useState<'EMAIL' | 'OTP'>('EMAIL');
  const [forgotEmail, setForgotEmail] = useState('');
  const [otpCode, setOtpCode] = useState('');
  const [resetNewPassword, setResetNewPassword] = useState('');
  const [resetConfirmPassword, setResetConfirmPassword] = useState('');
  const [forgotSubmitting, setForgotSubmitting] = useState(false);
  const [resendCooldown, setResendCooldown] = useState(0);
  const [forgotFeedback, setForgotFeedback] = useState<{
    type: 'success' | 'error';
    text: string;
  } | null>(null);

  React.useEffect(() => {
    if (resendCooldown <= 0) return;
    const t = setTimeout(() => setResendCooldown((c) => Math.max(0, c - 1)), 1000);
    return () => clearTimeout(t);
  }, [resendCooldown]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!email.trim() || !password.trim() || isSubmitting) return;
    setIsSubmitting(true);
    try {
      await loginUser(email.trim(), password, rememberMe);
    } finally {
      setIsSubmitting(false);
    }
  };

  const openForgotModal = () => {
    setForgotEmail(email.trim());
    setOtpCode('');
    setResetNewPassword('');
    setResetConfirmPassword('');
    setForgotStep('EMAIL');
    setForgotFeedback(null);
    setIsForgotOpen(true);
  };

  const triggerSendOtp = async () => {
    if (!forgotEmail.trim() || forgotSubmitting) return;
    setForgotSubmitting(true);
    setForgotFeedback(null);
    try {
      const res = await authApi.forgotPasswordApi(forgotEmail.trim());
      setForgotStep('OTP');
      setResendCooldown(30);
      setForgotFeedback({
        type: 'success',
        text:
          res.message ||
          'Nếu email tồn tại trong hệ thống, mã OTP 6 chữ số đã được gửi. Vui lòng kiểm tra hộp thư.',
      });
    } catch (err) {
      const message = axios.isAxiosError(err)
        ? (err.response?.data as { message?: string } | undefined)?.message ||
          'Không thể gửi yêu cầu khôi phục mật khẩu.'
        : 'Không thể gửi yêu cầu khôi phục mật khẩu.';
      setForgotFeedback({ type: 'error', text: message });
    } finally {
      setForgotSubmitting(false);
    }
  };

  const handleRequestOtp = async (e: React.FormEvent) => {
    e.preventDefault();
    await triggerSendOtp();
  };

  const handleResetPassword = async (e: React.FormEvent) => {
    e.preventDefault();
    if (forgotSubmitting) return;

    if (!/^\d{6}$/.test(otpCode.trim())) {
      setForgotFeedback({ type: 'error', text: 'Mã OTP phải gồm đúng 6 chữ số.' });
      return;
    }
    if (!STRONG_PASSWORD_REGEX.test(resetNewPassword)) {
      setForgotFeedback({
        type: 'error',
        text: 'Mật khẩu mới phải có ít nhất 8 ký tự, bao gồm cả chữ cái và chữ số.',
      });
      return;
    }
    if (resetNewPassword !== resetConfirmPassword) {
      setForgotFeedback({ type: 'error', text: 'Mật khẩu xác nhận không khớp.' });
      return;
    }

    setForgotSubmitting(true);
    setForgotFeedback(null);
    try {
      await authApi.resetPasswordApi({
        email: forgotEmail.trim(),
        otp: otpCode.trim(),
        newPassword: resetNewPassword,
      });
      setForgotFeedback({
        type: 'success',
        text: 'Đặt lại mật khẩu thành công! Bạn có thể đăng nhập bằng mật khẩu mới ngay bây giờ.',
      });
      setEmail(forgotEmail.trim());
      setPassword('');
      setTimeout(() => {
        setIsForgotOpen(false);
      }, 1500);
    } catch (err) {
      const message = axios.isAxiosError(err)
        ? (err.response?.data as { message?: string } | undefined)?.message ||
          'Mã OTP không hợp lệ hoặc đã hết hạn.'
        : 'Không thể đặt lại mật khẩu. Vui lòng thử lại.';
      setForgotFeedback({ type: 'error', text: message });
    } finally {
      setForgotSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen bg-stone-50 grid grid-cols-1 lg:grid-cols-12 font-sans">
      {/* Left Column: Brand Storytelling & Specialty Coffee Visual */}
      <div className="hidden lg:flex lg:col-span-6 relative bg-stone-900 text-white p-12 flex-col justify-between overflow-hidden">
        <img
          src="https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=1400&q=85"
          alt="RoastRush Specialty Roastery"
          className="absolute inset-0 w-full h-full object-cover opacity-35"
        />
        <div className="absolute inset-0 bg-gradient-to-t from-stone-950 via-stone-900/60 to-transparent" />

        {/* Top Brand Header */}
        <div className="relative z-10 flex items-center justify-between">
          <div
            onClick={() => setActivePage('HOME')}
            className="flex items-center gap-3 cursor-pointer"
          >
            <div className="w-11 h-11 rounded-2xl bg-amber-700 flex items-center justify-center text-white shadow-lg">
              <Coffee className="w-6 h-6" />
            </div>
            <div>
              <span className="text-xl font-black tracking-tight text-white block leading-none">
                ROASTRUSH
              </span>
              <span className="text-[11px] text-amber-300 font-semibold tracking-wider uppercase">
                Specialty Roastery
              </span>
            </div>
          </div>

          <button
            onClick={() => setActivePage('HOME')}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-full bg-white/10 hover:bg-white/20 backdrop-blur text-xs font-semibold text-white transition"
          >
            <ArrowLeft className="w-4 h-4" />
            Quay về Cửa hàng
          </button>
        </div>

        {/* Middle Quote & Highlights */}
        <div className="relative z-10 max-w-lg space-y-6 my-auto">
          <div className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-amber-500/20 border border-amber-400/30 text-amber-300 text-xs font-bold">
            <Award className="w-4 h-4" />
            Hạt Đặc Sản Tuyển Chọn SCA 85+
          </div>

          <h2 className="text-3xl xl:text-4xl font-black leading-tight">
            Trải nghiệm những mẻ rang Micro-lot giới hạn từ khắp thế giới.
          </h2>

          <p className="text-sm text-stone-300 leading-relaxed">
            Đăng nhập tài khoản thành viên RoastRush để nhận quyền ưu tiên săn Flash Sale hạt Panama Geisha, Ethiopia
            Anaerobic và lưu trữ hồ sơ cỡ xay yêu thích của bạn.
          </p>

          <div className="space-y-3 pt-2">
            <div className="flex items-center gap-3 text-sm text-stone-200">
              <CheckCircle2 className="w-4 h-4 text-amber-400 shrink-0" />
              <span>Giữ suất ưu đãi độc quyền 15 phút khi săn Flash Sale</span>
            </div>
            <div className="flex items-center gap-3 text-sm text-stone-200">
              <CheckCircle2 className="w-4 h-4 text-amber-400 shrink-0" />
              <span>Tích điểm nâng hạng thành viên Roaster VIP</span>
            </div>
            <div className="flex items-center gap-3 text-sm text-stone-200">
              <CheckCircle2 className="w-4 h-4 text-amber-400 shrink-0" />
              <span>Theo dõi lịch sử ngày rang (Roast Date) và vận đơn chi tiết</span>
            </div>
          </div>
        </div>

        {/* Bottom Footer Info */}
        <div className="relative z-10 flex items-center justify-between text-xs text-stone-400 border-t border-white/10 pt-6">
          <span>© 2026 RoastRush Specialty Coffee Vietnam</span>
          <span>Panama • Ethiopia • Colombia • Cầu Đất</span>
        </div>
      </div>

      {/* Right Column: Clean Login Form */}
      <div className="lg:col-span-6 flex flex-col justify-center px-6 py-12 sm:px-12 xl:px-24 bg-white">
        <div className="w-full max-w-md mx-auto space-y-8">
          {/* Mobile Back Button */}
          <div className="lg:hidden flex items-center justify-between">
            <button
              onClick={() => setActivePage('HOME')}
              className="inline-flex items-center gap-2 text-xs font-semibold text-stone-600 hover:text-stone-900"
            >
              <ArrowLeft className="w-4 h-4" />
              Quay về Cửa hàng
            </button>
          </div>

          <div className="space-y-2">
            <h1 className="text-2xl sm:text-3xl font-black text-stone-900 tracking-tight">
              Chào mừng trở lại
            </h1>
            <p className="text-sm text-stone-500">
              Nhập thông tin tài khoản của bạn để tiếp tục mua sắm hoặc truy cập trang Quản trị.
            </p>
          </div>

          <form onSubmit={handleSubmit} className="space-y-5">
            <div className="space-y-1.5">
              <label className="text-xs font-bold uppercase tracking-wider text-stone-700">
                Địa chỉ Email
              </label>
              <div className="relative">
                <Mail className="w-4 h-4 text-stone-400 absolute left-4 top-1/2 -translate-y-1/2" />
                <input
                  type="email"
                  required
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="name@company.com"
                  className="w-full pl-11 pr-4 py-3 rounded-xl border border-stone-300 text-sm text-stone-900 focus:outline-none focus:border-amber-800 focus:ring-2 focus:ring-amber-800/15 transition"
                />
              </div>
            </div>

            <div className="space-y-1.5">
              <div className="flex items-center justify-between">
                <label className="text-xs font-bold uppercase tracking-wider text-stone-700">
                  Mật khẩu
                </label>
                <button
                  type="button"
                  onClick={openForgotModal}
                  className="text-xs font-semibold text-amber-800 hover:underline"
                >
                  Quên mật khẩu?
                </button>
              </div>
              <div className="relative">
                <Lock className="w-4 h-4 text-stone-400 absolute left-4 top-1/2 -translate-y-1/2" />
                <input
                  type={showPassword ? 'text' : 'password'}
                  required
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="••••••••"
                  className="w-full pl-11 pr-11 py-3 rounded-xl border border-stone-300 text-sm text-stone-900 focus:outline-none focus:border-amber-800 focus:ring-2 focus:ring-amber-800/15 transition"
                />
                <button
                  type="button"
                  onClick={() => setShowPassword(!showPassword)}
                  className="absolute right-3.5 top-1/2 -translate-y-1/2 text-stone-400 hover:text-stone-700"
                >
                  {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                </button>
              </div>
            </div>

            <div className="flex items-center justify-between text-xs">
              <label className="flex items-center gap-2 text-stone-600 cursor-pointer">
                <input
                  type="checkbox"
                  checked={rememberMe}
                  onChange={(e) => setRememberMe(e.target.checked)}
                  className="rounded border-stone-300 text-amber-800 focus:ring-amber-800"
                />
                <span>Duy trì đăng nhập trên thiết bị này</span>
              </label>
            </div>

            <button
              type="submit"
              disabled={isSubmitting}
              className="w-full py-3.5 rounded-xl bg-amber-800 hover:bg-amber-900 disabled:bg-stone-300 disabled:cursor-not-allowed text-white font-bold text-sm transition shadow-sm"
            >
              {isSubmitting ? 'Đang đăng nhập...' : 'Đăng nhập vào Cửa hàng'}
            </button>
          </form>

          <div className="text-center text-sm text-stone-600 pt-4 border-t border-stone-100">
            Bạn chưa có tài khoản?{' '}
            <button
              onClick={() => setActivePage('REGISTER')}
              className="font-bold text-amber-800 hover:underline"
            >
              Đăng ký tài khoản mới
            </button>
          </div>
        </div>
      </div>

      {isForgotOpen && (
        <div className="fixed inset-0 z-50 bg-stone-950/60 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-white w-full max-w-md rounded-3xl border border-stone-200 shadow-2xl overflow-hidden">
            <div className="flex items-center justify-between px-6 py-4 border-b border-stone-100">
              <div className="flex items-center gap-2.5">
                <span className="w-9 h-9 rounded-xl bg-amber-100 text-amber-900 flex items-center justify-center">
                  <KeyRound className="w-4 h-4" />
                </span>
                <div>
                  <h3 className="text-sm font-black text-stone-900">Khôi phục mật khẩu</h3>
                  <p className="text-xs text-stone-500">
                    {forgotStep === 'EMAIL'
                      ? 'Bước 1/2: Nhập email để nhận mã OTP 6 chữ số'
                      : 'Bước 2/2: Xác thực OTP và đặt mật khẩu mới'}
                  </p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setIsForgotOpen(false)}
                className="p-2 rounded-xl text-stone-400 hover:text-stone-700 hover:bg-stone-100 transition"
                aria-label="Đóng hộp thoại khôi phục mật khẩu"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="p-6 space-y-4">
              {forgotFeedback && (
                <div
                  className={`p-3 rounded-xl border text-xs flex items-start gap-2 ${
                    forgotFeedback.type === 'success'
                      ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
                      : 'bg-red-50 border-red-200 text-red-800'
                  }`}
                >
                  {forgotFeedback.type === 'success' ? (
                    <CheckCircle2 className="w-4 h-4 shrink-0 mt-0.5" />
                  ) : (
                    <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
                  )}
                  <span>{forgotFeedback.text}</span>
                </div>
              )}

              {forgotStep === 'EMAIL' ? (
                <form onSubmit={handleRequestOtp} className="space-y-4">
                  <div className="space-y-1.5">
                    <label className="text-xs font-bold uppercase tracking-wider text-stone-700">
                      Email tài khoản
                    </label>
                    <input
                      type="email"
                      required
                      value={forgotEmail}
                      onChange={(e) => setForgotEmail(e.target.value)}
                      placeholder="name@company.com"
                      className="w-full px-4 py-2.5 rounded-xl border border-stone-300 text-sm text-stone-900 focus:outline-none focus:border-amber-800 focus:ring-2 focus:ring-amber-800/15"
                    />
                  </div>
                  <div className="flex items-center justify-end gap-2 pt-2">
                    <button
                      type="button"
                      onClick={() => setIsForgotOpen(false)}
                      className="px-4 py-2.5 rounded-xl border border-stone-200 text-xs font-bold text-stone-700 hover:bg-stone-50"
                    >
                      Hủy
                    </button>
                    <button
                      type="submit"
                      disabled={forgotSubmitting}
                      className="px-5 py-2.5 rounded-xl bg-amber-800 hover:bg-amber-900 disabled:bg-stone-300 text-white text-xs font-bold transition"
                    >
                      {forgotSubmitting ? 'Đang gửi OTP...' : 'Gửi mã OTP'}
                    </button>
                  </div>
                </form>
              ) : (
                <form onSubmit={handleResetPassword} className="space-y-3.5">
                  <div className="space-y-1">
                    <label className="text-xs font-bold uppercase tracking-wider text-stone-700">
                      Mã OTP (6 chữ số)
                    </label>
                    <input
                      type="text"
                      required
                      maxLength={6}
                      value={otpCode}
                      onChange={(e) => setOtpCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                      placeholder="Nhập 6 chữ số OTP"
                      className="w-full px-4 py-2.5 rounded-xl border border-stone-300 text-sm tracking-widest font-mono text-stone-900 focus:outline-none focus:border-amber-800 focus:ring-2 focus:ring-amber-800/15"
                    />
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs font-bold uppercase tracking-wider text-stone-700">
                      Mật khẩu mới (tối thiểu 8 ký tự, gồm chữ và số)
                    </label>
                    <input
                      type="password"
                      required
                      value={resetNewPassword}
                      onChange={(e) => setResetNewPassword(e.target.value)}
                      placeholder="••••••••"
                      className="w-full px-4 py-2.5 rounded-xl border border-stone-300 text-sm text-stone-900 focus:outline-none focus:border-amber-800 focus:ring-2 focus:ring-amber-800/15"
                    />
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs font-bold uppercase tracking-wider text-stone-700">
                      Xác nhận mật khẩu mới
                    </label>
                    <input
                      type="password"
                      required
                      value={resetConfirmPassword}
                      onChange={(e) => setResetConfirmPassword(e.target.value)}
                      placeholder="••••••••"
                      className="w-full px-4 py-2.5 rounded-xl border border-stone-300 text-sm text-stone-900 focus:outline-none focus:border-amber-800 focus:ring-2 focus:ring-amber-800/15"
                    />
                  </div>
                  <div className="flex items-center justify-between pt-2">
                    <button
                      type="button"
                      disabled={resendCooldown > 0 || forgotSubmitting}
                      onClick={() => void triggerSendOtp()}
                      className="text-xs font-semibold text-amber-800 hover:text-amber-950 disabled:text-stone-400 hover:underline"
                    >
                      {resendCooldown > 0 ? `Gửi lại OTP (${resendCooldown}s)` : 'Gửi lại mã OTP'}
                    </button>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => setIsForgotOpen(false)}
                        className="px-4 py-2.5 rounded-xl border border-stone-200 text-xs font-bold text-stone-700 hover:bg-stone-50"
                      >
                        Đóng
                      </button>
                      <button
                        type="submit"
                        disabled={forgotSubmitting}
                        className="px-5 py-2.5 rounded-xl bg-amber-800 hover:bg-amber-900 disabled:bg-stone-300 text-white text-xs font-bold transition"
                      >
                        {forgotSubmitting ? 'Đang cập nhật...' : 'Xác nhận đặt lại'}
                      </button>
                    </div>
                  </div>
                </form>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

