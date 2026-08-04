package com.ssafy.secome.folder.domain;

/**
 * 폴더 이름 규칙. 프론트(useDocuments.ts 의 sanitizeFolderName·validateFolderName)와 같은 규칙을
 * 서버에서도 강제한다 — 브라우저를 거치지 않는 요청이 규칙을 비껴가면 트리 표시와 실제 계층이 어긋난다.
 *
 * <p>허용: 한글(완성형·자모), 영문, 숫자, 공백, 그리고 세 OS 어디서든 쓸 수 있는 {@code - _ . ( ) [ ]}.
 * 특히 {@code /} 는 경로 구분자라 이름에 들어오면 안 된다. Windows 가 막는 {@code \ : * ? " < > |} 도
 * 같은 문자 집합에서 함께 걸러진다.
 *
 * <p>추가로 막는 것:
 * <ul>
 *   <li>앞뒤 공백 — 눈에 보이지 않는 차이로 같은 이름이 둘이 된다</li>
 *   <li>마침표로 끝나는 이름 — Windows 가 조용히 지워서 만든 이름과 실제 이름이 달라진다</li>
 *   <li>{@code .} {@code ..} — OS 가 현재·상위 디렉토리로 읽는다</li>
 *   <li>Windows 예약 장치 이름(CON, NUL, COM1 …) — 확장자를 붙여도 예약이라 뒤를 무시하고 앞만 본다</li>
 * </ul>
 *
 * <p>대소문자 무시를 인라인 플래그({@code (?i)}) 대신 문자 클래스로 편 이유는, 같은 정규식을
 * 프론트·테스트에서 그대로 검증할 수 있게 하기 위해서다.
 */
public final class FolderName {

    /** 컬럼 길이(folders.name)와 같다. 더 짧은 제한은 입력 UI 쪽(FOLDER_NAME_MAX_LENGTH)에서 건다. */
    public static final int MAX_LENGTH = 255;

    private static final String RESERVED =
            "[cC][oO][nN]|[pP][rR][nN]|[aA][uU][xX]|[nN][uU][lL]|[cC][oO][mM][1-9]|[lL][pP][tT][1-9]";
    /** 첫 글자: 허용 문자에서 공백을 뺀 것. */
    private static final String HEAD = "[가-힣ㄱ-ㅎㅏ-ㅣa-zA-Z0-9_.()\\[\\]-]";
    /** 가운데: 공백 허용. */
    private static final String MIDDLE = "[가-힣ㄱ-ㅎㅏ-ㅣa-zA-Z0-9 _.()\\[\\]-]";
    /** 끝 글자: 공백과 마침표를 뺀 것. */
    private static final String TAIL = "[가-힣ㄱ-ㅎㅏ-ㅣa-zA-Z0-9_()\\[\\]-]";

    public static final String REGEX =
            "^(?!(?:" + RESERVED + ")(\\..*)?$)(?!\\.+$)" + HEAD + "(" + MIDDLE + "*" + TAIL + ")?$";

    public static final String MESSAGE =
            "폴더 이름에는 한글·영문·숫자와 - _ . ( ) [ ] 만 쓸 수 있습니다. "
                    + "공백이나 마침표로 끝날 수 없고, 시스템 예약 이름은 쓸 수 없습니다.";

    private FolderName() {
    }
}
