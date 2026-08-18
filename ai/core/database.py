import os
import asyncio
import logging
import asyncpg
from typing import Optional
from contextlib import asynccontextmanager

from core.config import EMBEDDING_DIM

logger = logging.getLogger("database")

# 로컬(Docker-compose) 또는 환경변수를 통한 DB 설정 읽기
DB_USER = os.getenv("DB_USERNAME", "secome")
DB_PASSWORD = os.getenv("DB_PASSWORD", "secome")
DB_HOST = os.getenv("DB_HOST", "localhost")
DB_PORT = os.getenv("DB_PORT", "5432")
DB_NAME = os.getenv("DB_NAME", "secome")

DATABASE_URL = f"postgresql://{DB_USER}:{DB_PASSWORD}@{DB_HOST}:{DB_PORT}/{DB_NAME}"

_pool: Optional[asyncpg.Pool] = None
_pool_lock = asyncio.Lock()

# pgvector 확장 및 임베딩 테이블 사용 가능 여부. 스키마 준비에 실패하면 False로 두고
# RAG는 키워드 검색으로 자동 폴백한다. (권한 부족 등으로 CREATE EXTENSION이 막힌 경우 대비)
VECTOR_READY = False


async def init_db_pool():
    global _pool
    if _pool is not None:
        return
    # 동시 요청이 몰려도 풀이 중복 생성되지 않도록 락으로 보호한다.
    async with _pool_lock:
        if _pool is None:
            # 연결 실패는 삼키지 않고 그대로 전파해 기동/요청을 명확히 실패시킨다.
            _pool = await asyncpg.create_pool(DATABASE_URL)
            print(f"✅ DB Connection Pool created: {DB_HOST}:{DB_PORT}/{DB_NAME}")
            await _ensure_vector_schema(_pool)


async def _ensure_vector_schema(pool: asyncpg.Pool):
    """
    pgvector 확장과 AI 전용 조각 테이블(document_chunks)을 준비한다.

    - 백엔드(JPA)가 관리하는 documents 테이블은 건드리지 않고, AI가 소유하는 별도 테이블만 만든다.
      documents 로 향하는 FK 도 걸지 않는다 — 백엔드 스키마에 의존성을 만들지 않기 위함이다.
      문서가 삭제되면 고아 행이 잠시 남지만, 검색이 documents 와 조인하므로 결과에는 나오지 않고,
      다음 챗봇 호출의 임베딩 동기화(sync_project_embeddings)가 지운다.
    - CREATE EXTENSION은 권한이 필요할 수 있어, 실패해도 서버는 뜨고 키워드 검색으로 폴백한다.

    document_embeddings(문서 1건 = 1행) 는 document_chunks(문서 1건 = N행) 로 대체됐다.
    옮길 데이터가 없어 마이그레이션 없이 그냥 지운다 — 임베딩은 GMS 에서 자동 재생성된다.
    """
    global VECTOR_READY
    try:
        async with pool.acquire() as conn:
            await conn.execute("CREATE EXTENSION IF NOT EXISTS vector")
            await conn.execute("DROP TABLE IF EXISTS document_embeddings")
            await conn.execute(
                f"""
                CREATE TABLE IF NOT EXISTS document_chunks (
                    document_id       UUID NOT NULL,
                    chunk_index       INT NOT NULL,
                    project_id        BIGINT NOT NULL,
                    heading           TEXT NOT NULL,
                    content           TEXT NOT NULL,
                    source_updated_at TIMESTAMP NOT NULL,
                    embedding         vector({EMBEDDING_DIM}) NOT NULL,
                    embedded_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
                    PRIMARY KEY (document_id, chunk_index)
                )
                """
            )
            await conn.execute(
                "CREATE INDEX IF NOT EXISTS idx_document_chunks_project "
                "ON document_chunks (project_id)"
            )
            # 코사인 거리 기반 근사 최근접 인덱스 (pgvector 0.5+)
            await conn.execute(
                "CREATE INDEX IF NOT EXISTS idx_document_chunks_vec "
                "ON document_chunks USING hnsw (embedding vector_cosine_ops)"
            )
            # 회의록(meeting_minutes) 조각. 회의록은 documents 가 아니라 별도 테이블에
            # 저장되므로(회의당 1건, meeting_id 유일) 조각 테이블도 따로 둔다.
            # 키가 UUID 가 아니라 meeting_id(BIGINT)인 것 말고는 document_chunks 와 같다.
            await conn.execute(
                f"""
                CREATE TABLE IF NOT EXISTS minutes_chunks (
                    meeting_id        BIGINT NOT NULL,
                    chunk_index       INT NOT NULL,
                    project_id        BIGINT NOT NULL,
                    heading           TEXT NOT NULL,
                    content           TEXT NOT NULL,
                    source_updated_at TIMESTAMP NOT NULL,
                    embedding         vector({EMBEDDING_DIM}) NOT NULL,
                    embedded_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
                    PRIMARY KEY (meeting_id, chunk_index)
                )
                """
            )
            await conn.execute(
                "CREATE INDEX IF NOT EXISTS idx_minutes_chunks_project "
                "ON minutes_chunks (project_id)"
            )
            await conn.execute(
                "CREATE INDEX IF NOT EXISTS idx_minutes_chunks_vec "
                "ON minutes_chunks USING hnsw (embedding vector_cosine_ops)"
            )
        VECTOR_READY = True
        print("✅ pgvector 스키마 준비 완료 (document_chunks, minutes_chunks)")
    except Exception as e:
        VECTOR_READY = False
        logger.warning("pgvector 스키마 준비 실패 → 키워드 검색으로 폴백: %s", e)
        print(f"⚠️ pgvector 미사용(키워드 검색 폴백): {e}")


async def close_db_pool():
    global _pool
    if _pool is not None:
        await _pool.close()
        _pool = None
        print("🛑 DB Connection Pool closed.")


@asynccontextmanager
async def get_db_connection():
    """
    비동기 DB 커넥션을 반환하는 컨텍스트 매니저.
    사용법: async with get_db_connection() as conn: ...
    """
    if _pool is None:
        await init_db_pool()

    if _pool is None:
        raise Exception("DB Connection Pool is not initialized.")

    async with _pool.acquire() as connection:
        yield connection
