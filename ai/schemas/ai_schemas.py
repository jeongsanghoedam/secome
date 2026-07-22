from pydantic import BaseModel
from typing import Optional

class ChatRequest(BaseModel):
    prompt: str
    max_tokens: int = 4096

class SummaryRequest(BaseModel):
    stt_transcript: str
    previous_minutes: Optional[str] = ""
