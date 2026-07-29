package com.ssafy.secome.folder.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;
import java.util.UUID;

// 해당 프로젝트에 그 폴더가 없을 때. 다른 프로젝트의 폴더도 여기로 떨어진다
public class FolderNotFoundException extends BusinessException {

    public FolderNotFoundException(UUID id) {
        super(ErrorCode.FOLDER_001, "폴더 " + id + " 를 찾을 수 없습니다.");
    }
}
