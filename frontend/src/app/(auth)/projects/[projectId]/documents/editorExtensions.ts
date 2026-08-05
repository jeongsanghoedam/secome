import { Extension, textblockTypeInputRule } from '@tiptap/core';
import Link from '@tiptap/extension-link';
import StarterKit from '@tiptap/starter-kit';

// 문서 제목이 h1 자리를 쓰므로 본문 제목은 h2 부터 시작한다.
// 툴바의 제목 1·2·3 버튼도 이 순서대로 h2·h3·h4 를 만든다.
const HEADING_LEVELS = [2, 3, 4] as const;

// 마크다운 단축키를 툴바와 같은 단계로 맞춘다 — # → 제목 1(h2), ## → 제목 2(h3), ### → 제목 3(h4).
// StarterKit heading 의 기본 규칙(# → h1)보다 먼저 평가돼야 해서 priority 를 올려 둔다.
const ShiftedHeadingInput = Extension.create({
  name: 'shiftedHeadingInput',
  priority: 200,
  addInputRules() {
    return HEADING_LEVELS.map((level, index) =>
      textblockTypeInputRule({
        find: new RegExp(`^#{${index + 1}}\\s$`),
        type: this.editor.schema.nodes.heading,
        getAttributes: { level },
      }),
    );
  },
});

// 작성 에디터와 읽기 전용 뷰어가 같은 스키마를 써야 저장한 내용이 그대로 렌더된다.
// 밑줄은 뺐다 — 본문 저장 포맷이 마크다운이라(ADR 0017) 표현할 수 없다.
// 새 노드/마크를 넣을 때는 마크다운 표현이 있는지 먼저 확인하고,
// documentMarkdown.ts 의 직렬화 스펙·왕복 테스트를 함께 늘린다.
export const documentExtensions = [
  StarterKit.configure({
    heading: { levels: [...HEADING_LEVELS] },
    // StarterKit 3.x 는 underline·link 를 내장한다 — 명시적으로 꺼야 스키마에서 빠진다.
    // (underline 을 스키마에 남기면 Ctrl+U 가 동작해 직렬화가 던진다)
    underline: false,
    link: false,
  }),
  ShiftedHeadingInput,
  Link.configure({
    openOnClick: false,
    autolink: true,
  }),
];
