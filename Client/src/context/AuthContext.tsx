import { createContext, useContext, useState, useEffect } from 'react';
import type { ReactNode } from 'react';
import type { AuthUser, JwtResponse } from '../types';
import { decodeJwt, isMojibakeOf } from '../utils/jwt';

interface AuthContextType {
  user: AuthUser | null;
  token: string | null;
  isLoading: boolean;
  login: (jwt: JwtResponse) => void;
  logout: () => void;
  isAuthenticated: boolean;
  isAdmin: boolean;
  isDoctor: boolean;
  isPatient: boolean;
}

const AuthContext = createContext<AuthContextType | null>(null);

export const AuthProvider = ({ children }: { children: ReactNode }) => {
  const [user, setUser] = useState<AuthUser | null>(null);
  const [token, setToken] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(true); // true until localStorage is read

  useEffect(() => {
    const storedUser = localStorage.getItem('hms_user');
    const storedToken = localStorage.getItem('hms_token');
    const storedRefreshToken = localStorage.getItem('hms_refresh_token');

    if (storedUser && storedToken) {
      try {
        const parsedUser: AuthUser = JSON.parse(storedUser);

        // Check if access token is expired (or expires within 60s)
        const claims = decodeJwt(storedToken);
        const expMs = claims?.exp ? claims.exp * 1000 : 0;
        const isExpired = expMs < Date.now() + 60_000;

        if (!isExpired) {
          // Auto-heal fullName if stored earlier using legacy Latin-1 atob decoding
          const healedUser =
            claims?.fullName && isMojibakeOf(parsedUser.fullName, claims.fullName)
              ? { ...parsedUser, fullName: claims.fullName }
              : parsedUser;
          if (healedUser !== parsedUser) {
            localStorage.setItem('hms_user', JSON.stringify(healedUser));
          }
          // Token still valid — restore session immediately
          setUser(healedUser);
          setToken(storedToken);
          setIsLoading(false);
        } else if (storedRefreshToken) {
          // Access token expired but we have a refresh token — silently refresh
          fetch('/api/v1/auth/refresh', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ refreshToken: storedRefreshToken }),
          })
            .then((res) => (res.ok ? res.json() : Promise.reject(res)))
            .then((body) => {
              const data = body?.data ?? body ?? {};
              const nextAccess: string | undefined = data.accessToken ?? data.token;
              const nextRefresh: string = data.refreshToken ?? storedRefreshToken;

              if (!nextAccess) throw new Error('No access token');

              // Persist new tokens
              const refreshedClaims = decodeJwt(nextAccess);
              const nextMustChange = Boolean(
                data.mustChangePassword ?? refreshedClaims?.mustChangePassword ?? parsedUser.mustChangePassword ?? false
              );
              localStorage.setItem('hms_token', nextAccess);
              localStorage.setItem('hms_refresh_token', nextRefresh);
              const nextFullName =
                refreshedClaims?.fullName && isMojibakeOf(parsedUser.fullName, refreshedClaims.fullName)
                  ? refreshedClaims.fullName
                  : parsedUser.fullName;
              const updatedUser = {
                ...parsedUser,
                fullName: nextFullName,
                token: nextAccess,
                mustChangePassword: nextMustChange,
              };
              localStorage.setItem('hms_user', JSON.stringify(updatedUser));

              setUser(updatedUser);
              setToken(nextAccess);
            })
            .catch(() => {
              // Refresh failed — clear stale session
              localStorage.removeItem('hms_user');
              localStorage.removeItem('hms_token');
              localStorage.removeItem('hms_refresh_token');
            })
            .finally(() => setIsLoading(false));
        } else {
          // No refresh token available — clear stale session
          localStorage.removeItem('hms_user');
          localStorage.removeItem('hms_token');
          setIsLoading(false);
        }
      } catch {
        localStorage.removeItem('hms_user');
        localStorage.removeItem('hms_token');
        setIsLoading(false);
      }
    } else {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    const handleTokenUpdated = (event: Event) => {
      const detail = (event as CustomEvent<{ accessToken?: string; refreshToken?: string }>).detail;
      if (detail?.accessToken) {
        setToken(detail.accessToken);
        const storedUser = localStorage.getItem('hms_user');
        if (storedUser) {
          try {
            const parsedUser = JSON.parse(storedUser);
            const nextUser = { ...parsedUser, token: detail.accessToken };
            setUser(nextUser);
            localStorage.setItem('hms_user', JSON.stringify(nextUser));
          } catch {
            // ignore invalid payload
          }
        }
      }
    };

    const handleLogout = () => {
      setUser(null);
      setToken(null);
    };

    window.addEventListener('auth:token-updated', handleTokenUpdated as EventListener);
    window.addEventListener('auth:logout', handleLogout as EventListener);

    return () => {
      window.removeEventListener('auth:token-updated', handleTokenUpdated as EventListener);
      window.removeEventListener('auth:logout', handleLogout as EventListener);
    };
  }, []);

  const login = (jwt: JwtResponse) => {
    const claims = decodeJwt(jwt.accessToken);
    const mustChangePassword = Boolean(jwt.mustChangePassword ?? claims?.mustChangePassword ?? false);
    const authUser: AuthUser = {
      id: claims?.id ?? 0,
      username: claims?.sub ?? '',
      email: claims?.email ?? '',
      fullName: claims?.fullName ?? claims?.sub ?? '',
      role: claims?.role as 'ADMIN' | 'DOCTOR' | 'PATIENT',
      token: jwt.accessToken,
      mustChangePassword,
    };
    setUser(authUser);
    setToken(jwt.accessToken);
    localStorage.setItem('hms_user', JSON.stringify(authUser));
    localStorage.setItem('hms_token', jwt.accessToken);
    if (jwt.refreshToken) {
      localStorage.setItem('hms_refresh_token', jwt.refreshToken);
    }
  };

  const logout = () => {
    setUser(null);
    setToken(null);
    localStorage.removeItem('hms_user');
    localStorage.removeItem('hms_token');
    localStorage.removeItem('hms_refresh_token');
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        token,
        isLoading,
        login,
        logout,
        isAuthenticated: !!user,
        isAdmin: user?.role === 'ADMIN',
        isDoctor: user?.role === 'DOCTOR',
        isPatient: user?.role === 'PATIENT',
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = (): AuthContextType => {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
};
