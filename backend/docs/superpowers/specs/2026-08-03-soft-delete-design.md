# 문서·폴더 soft delete 설계

- 날짜: 2026-08-03
- 브랜치: `feat/soft-delete-332`
- 관련 ADR: [0012](../../adr/0012-folder-entity-over-document-self-reference.md) (폴더 엔티티로 계층 표현)

## 목표

문서와 폴더 삭제를 **되돌릴 수 있는 삭제**로 바꾼다. 사용자 눈에는 지금과 똑같이 동작하되,
행이 DB 에 남아 사고가 나도 복구할 수 있다. 함께 문서 삭제 권한을 프로젝트 멤버 전체로 넓힌다.

**이번 범위가 아닌 것** — 휴지통 목록 API, 복구 API, 영구 삭제(purge), 프론트 화면.
백엔드 안에서 닫는다.

## 결정

### 1. 하위 처리 — 지울 때 전부 표시한다

폴더를 지우면 하위 폴더·문서 **전부에 `deleted_at` 을 찍는다.** 조상을 거슬러 판단하는 방식은
조회 여섯 곳이 모두 복잡해져 버렸다.

단, **이미 지워진 행은 시각을 덮어쓰지 않는다.**

```sql
UPDATE folders SET deleted_at = :now
WHERE id IN (:자신과 자손) AND deleted_at IS NULL
```

`AND deleted_at IS NULL` 한 줄이 나중의 정확한 복구를 가능하게 한다. 한 트랜잭션에서 찍은 시각은
모두 같으므로 **`deleted_at` 값 자체가 묶음 키**가 된다. 월요일에 지운 하위 폴더는 화요일에
상위를 지워도 월요일 시각을 유지하고, 상위를 복구할 때 되살아나지 않는다.

컬럼을 더 두는 방식(`deleted_root`)도 검토했으나, 복구를 이번에 만들지 않으므로 지금 값을
치를 이유가 없다. 필요해지면 그때 컬럼을 더한다.

### 2. 하위 순회 — 메모리에서

프로젝트 폴더를 한 번에 읽어 자손 id 를 메모리에서 모은다. 쿼리는 넷이다 — 권한 확인, 폴더 목록 읽기,
폴더 일괄 표시, 문서 일괄 표시.

재귀 CTE 는 쿼리를 하나 아끼지만 네이티브 쿼리라 H2 테스트에서 위험하고, 팀에 전례가 없다.
메모리 순회는 `validateNoCycle`·`searchFolders`·`pathOf` 가 **이미 쓰는 패턴**이라 읽는 사람이
새로 배울 것이 없다. 프로젝트당 폴더는 수십 개 규모다.

**어디서 하는가 — `document/application/FolderDeletionService`.**

처음에는 `FolderService.deleteFolder` 안에서 하려 했으나, 하위 문서를 표시하려면 folder 가
`DocumentRepository` 를 알아야 해서 `folder → document` 의존이 생긴다. 이미
`document → folder`(`FolderReader`·`FolderNode`·`FolderPathSegment`, 5곳)가 있으므로 **순환**이다
(AGENTS.md 규칙 3). 구현 중 발견해 설계를 고쳤다.

조율하는 자리를 document 쪽에 두면 기존 방향이 유지된다. 폴더·문서를 함께 보는 일을 document 가
맡는 것은 `ProjectTreeService` 가 이미 쓰는 방식이다.

```
document/application/FolderDeletionService     자손 수집 + 폴더·문서 표시
document/presentation/FolderDeleteController   DELETE /folders/{folderId}
        ↓ 한 방향
folder/application/FolderReader
    projectIdOfDeletable(folderId, memberId)   폴더 존재·권한 판단은 folder 가 쥔다
    softDeleteAll(ids, deletedAt)
```

컨트롤러도 함께 옮긴다 — folder/presentation 에 남기면 같은 순환이 다시 생긴다. 패키지와 URL 이
다른 것은 `ProjectTreeController`(document 패키지, `/projects/{id}/tree`)도 마찬가지다.

### 3. 조회 필터 — 엔티티에 `@SQLRestriction`

```java
@Entity
@SQLRestriction("deleted_at IS NULL")
public class Document { ... }
```

