import { Extension, textblockTypeInputRule } from '@tiptap/core';
import Link from '@tiptap/extension-link';
import Underline from '@tiptap/extension-underline';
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

// 작성 에디터와 읽기 전용 뷰어가 같은 스키마를 써야 저장한 내용이 그대로 렌더된다
export const documentExtensions = [
  StarterKit.configure({
    heading: { levels: [...HEADING_LEVELS] },
  }),
  ShiftedHeadingInput,
  Underline,
  Link.configure({
    openOnClick: false,
    autolink: true,
  }),
];
