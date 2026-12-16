/** Client-side checks that mirror RegisterRequest/RegistrationProfileFields, so the API rarely has to say no. */

export const isEmail = (value: string) => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value.trim());

export const PASSWORD_MIN = 8;
export const PASSWORD_MAX = 100;
export const NAME_MIN = 2;
export const NAME_MAX = 20;

export const isValidName = (value: string) => {
  const length = value.trim().length;
  return length >= NAME_MIN && length <= NAME_MAX;
};

/** 6 to 30 characters (the API's limits) with at least 6 digits in them. */
export const isValidPhone = (value: string) => {
  const trimmed = value.trim();
  return trimmed.length >= 6 && trimmed.length <= 30 && (trimmed.match(/\d/g)?.length ?? 0) >= 6;
};
