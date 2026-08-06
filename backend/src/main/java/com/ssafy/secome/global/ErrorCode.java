package com.ssafy.secome.global;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {

    COMMON_001(HttpStatus.BAD_REQUEST, "COMMON_001", "잘못된 요청입니다."),
    COMMON_002(HttpStatus.UNAUTHORIZED, "COMMON_002", "인증이 필요합니다."),
    COMMON_003(HttpStatus.FORBIDDEN, "COMMON_003", "접근 권한이 없습니다."),
    COMMON_004(HttpStatus.NOT_FOUND, "COMMON_004", "요청한 리소스를 찾을 수 없습니다."),
    COMMON_005(HttpStatus.METHOD_NOT_ALLOWED, "COMMON_005", "지원하지 않는 HTTP 메서드입니다."),
    COMMON_006(HttpStatus.PAYLOAD_TOO_LARGE, "COMMON_006", "업로드할 수 있는 크기를 넘었습니다."),
    COMMON_500(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_500", "서버 오류가 발생했습니다."),

    AUTH_001(HttpStatus.UNAUTHORIZED, "AUTH_001", "Access Token이 유효하지 않거나 만료되었습니다."),
    AUTH_002(HttpStatus.UNAUTHORIZED, "AUTH_002", "Refresh Token이 없습니다."),
    AUTH_003(HttpStatus.UNAUTHORIZED, "AUTH_003", "Refresh Token이 위조되었거나 서버 저장값과 일치하지 않습니다."),
    AUTH_004(HttpStatus.UNAUTHORIZED, "AUTH_004", "Refresh Token이 만료되었습니다."),
    AUTH_005(HttpStatus.FORBIDDEN, "AUTH_005", "권한이 부족합니다."),
    AUTH_006(HttpStatus.UNAUTHORIZED, "AUTH_006", "구글 OAuth 인증에 실패했습니다."),

    MEETING_001(HttpStatus.NOT_FOUND, "MEETING_001", "회의를 찾을 수 없습니다."),
    MEETING_002(HttpStatus.BAD_REQUEST, "MEETING_002", "요청한 안건이 해당 회의에 속하지 않습니다."),
    MEETING_003(HttpStatus.FORBIDDEN, "MEETING_003", "해당 회의의 대화 로그를 조회할 권한이 없습니다."),
    MEETING_004(HttpStatus.FORBIDDEN, "MEETING_004", "해당 프로젝트의 멤버가 아닙니다."),
    MEETING_005(HttpStatus.FORBIDDEN, "MEETING_005",  "초대받지 않은 회의입니다."),
    MEETING_006(HttpStatus.CONFLICT, "MEETING_006", "회의 정원이 초과되었습니다."),
    MEETING_007(HttpStatus.NOT_FOUND, "MEETING_007", "대상 참가자를 찾을 수 없습니다."),
    MEETING_008(HttpStatus.BAD_REQUEST, "MEETING_008", "자기 자신을 강퇴 대상으로 지정할 수 없습니다."),
    MEETING_009(HttpStatus.BAD_REQUEST, "MEETING_009", "회의 시작 시각은 과거일 수 없습니다."),
    MEETING_010(HttpStatus.CONFLICT, "MEETING_010", "예약 상태의 회의만 변경할 수 있습니다."),
    MEETING_011(HttpStatus.CONFLICT, "MEETING_011", "아직 입장할 수 있는 시간이 아닙니다."),
    MEETING_012(HttpStatus.PRECONDITION_FAILED, "MEETING_012", "다른 요청과 충돌했습니다. 새로고침 후 다시 시도해주세요."),
    MEETING_013(HttpStatus.NOT_FOUND, "MEETING_013", "세션을 찾을 수 없습니다."),
    MEETING_014(HttpStatus.CONFLICT, "MEETING_014", "이전 세션이 아직 종료되지 않았습니다."),
    MEETING_015(HttpStatus.CONFLICT, "MEETING_015", "세션 상태가 유효하지 않습니다."),
    MEETING_016(HttpStatus.UNAUTHORIZED, "MEETING_016", "녹음 웹훅을 신뢰할 수 없습니다."),

    DOC_001(HttpStatus.NOT_FOUND, "DOC_001", "문서를 찾을 수 없습니다."),
    DOC_003(HttpStatus.BAD_REQUEST, "DOC_003", "유효하지 않은 문서 카테고리입니다."),
    DOC_004(HttpStatus.FORBIDDEN, "DOC_004", "해당 프로젝트의 멤버가 아닙니다."),

    PROJECT_001(HttpStatus.FORBIDDEN, "PROJECT_001", "이 프로젝트의 리더가 아닙니다."),
    PROJECT_002(HttpStatus.CONFLICT, "PROJECT_002", "이미 이 프로젝트의 멤버입니다."),
    PROJECT_003(HttpStatus.CONFLICT, "PROJECT_003", "프로젝트 정원이 초과되었습니다."),
    PROJECT_004(HttpStatus.NOT_FOUND, "PROJECT_004", "프로젝트에 해당 멤버가 없습니다."),
    PROJECT_005(HttpStatus.CONFLICT, "PROJECT_005", "리더는 제거(탈퇴)될 수 없습니다."),
    PROJECT_006(HttpStatus.FORBIDDEN, "PROJECT_006", "해당 프로젝트의 멤버가 아닙니다."),
    PROJECT_007(HttpStatus.NOT_FOUND, "PROJECT_007", "존재하지 않는 프로젝트입니다."),
    PROJECT_008(HttpStatus.NOT_FOUND, "PROJECT_008", "유효하지 않은 초대 코드입니다."),
    PROJECT_009(HttpStatus.BAD_REQUEST, "PROJECT_009", "png, jpeg, webp 이미지만 올릴 수 있습니다."),
    PROJECT_010(HttpStatus.PAYLOAD_TOO_LARGE, "PROJECT_010", "대표 이미지는 5MB를 넘을 수 없습니다."),
    // 요청 형식이 틀린 게(400) 아니라 리소스의 현재 상태와 충돌하는 요청이다 — 정원 초과와 같은 계열
    PROJECT_011(HttpStatus.CONFLICT, "PROJECT_011", "인터뷰 문답은 프로젝트당 최대 30개입니다."),

    FOLDER_001(HttpStatus.NOT_FOUND, "FOLDER_001", "폴더를 찾을 수 없습니다."),
    FOLDER_002(HttpStatus.FORBIDDEN, "FOLDER_002", "해당 프로젝트의 멤버가 아닙니다."),
    FOLDER_003(HttpStatus.CONFLICT, "FOLDER_003", "자기 자신이나 하위 폴더로는 옮길 수 없습니다."),

    MINUTES_001(HttpStatus.NOT_FOUND, "MINUTES_001", "회의록이 아직 생성되지 않았습니다."),
    MINUTES_002(HttpStatus.CONFLICT, "MINUTES_002", "다른 사용자가 먼저 수정했습니다. 새로고침 후 다시 시도해주세요."),
    MINUTES_003(HttpStatus.CONFLICT, "MINUTES_003", "이미 회의록이 생성된 회의입니다."),
    MINUTES_004(HttpStatus.CONFLICT, "MINUTES_004", "대화 기록이 없어 회의록을 생성할 수 없습니다."),
    MINUTES_005(HttpStatus.CONFLICT, "MINUTES_005", "삭제된 회의록이 있습니다. 복구해서 사용해주세요."),

    REVISION_001(HttpStatus.CONFLICT, "REVISION_001", "이 회의에 이미 진행 중인 갱신 잡이 있습니다."),
    REVISION_002(HttpStatus.CONFLICT, "REVISION_002", "완료되지 않았거나 이미 처리된 제안입니다."),
    REVISION_003(HttpStatus.CONFLICT, "REVISION_003", "문서가 그 사이 변경되어 적용할 수 없습니다."),
    REVISION_004(HttpStatus.NOT_FOUND, "REVISION_004", "제안을 찾을 수 없습니다."),

    // STOMP 경로에서는 이 코드들이 JSON 으로 나가지 않는다 — 프레임 거부로만 나타난다.
    CHAT_001(HttpStatus.NOT_FOUND, "CHAT_001", "채팅방을 찾을 수 없습니다."),
    CHAT_002(HttpStatus.FORBIDDEN, "CHAT_002", "해당 채팅방의 멤버가 아닙니다."),

    AI_001(HttpStatus.SERVICE_UNAVAILABLE, "AI_001", "답변을 생성하지 못했습니다. 잠시 후 다시 시도해주세요."),
    AI_002(HttpStatus.GATEWAY_TIMEOUT, "AI_002", "답을 찾는 데 너무 오래 걸렸습니다. 질문을 더 구체적으로 해주세요."),
    AI_003(HttpStatus.FORBIDDEN, "AI_003", "해당 프로젝트의 멤버가 아닙니다."),
    AI_004(HttpStatus.TOO_MANY_REQUESTS, "AI_004", "AI 요청이 너무 잦습니다. 잠시 후 다시 시도해주세요."),

    FILE_001(HttpStatus.INTERNAL_SERVER_ERROR, "FILE_001", "파일 저장소에 접근하지 못했습니다."),

    GRAPH_001(HttpStatus.FORBIDDEN, "GRAPH_001", "해당 프로젝트의 멤버가 아닙니다."),

    TIMELINE_001(HttpStatus.FORBIDDEN, "TIMELINE_001", "해당 프로젝트의 멤버가 아닙니다."),
    TIMELINE_002(HttpStatus.BAD_REQUEST, "TIMELINE_002", "그 주에는 회의록이 없어 연혁을 만들 수 없습니다."),
    TIMELINE_003(HttpStatus.CONFLICT, "TIMELINE_003", "그 주의 타임라인이 방금 다른 요청으로 만들어졌습니다."),
    TIMELINE_004(HttpStatus.BAD_REQUEST, "TIMELINE_004", "구간은 그 주 월요일 날짜로 지정해야 합니다."),
    TIMELINE_005(HttpStatus.CONFLICT, "TIMELINE_005", "그 주는 이미 다시 만드는 중입니다."),
    TIMELINE_006(HttpStatus.NOT_FOUND, "TIMELINE_006", "해당 재생성 작업을 찾을 수 없습니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;

    ErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }
}
