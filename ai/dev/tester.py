from fastapi import APIRouter
from fastapi.responses import HTMLResponse

router = APIRouter()


@router.get("/", response_class=HTMLResponse, include_in_schema=False)
def root():
    return """
    <!DOCTYPE html>
    <html>
    <head>
        <title>SecomiAI Web Tester</title>
        <meta charset="utf-8">
        <style>
            body { font-family: sans-serif; max-width: 600px; margin: 40px auto; padding: 20px; }
            a.card { display: block; padding: 15px 20px; margin-bottom: 12px; background: #f4f4f9; border-radius: 8px; text-decoration: none; color: #333; border: 1px solid #ddd; }
            a.card:hover { background: #e9e9f5; }
            h2 { margin-bottom: 4px; }
        </style>
    </head>
    <body>
        <h2>SecomiAI 테스트 허브</h2>
        <p>아래에서 원하는 테스트 페이지로 이동하세요.</p>

        <a class="card" href="/ai/chat/completions">➡️ RAG 챗봇 테스트 (단건 Q&A)</a>
        <a class="card" href="/ai/test-all">🧪 회의 비서 API 종합 테스트</a>
        <a class="card" href="/docs" target="_blank">🔗 Swagger 문서 열기</a>
    </body>
    </html>
    """


@router.get("/ai/chat/completions", response_class=HTMLResponse, include_in_schema=False)
def get_test_page():
    return """
    <!DOCTYPE html>
    <html>
    <head>
        <title>SecomiAI RAG Tester</title>
        <meta charset="utf-8">
        <style>
            body { font-family: sans-serif; max-width: 600px; margin: 40px auto; padding: 20px; }
            textarea { width: 100%; height: 80px; padding: 10px; margin-bottom: 10px; font-size: 14px; border-radius: 4px; border: 1px solid #ccc; box-sizing: border-box; }
            label { font-weight: bold; font-size: 14px; display: block; margin-bottom: 5px; }
            button { padding: 10px 20px; font-size: 16px; cursor: pointer; background-color: #007bff; color: white; border: none; border-radius: 4px; }
            button:hover { background-color: #0056b3; }
            #result { margin-top: 20px; padding: 15px; background: #f4f4f9; border-radius: 8px; white-space: pre-wrap; min-height: 50px; line-height: 1.5; }
        </style>
    </head>
    <body>
        <h2>SecomiAI 모델 테스트 (RAG)</h2>
        <p>참조 문서(Context)와 질문(Prompt)을 입력하고 결과를 확인해보세요.</p>
        
        <label for="memberId">Member ID (인증된 요청자):</label>
        <input id="memberId" type="number" value="1" style="width:100%; padding:10px; margin-bottom:10px; box-sizing:border-box;">

        <label for="projectId">Project ID (현재 프로젝트):</label>
        <input id="projectId" type="number" value="1" style="width:100%; padding:10px; margin-bottom:10px; box-sizing:border-box;">

        <label for="context">Context (참조 문서, 선택사항):</label>
        <textarea id="context" placeholder="문서 내용이나 이전 대화를 입력하세요..."></textarea>

        <label for="prompt">User Prompt (질문):</label>
        <textarea id="prompt" placeholder="어떻게 수정해야 할지 질문을 입력하세요..."></textarea>

        <br>
        <button id="sendBtn">전송</button>
        <div id="result">결과가 여기에 표시됩니다.</div>
        
        <p style="margin-top: 30px; font-size: 0.9em;">
            <a href="/docs" target="_blank">🔗 Swagger 문서 열기</a>
        </p>
        
        <script>
            document.getElementById("sendBtn").addEventListener("click", async function() {
                const userPrompt = document.getElementById("prompt").value;
                const contextVal = document.getElementById("context").value;
                const resultDiv = document.getElementById("result");
                
                if (!userPrompt || userPrompt.trim() === "") {
                    alert("⚠️ 질문을 입력해주세요!");
                    return;
                }
                
                resultDiv.innerText = "답변 생성 중... 잠시만 기다려주세요 ⏳";
                
                try {
                    const response = await fetch("/ai/chat/completions", {
                        method: "POST",
                        headers: { "Content-Type": "application/json" },
                        body: JSON.stringify({
                            userPrompt: userPrompt,
                            memberId: parseInt(document.getElementById("memberId").value, 10),
                            projectId: parseInt(document.getElementById("projectId").value, 10),
                            context: contextVal,
                            outputFormat: "chat",
                            currentUrl: window.location.pathname
                        })
                    });
                    
                    if (!response.ok) {
                        resultDiv.innerText = "❌ 서버 에러 발생: " + response.statusText;
                        return;
                    }
                    
                    const data = await response.json();
                    resultDiv.innerText = data.summary;
                    
                } catch (e) {
                    resultDiv.innerText = "❌ 네트워크 에러 발생: " + e.toString();
                }
            });
        </script>
    </body>
    </html>
    """


