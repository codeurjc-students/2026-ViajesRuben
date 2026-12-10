/** Mirrors the backend UserDTO. The avatar bytes are read from `/api/v1/images/{avatarId}`. */
export interface User {
  id: number;
  name: string;
  email: string;
  role: 'USER' | 'ADMIN';
  /** Null when the user has no avatar. */
  avatarId: string | null;
  /** ISO date (`2026-10-24`). */
  registrationDate: string;
}

export type UserStatus = 'ACTIVE' | 'BLOCKED';

/** Mirrors the backend AdminUserDTO: a user as the administrator manages them. */
export interface AdminUser {
  id: number;
  name: string;
  email: string;
  status: UserStatus;
  /** ISO date (`2026-10-24`). */
  registrationDate: string;
}

export interface Credentials {
  email: string;
  password: string;
}

export interface RegisterData extends Credentials {
  name: string;
}

/** The editable details of one's own profile. */
export interface ProfileData {
  name: string;
  email: string;
}

export interface PasswordChange {
  currentPassword: string;
  newPassword: string;
}

/** Mirrors the backend TelegramStatusDTO. */
export interface TelegramStatus {
  /** False when the application has no Telegram bot. */
  available: boolean;
  connected: boolean;
}

/** Mirrors the backend TelegramLinkDTO: the one-time link to the bot. */
export interface TelegramLink {
  url: string;
  /** ISO instant (`2026-12-10T10:15:00Z`). */
  expiresAt: string;
}
