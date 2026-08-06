from fastapi import APIRouter

from projects import service
from projects.schemas import TimelineEntryRequest, TimelineEntryResponse

router = APIRouter(prefix="/ai/projects", tags=["Projects"])


@router.post("/timeline-entry", response_model=TimelineEntryResponse)
async def create_timeline_entry_endpoint(req: TimelineEntryRequest):
    """
    한 구간(1주)의 회의록·문서 변화로 프로젝트 연혁 항목 하나를 만든다 (gpt-5).

    과거 요약·미결·다음 구간 제안·직전 제안 채점이 한 응답에 함께 온다. DB 를 보지 않고,
    무엇이 한 구간인지는 백엔드가 정한다 (`backend/docs/spec/project-timeline.md`).

    `previousEntry` 에 직전 구간 응답을 그대로 넣어야 `resolved` 와 `forecastReview` 가 나온다.
    첫 구간이면 `null` 이고, 그때 그 둘은 빈 배열이다.

    목록에는 개수 상한이 없다. 대신 중요한 순서로 정렬돼 오므로 화면에서 앞부터 잘라 접으면 된다.
    """
    return await service.create_timeline_entry(req)
