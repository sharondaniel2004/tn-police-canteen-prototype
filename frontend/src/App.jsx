import React, { useEffect, useState } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import Header from './components/Header.jsx';
import ProtectedRoute from './components/ProtectedRoute.jsx';
import { useAuth } from './context/AuthContext.jsx';
import { useI18n } from './i18n/I18nContext.jsx';
import { apiFetch } from './api/client.js';
import HomePage from './pages/public/HomePage.jsx';
import LoginPage from './pages/public/LoginPage.jsx';
import RegisterPage from './pages/public/RegisterPage.jsx';
import DemoCardsPage from './pages/public/DemoCardsPage.jsx';
import ProductsPage from './pages/user/ProductsPage.jsx';
import CartPage from './pages/user/CartPage.jsx';
import CardScanPage from './pages/user/CardScanPage.jsx';
import OrderStatusPage from './pages/user/OrderStatusPage.jsx';
import OrderHistoryPage from './pages/user/OrderHistoryPage.jsx';
import ProfilePage from './pages/user/ProfilePage.jsx';
import StaffProductsPage from './pages/staff/StaffProductsPage.jsx';
import ShopPreviewPage from './pages/staff/ShopPreviewPage.jsx';
import StaffOrderBoardPage from './pages/staff/StaffOrderBoardPage.jsx';
import StaffPickupScanPage from './pages/staff/StaffPickupScanPage.jsx';

export default function App() {
  const { t } = useI18n();
  const { user } = useAuth();
  const [cartCount, setCartCount] = useState(0);

  useEffect(() => {
    if (user && user.role === 'USER') {
      apiFetch('/api/user/cart')
        .then((data) => setCartCount(data.totalQty || 0))
        .catch(() => setCartCount(0));
    } else {
      setCartCount(0);
    }
  }, [user]);

  return (
    <BrowserRouter>
      <div className="app-shell">
        <Header cartCount={cartCount} />
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/demo-cards" element={<DemoCardsPage />} />
          <Route path="/user" element={<ProtectedRoute role="USER"><ProductsPage onCartUpdated={setCartCount} /></ProtectedRoute>} />
          <Route path="/user/cart" element={<ProtectedRoute role="USER"><CartPage onCartUpdated={setCartCount} /></ProtectedRoute>} />
          <Route path="/user/checkout/:orderId/card" element={<ProtectedRoute role="USER"><CardScanPage onCartUpdated={setCartCount} /></ProtectedRoute>} />
          <Route path="/user/orders" element={<ProtectedRoute role="USER"><OrderHistoryPage /></ProtectedRoute>} />
          <Route path="/user/orders/:orderId" element={<ProtectedRoute role="USER"><OrderStatusPage /></ProtectedRoute>} />
          <Route path="/user/profile" element={<ProtectedRoute role="USER"><ProfilePage /></ProtectedRoute>} />
          <Route path="/staff" element={<ProtectedRoute role="STAFF"><StaffProductsPage /></ProtectedRoute>} />
          <Route path="/staff/preview" element={<ProtectedRoute role="STAFF"><ShopPreviewPage /></ProtectedRoute>} />
          <Route path="/staff/orders" element={<ProtectedRoute role="STAFF"><StaffOrderBoardPage /></ProtectedRoute>} />
          <Route path="/staff/pickup" element={<ProtectedRoute role="STAFF"><StaffPickupScanPage /></ProtectedRoute>} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
        <footer className="footer">{t('prototypeFooter')}</footer>
      </div>
    </BrowserRouter>
  );
}
