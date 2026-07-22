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
            textarea { width: 100%; height: 100px; padding: 10px; margin-bottom: 10px; font-size: 16px; border-radius: 4px; border: 1px solid #ccc; }
            button { padding: 10px 20px; font-size: 16px; cursor: pointer; background-color: #007bff; color: white; border: none; border-radius: 4px; }
            button:hover { background-color: #0056b3; }
            #result { margin-top: 20px; padding: 15px; background: #f4f4f9; border-radius: 8px; white-space: pre-wrap; min-height: 50px; line-height: 1.5; }
        </style>
    </head>
    <body>
        <h2>SecomiAI 모델 테스트</h2>
        <p>모델에 전달할 프롬프트를 입력하고 결과를 확인해보세요.</p>
        <textarea id="prompt" placeholder="질문이나 텍스트를 입력하세요..."></textarea>
        <br>
        <button id="sendBtn">전송</button>
        <div id="result">결과가 여기에 표시됩니다.</div>
        
        <p style="margin-top: 30px; font-size: 0.9em;">
            <a href="/docs" target="_blank">🔗 docs 열기</a>
        </p>
        
        <script>
            document.getElementById("sendBtn").addEventListener("click", async function() {
                const userPrompt = document.getElementById("prompt").value;
                const resultDiv = document.getElementById("result");
                
                if (!userPrompt || userPrompt.trim() === "") {
                    alert("⚠️ 챗봇에게 보낼 질문을 입력해주세요!");
                    return;
                }
                
                resultDiv.innerText = "답변 생성 중... 잠시만 기다려주세요 ⏳\\n\\n";
                let fullText = "";
                
                try {
                    const response = await fetch("/generate", {
                        method: "POST",
                        headers: { "Content-Type": "application/json" },
                        body: JSON.stringify({ prompt: userPrompt, max_tokens: 300 })
                    });
                    
                    if (!response.ok) {
                        resultDiv.innerText = "❌ 서버 에러 발생: " + response.statusText;
                        return;
                    }
                    
                    const reader = response.body.getReader();
                    const decoder = new TextDecoder("utf-8");
                    resultDiv.innerText = ""; 
                    
                    while (true) {
                        const { done, value } = await reader.read();
                        if (done) break;
                        
                        fullText += decoder.decode(value, { stream: true });
                        resultDiv.innerText = fullText;
                    }
                } catch (e) {
                    resultDiv.innerText = "❌ 네트워크 에러 발생: " + e.toString();
                }
            });
        </script>
    </body>
    </html>
    """
