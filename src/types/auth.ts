export interface AuthResponse {
  access_token: string;
  expires_in: number;
  token_type: string;
  user_id: string;
  email: string;
  created_at: string;
}

export interface AuthenticateUserRequest {
  email: string;
  password: string;
}

export interface RegisterUserRequest {
  email: string;
  password: string;
  firstName: string;
  lastName: string;
  phone: string;
  officialDealer: boolean;
  dealershipName?: string | null;
  dealershipCity?: string | null;
}

export interface ErrorResponse {
  error: string;
  message: string;
  timestamp: string;
  details?: Record<string, string>;
}

export interface User {
  user_id: string;
  email: string;
  created_at: string;
}
