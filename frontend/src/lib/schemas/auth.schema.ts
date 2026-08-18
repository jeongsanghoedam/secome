import { z } from 'zod';

/**
 * Login Schema
 * Used for standard email/password authentication
 */
export const loginSchema = z.object({
  email: z.string().email('유효하지 않은 이메일 주소입니다.'),
  password: z.string().min(8, '비밀번호는 8자 이상이어야 합니다.'),
  rememberMe: z.boolean().optional().default(false),
});

/**
 * Registration Schema
 * Extends the login schema with additional fields
 */
export const registerSchema = loginSchema
  .extend({
    name: z.string().min(2, '이름은 2자 이상이어야 합니다.'),
    confirmPassword: z.string(),
  })
  .refine((data) => data.password === data.confirmPassword, {
    message: '비밀번호가 일치하지 않습니다.',
    path: ['confirmPassword'],
  });

export type LoginInput = z.infer<typeof loginSchema>;
export type RegisterInput = z.infer<typeof registerSchema>;
