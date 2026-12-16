import React, { Suspense, lazy } from 'react';
import { RoastRushProvider, useRoastRush } from './context/RoastRushContext';
import { MainLayout } from './components/layout/MainLayout';
import { HomeSection } from './features/home/HomeSection';
import { FlashSaleSection } from './features/flash-sale/FlashSaleSection';
import { CatalogSection } from './features/catalog/CatalogSection';
import { ProductDetailPage } from './features/catalog/ProductDetailPage';
import { CheckoutSection } from './features/checkout/CheckoutSection';
import { OrdersPage } from './features/orders/OrdersPage';
import { LoginPage } from './features/auth/LoginPage';
import { RegisterPage } from './features/auth/RegisterPage';
import { ProfilePage } from './features/auth/ProfilePage';
import { ToastContainer } from './components/common/ToastContainer';
import { ErrorBoundary } from './components/common/ErrorBoundary';
import { NotFoundPage } from './components/common/NotFoundPage';

const AdminDashboardPage = lazy(() =>
  import('./features/admin/AdminDashboardPage').then((m) => ({
    default: m.AdminDashboardPage,
  }))
);

const AppRouter: React.FC = () => {
  const { activePage, currentUser } = useRoastRush();

  // 1. Standalone Full-Screen Pages (Tách biệt hoàn toàn không dùng chung Header/Footer bán hàng)
  if (activePage === 'LOGIN') {
    return (
      <>
        <ToastContainer />
        <LoginPage />
      </>
    );
  }

  if (activePage === 'REGISTER') {
    return (
      <>
        <ToastContainer />
        <RegisterPage />
      </>
    );
  }

  if (activePage === 'ADMIN_DASHBOARD') {
    if (!currentUser) {
      return (
        <>
          <ToastContainer />
          <LoginPage />
        </>
      );
    }
    if (currentUser.role !== 'ADMIN') {
      return (
        <MainLayout>
          <HomeSection />
        </MainLayout>
      );
    }
    return (
      <>
        <ToastContainer />
        <Suspense
          fallback={
            <div className="min-h-screen bg-stone-50 flex items-center justify-center text-xs font-bold text-stone-500">
              Đang tải bảng điều khiển quản trị...
            </div>
          }
        >
          <AdminDashboardPage />
        </Suspense>
      </>
    );
  }

  // 2. Storefront E-Commerce Pages (Có Header, Reservation Banner, MiniCart Drawer & Footer cửa hàng)
  return (
    <MainLayout>
      {activePage === 'HOME' && <HomeSection />}
      {activePage === 'FLASH_SALE' && <FlashSaleSection />}
      {activePage === 'CATALOG' && <CatalogSection />}
      {activePage === 'PRODUCT_DETAIL' && <ProductDetailPage />}
      {activePage === 'CHECKOUT' && <CheckoutSection />}
      {activePage === 'ORDERS' && <OrdersPage />}
      {activePage === 'PROFILE' && <ProfilePage />}
      {activePage === 'NOT_FOUND' && <NotFoundPage />}
    </MainLayout>
  );
};

export function App() {
  return (
    <ErrorBoundary>
      <RoastRushProvider>
        <AppRouter />
      </RoastRushProvider>
    </ErrorBoundary>
  );
}

export default App;
