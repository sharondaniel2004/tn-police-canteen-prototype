import React, { createContext, useContext, useEffect, useState } from 'react';
import { apiFetch, ensureCsrfToken } from '../api/client.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        await ensureCsrfToken();
        const me = await apiFetch('/api/auth/me');
        if (active) setUser(me);
      } catch {
        if (active) setUser(null);
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => {
      active = false;
    };
  }, []);

  const login = async (govtIdCode, password) => {
    const data = await apiFetch('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ govtIdCode, password })
    });
    setUser(data);
    return data;
  };

  const requestOtp = (govtIdCode, mobile) =>
    apiFetch('/api/auth/register/request-otp', {
      method: 'POST',
      body: JSON.stringify({ govtIdCode, mobile })
    });

  const completeRegistration = async (govtIdCode, otp, password) => {
    const data = await apiFetch('/api/auth/register/complete', {
      method: 'POST',
      body: JSON.stringify({ govtIdCode, otp, password })
    });
    setUser(data);
    return data;
  };

  const logout = async () => {
    await apiFetch('/api/auth/logout', { method: 'POST' });
    setUser(null);
  };

  return (
    <AuthContext.Provider value={{ user, loading, login, logout, requestOtp, completeRegistration }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
