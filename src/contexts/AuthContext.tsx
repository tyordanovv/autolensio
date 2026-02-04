import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { AuthResponse, User, AuthenticateUserRequest, ErrorResponse } from '@/types/auth';

interface AuthContextType {
  user: User | null;
  token: string | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  login: (credentials: AuthenticateUserRequest) => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

const TOKEN_KEY = 'car_analytics_token';
const USER_KEY = 'car_analytics_user';

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [user, setUser] = useState<User | null>(null);
  const [token, setToken] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  // Initialize auth state from localStorage
  useEffect(() => {
    const storedToken = localStorage.getItem(TOKEN_KEY);
    const storedUser = localStorage.getItem(USER_KEY);

    if (storedToken && storedUser) {
      setToken(storedToken);
      setUser(JSON.parse(storedUser));
    }
    setIsLoading(false);
  }, []);

  const login = useCallback(async (credentials: AuthenticateUserRequest) => {
    // Mock authentication for development (admin@admin.com/admin)
    if (credentials.email === 'admin@admin.com' && credentials.password === 'admin') {
      const mockResponse: AuthResponse = {
        access_token: 'mock-jwt-token-' + Date.now(),
        expires_in: 3600,
        token_type: 'Bearer',
        user_id: 'mock-user-001',
        email: 'admin@caranalytics.com',
        created_at: new Date().toISOString(),
      };

      localStorage.setItem(TOKEN_KEY, mockResponse.access_token);
      const userData: User = {
        user_id: mockResponse.user_id,
        email: mockResponse.email,
        created_at: mockResponse.created_at,
      };
      localStorage.setItem(USER_KEY, JSON.stringify(userData));
      setToken(mockResponse.access_token);
      setUser(userData);
      return;
    }

    // Real API authentication
    const response = await fetch('/api/auth/login', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(credentials),
    });

    if (!response.ok) {
      const errorData: ErrorResponse = await response.json();
      throw new Error(errorData.message || 'Login failed');
    }

    const authResponse: AuthResponse = await response.json();

    // Store token and user info
    localStorage.setItem(TOKEN_KEY, authResponse.access_token);
    const userData: User = {
      user_id: authResponse.user_id,
      email: authResponse.email,
      created_at: authResponse.created_at,
    };
    localStorage.setItem(USER_KEY, JSON.stringify(userData));

    setToken(authResponse.access_token);
    setUser(userData);
  }, []);

  const logout = useCallback(() => {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    setToken(null);
    setUser(null);
  }, []);

  const value: AuthContextType = {
    user,
    token,
    isAuthenticated: !!token,
    isLoading,
    login,
    logout,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
};

export const useAuth = () => {
  const context = useContext(AuthContext);
  if (context === undefined) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
};

// Helper function for authenticated API calls
export const getAuthHeaders = (): HeadersInit => {
  const token = localStorage.getItem(TOKEN_KEY);
  return {
    'Content-Type': 'application/json',
    ...(token && { Authorization: `Bearer ${token}` }),
  };
};
