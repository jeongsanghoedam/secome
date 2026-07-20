'use client';

import GoogleLoginButton from './GoogleLoginButton';

interface LoginCardProps {
  error?: string;
}

export default function LoginCard({ error }: LoginCardProps) {
  const messages: Record<string, string> = {
    access_denied: '로그인이 취소되었습니다.',
    server_error: '서버 오류가 발생했습니다. 잠시 후 다시 시도해주세요.',
  };
  const errorMessage = error ? (messages[error] || '로그인 중 오류가 발생했습니다.') : '';

  return (
    <div className="w-full max-w-md rounded-md bg-bg-primary p-8 text-center shadow-card">
      <h1 className="mb-2 text-2xl font-bold text-primary">Welcome Back!</h1>
      <p className="mb-8 text-sm text-text-secondary">Login to Your Project</p>

      {error && (
        <div className="mb-6 rounded-sm border border-error/20 bg-error/10 p-3 text-sm font-medium text-error">
          {errorMessage}
        </div>
      )}

      <GoogleLoginButton />
    </div>
  );
}
