"""
RAG 관련도 컷라인(RAG_MAX_DISTANCE / RAG_RELATIVE_WINDOW)을 정하기 위한 측정 도구.

질문을 주면 그 프로젝트의 조각들을 거리 순으로 찍어준다. 관련 있는 조각과 무관한 조각의
거리가 어디서 갈리는지 눈으로 보고 숫자를 정하면 된다.

**컷라인 값은 실데이터로만 정할 수 있다.** 문서 몇 개로 잰 숫자는 그 몇 개에만 맞는다.
실제 회의록이 쌓인 뒤 대표 질문 10개쯤으로 돌려보고 core/config.py 의 두 상수를 고칠 것.

실행:
    cd ai
    python dev/rag_distances.py <projectId> <memberId> "질문1" "질문2" ...

    # 컨테이너 DB 를 볼 때
    DB_HOST=127.0.0.1 DB_PORT=55432 python dev/rag_distances.py 7 1 "로그인 정책?"

보는 법:
    1등 거리와 그 아래 조각들의 거리 차를 본다.
    - 관련 조각들이 1등 +0.05 안에 몰려 있고 무관한 것이 그보다 멀면 → 그 값이 상대 창
    - 어떤 질문에서도 관련 있는 조각이 넘지 않는 거리 → 그 위가 절대 바닥
"""
import asyncio
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from core import database  # noqa: E402
from core.config import RAG_MAX_DISTANCE, RAG_RELATIVE_WINDOW, RAG_TOP_K  # noqa: E402
from rag import embedding, queries  # noqa: E402

# 측정에는 컷라인을 풀고 넉넉히 뽑는다. 잘린 뒤를 봐야 컷라인을 정할 수 있다.
PROBE_TOP_K = 15
NO_LIMIT = 2.0


async def probe(project_id: int, member_id: int, questions: list[str]):
    async with database.get_db_connection() as conn:
        if not await queries.is_project_member(conn, member_id, project_id):
            print(f"member {member_id} 는 project {project_id} 멤버가 아닙니다.")
            return

        total = await conn.fetchval(
            "SELECT (SELECT count(*) FROM document_chunks WHERE project_id = $1)"
            " + (SELECT count(*) FROM minutes_chunks WHERE project_id = $1)", project_id
        )
        print(f"프로젝트 {project_id} 조각 {total}개 | 현재 설정: "
              f"top_k={RAG_TOP_K} 절대={RAG_MAX_DISTANCE} 상대창={RAG_RELATIVE_WINDOW}")
        if total and total <= PROBE_TOP_K:
            print("⚠️  조각이 적어 검색이 사실상 전부를 돌려줍니다. 이 상태의 숫자는 믿을 수 없습니다.")

        for q in questions:
            vec = await embedding.embed_text(q)
            rows = await queries.vector_search_chunks(
                conn, project_id, embedding.to_pgvector(vec), PROBE_TOP_K, NO_LIMIT
            )
            print(f"\n{'=' * 72}\nQ: {q}")
            if not rows:
                print("   (조각 없음)")
                continue
            best = rows[0]["distance"]
            for i, r in enumerate(rows, 1):
                gap = r["distance"] - best
                # 현재 설정으로 살아남는지 표시
                alive = r["distance"] <= RAG_MAX_DISTANCE and gap <= RAG_RELATIVE_WINDOW
                mark = "  " if i > RAG_TOP_K else ("O " if alive else "X ")
                head = f"{r['title']} > {r['heading']}" if r["heading"] else r["title"]
                print(f"   {mark}{i:2}. 거리 {r['distance']:.4f}  (1등+{gap:.4f})  {head}")
            print(f"   {'-' * 60}\n   1등 {best:.4f} | 상위 {min(RAG_TOP_K, len(rows))}개가 실제 후보")


async def main():
    if len(sys.argv) < 4:
        print(__doc__)
        sys.exit(1)
    project_id, member_id = int(sys.argv[1]), int(sys.argv[2])
    await database.init_db_pool()
    try:
        await probe(project_id, member_id, sys.argv[3:])
    finally:
        await database.close_db_pool()


asyncio.run(main())