Hibernate 6.6 이 이 엔티티로 나가는 **모든 쿼리에 조건을 자동으로 붙인다.**

걸러야 할 조회가 14곳(문서 6, 폴더 8)이고 그중 다수가 Spring Data 가 만들어주는 `findById`·
`existsByIdAndProjectId` 라 손으로 조건을 넣을 자리가 없다. 쿼리마다 명시하는 방식은 지금 14곳을
고쳐야 하고 **앞으로 추가되는 쿼리마다 기억해야 한다** — 하나만 빠뜨려도 삭제된 문서가 새어 나간다.
폴더 검색·경로 조립처럼 조회가 계속 느는 중이라 자동 적용이 안전하다.

대가는 JPA 로 삭제된 행을 읽을 수 없다는 것이다. 복구는 `UPDATE ... SET deleted_at = NULL` 이라
엔티티를 읽을 필요가 없으므로, 그때 네이티브 쿼리 하나로 해결한다.

### 4. 회의 참고 문서 보호 제거

`DOC_005`(회의 참고 문서는 삭제 불가)를 **없앤다.** 문서를 직접 지우든 폴더로 감싸 지우든 그냥
삭제된다.

이 방어는 `meeting_reference_document.document_id` 가 `documents(id)` 를 `ON DELETE` 옵션 없이
참조해 **FK 위반이 500 으로 새어 나가는 것**을 막으려고 만들었다. soft delete 는 행을 지우지 않으므로
그 근거가 사라진다.

폴더 삭제 경로에는 애초에 이 방어가 없어 **지금은 500 이 나는 상태**인데, 이 변경으로 함께 해소된다.

`ReferenceDocumentService.getDocuments` 는 `meeting_reference_document` 만 읽고 `documents` 를
조인하지 않으므로, 회의 화면에 삭제된 문서의 제목이 뜨는 일은 없다. 다만 프론트가 참고 문서 id 로
상세를 부르면 404 를 받는다 — **회의 담당자에게 공유가 필요하다.**

### 5. 권한 — 문서 삭제를 프로젝트 멤버 전체로

```
문서·폴더의 모든 조작(생성·수정·이동·이름변경·삭제) → 프로젝트 멤버 누구나
```

작성자·리더로 좁혀 둔 근거는 "되돌릴 수 없다"였고, soft delete 가 그 전제를 없앤다.
폴더 삭제는 이미 멤버 전체였으므로, 이 변경으로 **폴더로 감싸 지우면 문서 제한이 우회되던 모순**도
사라진다.

**반드시 soft delete 전환 뒤에 적용한다.** 먼저 풀면 "아무나 영구 삭제" 상태가 열린다.

### 6. 안 하는 것

| | 이유 |
| --- | --- |
| `deleted_by` 컬럼 | 휴지통 화면이 없어 보여줄 데가 없다. 필요해지면 그때 더한다 |
| 이미 삭제된 행 재삭제 처리 | 조회가 걸러 "없는 문서"가 되므로 자연히 404 다 |
| 기존 FK 의 `ON DELETE CASCADE` 제거 | 이제 안 타지만, 영구 삭제를 만들면 다시 쓸모가 있다 |

## 스키마

```sql
ALTER TABLE folders   ADD COLUMN deleted_at TIMESTAMP;
ALTER TABLE documents ADD COLUMN deleted_at TIMESTAMP;

CREATE INDEX idx_folders_project_alive   ON folders (project_id)   WHERE deleted_at IS NULL;
CREATE INDEX idx_documents_project_alive ON documents (project_id) WHERE deleted_at IS NULL;
```

모든 조회가 `deleted_at IS NULL` 로 걸리므로 **부분 인덱스**를 쓴다. 휴지통이 쌓여도 조회 속도가
떨어지지 않는다.

파일명은 `V20260803152206__add_soft_delete.sql` 이다. **머지 직전에 다른 브랜치가 더 늦은
타임스탬프를 선점했는지 확인하고, 필요하면 이름을 다시 짓는다**(`AGENTS.md` 스키마 마이그레이션 규칙).

## 삭제 흐름

