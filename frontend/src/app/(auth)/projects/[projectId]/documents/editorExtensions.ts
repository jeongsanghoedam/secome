import Link from '@tiptap/extension-link';
import Underline from '@tiptap/extension-underline';
import StarterKit from '@tiptap/starter-kit';

// 작성 에디터와 읽기 전용 뷰어가 같은 스키마를 써야 저장한 내용이 그대로 렌더된다
export const documentExtensions = [
  StarterKit,
  Underline,
  Link.configure({
    openOnClick: false,
    autolink: true,
  }),
];
