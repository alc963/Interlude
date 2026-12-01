import { describe, expect, test, vi } from 'vitest';
import { EMAIL_ERROR, PASSWORD_ERROR, USERNAME_ERROR, validate_email, validate_password, validate_username } from '../src/utils/validation';
import { jwt_expired } from '../src/bridge/jwt';
import { local_storage_listen, local_storage_remove } from '../src/bridge/local_storage';

describe("Input Validation", () => {
  test("validate_username", () => {
    expect(validate_username("sumi-123")).toBeNull();
    expect(validate_username("12345678901234567")).toBe(USERNAME_ERROR);
    expect(validate_username("ab")).toBe(USERNAME_ERROR);
    expect(validate_username(123 as unknown as string)).toBe(USERNAME_ERROR);
  });

  test("validate_email", () => {
    expect(validate_email("user@example.com")).toBeNull();
    expect(validate_email("not-an-email@.com")).toBe(EMAIL_ERROR);
    expect(validate_email(null as unknown as string)).toBe(EMAIL_ERROR);
  });

  test("validate_password", () => {
    expect(validate_password("12345678")).toBeNull();
    expect(validate_password("1234567")).toBe(PASSWORD_ERROR);
    expect(validate_password(undefined as unknown as string)).toBe(PASSWORD_ERROR);
  });

  test("jwt_expired", () => {
    expect(jwt_expired(null)).toBe(true);
    expect(jwt_expired("not-a-jwt")).toBe(true);
    expect(jwt_expired("h.eyJleHAiOjF9.s")).toBe(true);
    expect(jwt_expired("h.eyJleHAiOjk5OTk5OTk5OTk5fQ.s")).toBe(false);
    expect(jwt_expired("h.e30.s")).toBe(false);
  });
});

describe("Local storage notifications", () => {
  test("does not notify listeners when removing a missing key", () => {
    const values = new Map<string, string>();
    Object.defineProperty(globalThis, "localStorage", {
      configurable: true,
      value: {
        getItem: (key: string) => values.get(key) ?? null,
        removeItem: (key: string) => values.delete(key),
      },
    });
    const listener = vi.fn();
    local_storage_listen(listener);

    local_storage_remove("JWT");

    expect(listener).not.toHaveBeenCalled();

    values.set("JWT", "token");
    local_storage_remove("JWT");

    expect(listener).toHaveBeenCalledWith("JWT", null);
  });
});