```
deleteDocument(id, memberId)                          // document/application
    문서 조회                  없으면 404 DOC_001
    프로젝트 멤버 확인          아니면 403 DOC_004
    document.delete(now)       deleted_at 만 찍는다

FolderDeletionService.deleteFolder(id, memberId)      // document/application
    folderReader.projectIdOfDeletable(id, memberId)   폴더 조회 + 권한. 404 FOLDER_001 / 403 FOLDER_002
    folderReader.nodesOf(projectId)                   프로젝트 폴더 전체 → 메모리에서 자손 id 수집
    folderReader.softDeleteAll(대상, now)              UPDATE folders   ... AND deleted_at IS NULL
    documentRepository.softDeleteAllByFolderIds(대상, now)  UPDATE documents ... AND deleted_at IS NULL

쿼리 4번. 폴더·문서에 같은 시각을 찍는다 — 복구 묶음을 가르는 키다.
```

## 사라지는 코드

호출자를 전부 확인했다.

| 대상 | 유일한 호출자 |
| --- | --- |
| `DocumentService.validateAuthorOrLeader` | — |
| `Document.isAuthor` | `validateAuthorOrLeader` |
| `NotDocumentAuthorException` · `ErrorCode.DOC_002` | 위 |
| `DocumentService.validateNotReferencedByMeeting` | — |
| `DocumentReferencedByMeetingException` · `ErrorCode.DOC_005` | 위 |
| `MeetingReferenceReader` (필드·import 포함) | 위 |
| `MeetingReferenceDocumentRepository.existsByDocumentId` | `MeetingReferenceReader` |
| `FolderRepository.findByIdAndProjectId` | 없음 (선언만 있던 죽은 코드) |
| `FolderService.deleteFolder` | `FolderDeletionService` 로 이관 |
| `FolderController` 의 삭제 엔드포인트 | `FolderDeleteController` 로 이관 |

`ProjectMembershipReader.isLeader` 는 **남긴다.** 프로젝트 도메인 소유이고 다른 도메인이 쓸 수 있다.

## 테스트

`@SQLRestriction` 은 DB 계층에서 걸리므로 Mockito 서비스 테스트로는 검증되지 않는다.
`@DataJpaTest` 를 추가한다 — 기존 `FolderRepositoryTest` 와 같은 방식이다.

| 확인할 것 | 어디서 |
| --- | --- |
| 지운 폴더가 `findById`·트리 조회·`existsByIdAndProjectId` 에서 빠짐 | `FolderSoftDeleteTest` (신규 4건) |
| 재삭제해도 최초 시각이 유지됨 | `FolderSoftDeleteTest` |
| 폴더 삭제가 손자까지 수집하고 문서도 같은 집합으로 표시 | `FolderDeletionServiceTest` (신규 5건) |
| 폴더와 문서에 **같은 시각**이 찍힘 (복구 묶음 키) | `FolderDeletionServiceTest` |
| 삭제가 `delete()` 대신 `deleted_at` 을 찍음 | `DocumentServiceTest` (수정) |
| 작성자 아닌 멤버도 삭제 가능 | `DocumentServiceTest` (뒤집기) |

**H2 에서 `@SQLRestriction` 이 도는 것을 확인했다.** `FolderSoftDeleteTest` 가 `findById`·
트리 조회·`existsByIdAndProjectId` 세 경로에서 삭제된 행이 걸러지는 것을 단언한다. 세 번째 덕분에
**삭제된 폴더 아래에는 새 문서를 넣을 수 없다** — 기존 검증이 그대로 막아 준다.

## 커밋 순서

```
1. feat   deleted_at 컬럼 + @SQLRestriction
2. feat   삭제를 soft 로 전환 (폴더 하위 순회 포함)
3. feat   문서 삭제 권한을 멤버 전체로
4. chore  DOC_005·MeetingReferenceReader 등 죽은 코드 정리
```

3번이 2번 뒤인 것이 중요하다. 되돌릴 수 있게 만든 다음에 권한을 풀어야 "아무나 영구 삭제" 창이
생기지 않는다.

## 후속 작업

- 휴지통 목록·복구 API (`deleted_at` 값을 묶음 키로 사용)
- 영구 삭제 정책 (일정 기간 후 자동 정리)
- 회의 담당자와 공유: 참고 문서가 삭제되면 상세 조회가 404 를 반환한다
