'use client';

import { Users } from 'lucide-react';

/**
 * 프로젝트 대표 이미지. 없으면 Users 아이콘 배지로 폴백한다 —
 * 이미지가 없는 프로젝트가 빈 사각형으로 보이지 않게.
 */
export function ProjectAvatar({
  imageUrl,
  name,
  size = 'h-8 w-8',
  iconSize = 18,
}: {
  imageUrl?: string | null;
  name?: string;
  size?: string;
  iconSize?: number;
}) {
  if (imageUrl) {
    return (
      // 스토리지 호스트가 외부라 next/image 대신 img 를 쓴다 (도메인 설정 없이 동작)
      // eslint-disable-next-line @next/next/no-img-element
      <img
        src={imageUrl}
        alt={name ? `${name} 대표 이미지` : '프로젝트 대표 이미지'}
        className={`${size} shrink-0 rounded-md object-cover`}
      />
    );
  }

  return (
    // 02(bg-tertiary) — 멤버 아바타 폴백(MemberAvatar)과 같은 중립 표면.
    // 예전 🦊 이모지 때는 --color-logo(장식 유채색)가 배경이었지만, 무채색 아이콘에는
    // 그 색이 튀어 보인다 — 이제 코드베이스에서 이 토큰을 쓰는 곳은 없다.
    <div className={`bg-bg-tertiary flex ${size} shrink-0 items-center justify-center rounded-md`}>
      <Users size={iconSize} className="text-text-secondary" />
    </div>
  );
}
