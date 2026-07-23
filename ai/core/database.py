import os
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

async def init_db_pool():
    global _pool
    if _pool is None:
        try:
            _pool = await asyncpg.create_pool(DATABASE_URL)
            print(f"✅ DB Connection Pool created: {DB_HOST}:{DB_PORT}/{DB_NAME}")
        except Exception as e:
            print(f"❌ Failed to connect to DB: {e}")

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
