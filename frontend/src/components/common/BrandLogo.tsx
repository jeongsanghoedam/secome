import { API_BASE_PATH } from '@/lib/api';

/** 잘라낸 워드마크의 실제 크기 — 비율 계산용(높이만 지정하면 폭은 여기서 나온다) */
const WIDTH = 900;
const HEIGHT = 301;

/**
 * SeCoMe 워드마크. 로고가 쓰이는 곳은 여기 하나를 통과한다 — 파일을 바꾸거나 경로가
 * 바뀔 때 고칠 자리가 한 곳이다.
 *
 * <p><b>next/image 를 쓰지 않는다.</b> 두 가지가 걸린다.
 * <ul>
 *   <li>최적화 서버는 sharp 를 요구하는데 앱 의존성에 없다(pnpm 스토어에만 있다).
 *       작은 워드마크 하나에 그 의존성을 얹을 이유가 없다.
 *   <li>/dev 배포는 basePath 밑에서 서빙된다 — 정적 파일은 Next 라우팅 밖이라
 *       prefix 를 직접 붙여야 한다(API_BASE_PATH 와 같은 이유).
 * </ul>
 * 그래서 평범한 img 로 직접 가리키고, 비율만 width/height 로 고정해 레이아웃이 덜컹이지
 * 않게 한다.
 */
export function BrandLogo({ className = '' }: { className?: string }) {
  return (
    // eslint-disable-next-line @next/next/no-img-element -- 위 주석: 최적화 서버를 타지 않는다
    <img
      src={`${API_BASE_PATH}/logo.png`}
      alt="SeCoMe"
      width={WIDTH}
      height={HEIGHT}
      className={className}
    />
  );
}