@router.get("/ai/test-all", response_class=HTMLResponse, include_in_schema=False)
def get_all_test_page():
    return """
    <!DOCTYPE html>
    <html>
    <head>
        <title>SecomiAI Meeting API Tester</title>
        <meta charset="utf-8">
        <style>
            body { font-family: sans-serif; max-width: 800px; margin: 40px auto; padding: 20px; }
            select, textarea { width: 100%; padding: 10px; margin-bottom: 15px; font-size: 14px; border-radius: 4px; border: 1px solid #ccc; box-sizing: border-box; }
            label { font-weight: bold; font-size: 14px; display: block; margin-bottom: 5px; }
            button { padding: 10px 20px; font-size: 16px; cursor: pointer; background-color: #28a745; color: white; border: none; border-radius: 4px; }
            button:hover { background-color: #218838; }
            #result { margin-top: 20px; padding: 15px; background: #2b2b2b; color: #a9b7c6; border-radius: 8px; white-space: pre-wrap; min-height: 100px; font-family: monospace; line-height: 1.5; }
        </style>
    </head>
    <body>
        <h2>회의 비서 API 종합 테스트 페이지</h2>
        <p>백엔드에서 쏴줄 JSON 데이터를 직접 넣어서 AI 결과를 테스트해 보세요.</p>
        
        <label>테스트할 API 엔드포인트 선택:</label>
        <div class="header-buttons">
            <button class="nav-btn" onclick="setEndpoint('/ai/documents/generate')">1. 서류 생성</button>
            <button class="nav-btn" onclick="setEndpoint('/ai/meetings/section-summary')">2. 식순 요약</button>
            <button class="nav-btn" onclick="setEndpoint('/ai/meetings/final-summary')">3. 최종 회의록</button>
            <button class="nav-btn" onclick="setEndpoint('/ai/meetings/session-summary')">4. 세션 요약(RAG)</button>
            <button class="nav-btn" onclick="setEndpoint('/ai/chat/completions')">5. 실시간 Q&A</button>
        </div>
        <select id="endpoint" onchange="updateTemplate()" style="display: none;">
            <option value="/ai/documents/generate">1. 서류 생성</option>
            <option value="/ai/meetings/section-summary">2. 식순 요약</option>
            <option value="/ai/meetings/final-summary">3. 최종 회의록</option>
            <option value="/ai/meetings/session-summary">4. 세션 요약(RAG)</option>
            <option value="/ai/chat/completions">5. 실시간 Q&A</option>
        </select>
        
        <label>Request Body (JSON 입력):</label>
        <textarea id="jsonInput" style="height: 300px; font-family: monospace;"></textarea>
        
        <button id="sendBtn">API 호출하기</button>
        <div id="result">응답 결과가 여기에 표시됩니다.</div>
        
        <script>
            const templates = {
                "/ai/documents/generate": JSON.stringify({
                    "projectName": "세컴 회의 비서",
                    "projectDescription": "회의 음성을 STT로 받아 회의록을 자동 생성하는 협업 툴",
                    "projectType": "웹 서비스",
                    "teamSize": 6,
                    "title": "사전 회의록",
                    "description": "첫 회의 준비 가이드",
                    "siblingTitles": ["프로젝트 기획서", "요구사항 명세서"]
                }, null, 2),
                
                "/ai/meetings/section-summary": JSON.stringify({
                    "sectionTitle": "API 연동 규격 논의",
                    "transcripts": [
                        {"speaker": "김철수", "content": "유저 데이터는 구글 로그인으로 하죠.", "spokenAt": "10:05:00"},
                        {"speaker": "이영희", "content": "네 좋습니다.", "spokenAt": "10:06:00"}
                    ]
                }, null, 2),
                
                "/ai/meetings/final-summary": JSON.stringify({
                    "meetingTitle": "API 연동 규격 확정 회의",
                    "purpose": "RAG 및 요약 API 규격 합의",
                    "decisionGoal": "JSON 구조 및 엔드포인트 확정",
                    "sectionSummaries": [
                        {
                            "title": "오프닝 및 안건 소개",
                            "summary": "회의 참석자 확인 및 오늘 의결할 API 연동 관련 목표 공유함."
                        }
                    ],
                    "transcripts": [
                        {
                            "speaker": "김철수",
                            "content": "유저 데이터는 구글 로그인으로만 처리하는 것이 어떨까요?",
                            "spokenAt": "10:05:00"
                        },
                        {
                            "speaker": "이영희",
                            "content": "네, 그게 보안상 안전할 것 같네요.",
                            "spokenAt": "10:06:00"
                        }
                    ],
                    "referenceDocuments": [
                        "기존 기획안: 유저 데이터 수집을 위해 소셜 로그인 기능을 추가해야 합니다."
                    ]
                }, null, 2),
                
                "/ai/meetings/session-summary": JSON.stringify({
                    "memberId": 1,
                    "projectId": 1,
                    "meetingTitle": "1차 기획 회의",
                    "sessionTitle": "MVP 기능 후보 논의",
                    "transcripts": [
                        {"speaker": "김철수", "content": "STT는 실시간 스트리밍으로 갑시다.", "spokenAt": "10:05:00"},
                        {"speaker": "이영희", "content": "요약은 식순 끝날 때마다 뽑는 게 좋겠어요.", "spokenAt": "10:07:00"}
                    ],
                    "preMeetingMinutes": "# 사전 회의록\\n## 회의 목적\\nMVP 범위 확정"
                }, null, 2),
                
                "/ai/chat/completions": JSON.stringify({
                    "userPrompt": "방금 철수님이 말한 '구글 로그인'의 장점이 뭐야?",
                    "memberId": 1,
                    "projectId": 1,
                    "context": "김철수: 유저 데이터는 구글 로그인으로 하죠.",
                    "outputFormat": "chat"
                }, null, 2)
            };

            function setEndpoint(val) {
                document.getElementById("endpoint").value = val;
                updateTemplate();
            }

            function updateTemplate() {
                const endpoint = document.getElementById("endpoint").value;
                document.getElementById("jsonInput").value = templates[endpoint];
            }
            
            // 초기 템플릿 세팅
            updateTemplate();

            document.getElementById("sendBtn").addEventListener("click", async function() {
                const endpoint = document.getElementById("endpoint").value;
                const jsonText = document.getElementById("jsonInput").value;
                const resultDiv = document.getElementById("result");
                
                let reqBody;
                try {
                    reqBody = JSON.parse(jsonText);
                } catch(e) {
                    alert("JSON 형식이 잘못되었습니다. 콤마(,)나 따옴표를 확인해주세요!");
                    return;
                }
                
                resultDiv.innerText = "답변 생성 중... 잠시만 기다려주세요 ⏳";
                
                try {
                    const response = await fetch(endpoint, {
                        method: "POST",
                        headers: { "Content-Type": "application/json" },
                        body: JSON.stringify(reqBody)
                    });
                    
                    const data = await response.json();
                    resultDiv.innerText = JSON.stringify(data, null, 2);
                    
                } catch (e) {
                    resultDiv.innerText = "❌ 에러 발생: " + e.toString();
                }
            });
        </script>
    </body>
    </html>
    """
