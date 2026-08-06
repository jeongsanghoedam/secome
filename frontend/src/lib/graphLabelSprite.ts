import * as THREE from 'three';

/** 캔버스에 그릴 글자 크기(px). 화면에서 보이는 크기는 sprite.scale 이 정한다. */
const FONT_SIZE = 48;
const PADDING = 12;
/** 라벨의 월드 좌표 높이 — 노드 반지름과 같은 단위다 */
const LABEL_WORLD_HEIGHT = 9;
const LABEL_COLOR = '#e2e8f0';
const FONT = `${FONT_SIZE}px Pretendard, sans-serif`;

/**
 * 텍스트를 캔버스에 그려 스프라이트로 만든다. 스프라이트는 항상 카메라를 향하므로
 * 3D 공간을 어느 각도로 돌려도 글자가 정면으로 읽힌다.
 */
export function createLabelSprite(text: string): THREE.Sprite {
  const canvas = document.createElement('canvas');
  const context = canvas.getContext('2d')!;

  // 캔버스 크기를 정하려면 먼저 폭을 재야 한다
  context.font = FONT;
  const width = Math.ceil(context.measureText(text).width) + PADDING * 2;
  const height = FONT_SIZE + PADDING * 2;
  canvas.width = width;
  canvas.height = height;

  // 캔버스 크기를 바꾸면 2D 컨텍스트 상태가 초기화된다 — 폰트를 다시 지정해야 한다
  context.font = FONT;
  context.textAlign = 'center';
  context.textBaseline = 'middle';
  context.fillStyle = LABEL_COLOR;
  context.fillText(text, width / 2, height / 2);

  const texture = new THREE.CanvasTexture(canvas);
  // 캔버스 크기가 2의 거듭제곱이 아니라 밉맵을 만들 수 없다
  texture.minFilter = THREE.LinearFilter;

  const material = new THREE.SpriteMaterial({
    map: texture,
    transparent: true,
    // 라벨이 노드 구를 가리거나 구에 가려 깜빡이지 않게 깊이 쓰기를 끈다
    depthWrite: false,
  });

  const sprite = new THREE.Sprite(material);
  sprite.scale.set((width / height) * LABEL_WORLD_HEIGHT, LABEL_WORLD_HEIGHT, 1);

  // 스프라이트의 기본 레이캐스트는 알파를 무시하는 사각형 판정이라, 투명한 여백까지 클릭을
  // 가로챈다. 라벨 뒤에 있는 문서 노드를 클릭할 수 없게 되므로 히트 테스트에서 아예 뺀다.
  sprite.raycast = () => {};

  return sprite;
}

/** 스프라이트의 텍스처와 머티리얼을 해제한다. 지오메트리는 three 가 내부에서 공유하므로 건드리지 않는다. */
export function disposeLabelSprite(sprite: THREE.Sprite): void {
  sprite.material.map?.dispose();
  sprite.material.dispose();
}
