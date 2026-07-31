package com.ssafy.secome.folder.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;
import java.util.UUID;

// 폴더를 자기 자신이나 자기 하위로 옮기려 할 때. 허용하면 트리 조립이 무한 재귀에 빠진다.
public class FolderCycleException extends BusinessException {

    public FolderCycleException(UUID id, UUID parentId) {
        super(ErrorCode.FOLDER_003, "폴더 " + id + " 를 " + parentId + " 아래로 옮기면 순환이 생깁니다.");
    }
}
