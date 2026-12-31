import React from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';
import { useI18n } from '../i18n/I18nContext.jsx';

export default function Header({ cartCount = 0 }) {
  const { user, logout } = useAuth();
  const { lang, toggleLang, t } = useI18n();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  const homePath = user ? (user.role === 'STAFF' ? '/staff/orders' : '/user') : '/';

  return (
    <header className="topbar">
      <Link to={homePath} className="brand">
        <span className="brand-title">{t('appTitle')}</span>
        <span className="brand-sub">{t('appSubtitle')}</span>
      </Link>

      <nav className="nav-links">
        {user && user.role === 'USER' && (
          <>
            <NavLink to="/user" end className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
              {t('navProducts')}
            </NavLink>
            <NavLink to="/user/cart" className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
              {t('navCart')}
              {cartCount > 0 && <span className="cart-badge">{cartCount}</span>}
            </NavLink>
            <NavLink to="/user/orders" className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
              {t('navOrders')}
            </NavLink>
            <NavLink to="/user/profile" className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
              {t('navProfile')}
            </NavLink>
          </>
        )}
        {user && user.role === 'STAFF' && (
          <>
            <NavLink to="/staff/orders" className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
              {t('navOrderBoard')}
            </NavLink>
            <NavLink to="/staff/pickup" className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
              {t('navPickupScan')}
            </NavLink>
            <NavLink to="/staff" end className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
              {t('navProducts')}
            </NavLink>
            <NavLink to="/staff/preview" className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
              {t('navShopPreview')}
            </NavLink>
          </>
        )}
        <NavLink to="/demo-cards" className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
          {t('navDemoCards')}
        </NavLink>
      </nav>

      <div className="topbar-actions">
        {user && (
          <span className="user-id-chip" title={user.role}>
            {user.govtIdCode}
          </span>
        )}
        <button type="button" className="lang-btn" onClick={toggleLang}>
          {lang === 'en' ? 'தமிழ்' : 'EN'}
        </button>
        {user ? (
          <button type="button" className="nav-btn" onClick={handleLogout}>
            {t('logout')}
          </button>
        ) : (
          <Link to="/login" className="nav-btn">
            {t('login')}
          </Link>
        )}
      </div>
    </header>
  );
}
