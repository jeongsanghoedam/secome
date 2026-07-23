import os
import asyncio
import asyncpg
from typing import Optional
from contextlib import asynccontextmanager

# 로컬(Docker-compose) 또는 환경변수를 통한 DB 설정 읽기
DB_USER = os.getenv("DB_USERNAME", "secome")
DB_PASSWORD = os.getenv("DB_PASSWORD", "secome")
DB_HOST = os.getenv("DB_HOST", "localhost")
DB_PORT = os.getenv("DB_PORT", "5432")
DB_NAME = os.getenv("DB_NAME", "secome")

DATABASE_URL = f"postgresql://{DB_USER}:{DB_PASSWORD}@{DB_HOST}:{DB_PORT}/{DB_NAME}"

_pool: Optional[asyncpg.Pool] = None
_pool_lock = asyncio.Lock()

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
    global _pool
    if _pool is None:
        await init_db_pool()
        
    if _pool is None:
        raise Exception("DB Connection Pool is not initialized.")
        
    async with _pool.acquire() as connection:
        yield connection
