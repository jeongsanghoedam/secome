'use client';

import Image from 'next/image';
import Link from 'next/link';

import GoogleLoginButton from './GoogleLoginButton';

const MESSAGES: Record<string, string> = {
  access_denied: '로그인이 취소되었습니다.',
  server_error: '서버 오류가 발생했습니다. 잠시 후 다시 시도해주세요.',
};

interface LoginCardProps {
  error?: string;
}

/**
 * 로그인 카드. 배경(쓰레드·격자)이 흐르는 위에 놓이므로 불투명한 흰 표면으로 덮는다 —
 * 반투명하게 두면 실이 글자 뒤로 지나가 읽기 어려워진다.
 *
 * 정지 표면이라 테두리만 쓰고 그림자는 얹지 않는다(AGENTS.md § 그림자 — 구분 수단은 하나).
 */
export default function LoginCard({ error }: LoginCardProps) {
  const errorMessage = error ? (MESSAGES[error] ?? '로그인 중 오류가 발생했습니다.') : '';

  return (
    <div className="border-border bg-bg-primary mx-auto w-full max-w-md rounded-(--radius-lg) border p-8">
      {/* 좁은 화면에서는 왼쪽 소개가 숨는다 — 브랜드를 알리는 건 이 워드마크뿐이다 */}
      <Image
        src="/logo-wordmark.png"
        alt="SeCoMe"
        width={900}
        height={301}
        priority
        className="mx-auto mb-8 h-9 w-auto"
      />

      <h1 className="text-text-primary text-center text-2xl font-bold break-keep">
        다시 오신 것을 환영합니다
      </h1>
      <p className="text-text-secondary mt-2 text-center text-sm break-keep">
        구글 계정으로 계속하면 바로 시작합니다.
      </p>

      {error && (
        <p
          role="alert"
          className="border-error/20 bg-error/10 text-error animate-fade-slide mt-6 rounded-(--radius-sm) border p-3 text-sm font-medium break-keep"
        >
          {errorMessage}
        </p>
      )}

      <div className="mt-8">
        <GoogleLoginButton />
      </div>

      {/* 소개는 랜딩이 맡는다 — 좁은 화면에서는 왼쪽 소개가 숨으므로 여기에만 길이 남는다 */}
      <Link
        href="/"
        className="text-text-muted hover:text-text-secondary mt-6 block text-center text-xs transition-colors"
      >
        SeCoMe 둘러보기
      </Link>
    </div>
  );
}
