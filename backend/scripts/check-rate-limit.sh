#!/usr/bin/env bash
# AI 호출 한도(docs/spec/ai-call-rate-limit.md) 로컬 검증.
#
# 이것은 손으로 확인할 때 쓰는 보조 도구다. 회귀를 막는 안전망은 src/test 의 테스트이고,
# 한도를 바꿀 때 믿어야 할 것도 그쪽이다. 이 스크립트는 실제 HTTP 응답과 Retry-After 헤더를
# 눈으로 봐야 할 때만 쓴다 — 테스트가 잡지 못하는 것은 배선과 헤더뿐이다.
#
# AI 서버(7777)가 없어도 된다 — 오히려 없는 게 낫다. 한도 차감이 AI 호출보다
# 먼저 일어나므로, AI 가 죽어 있어도 429 경로 전체가 드러난다. 1~10회가 503
# 인데도 11회에서 429 가 나오는 것이 "실패해도 환불 없음"의 실증이다.
#
# 사용법:  ./check-rate-limit.sh [memberId] [projectId]
set -uo pipefail

MEMBER=${1:-2}
PROJECT=${2:-1}
BASE=${BASE:-http://localhost:8080/api}    # 컨텍스트 패스 /api 를 빠뜨리면 404 다
URL="$BASE/projects/$PROJECT/assistant/questions"

# 앱은 application.yml 의 spring.config.import 로 .env 를 프로퍼티로 읽는다.
# bootRun 의 작업 디렉터리가 backend/ 이므로 ../.env 와 ./.env 를 본다.
# 워크트리에서 띄웠다면 메인 repo 의 .env 가 아니라 그 워크트리의 것이다.
BACKEND_DIR=${BACKEND_DIR:-$(git rev-parse --show-toplevel)/backend}
SECRET=$(grep -hm1 '^JWT_SECRET=' "$BACKEND_DIR/../.env" "$BACKEND_DIR/.env" 2>/dev/null \
         | cut -d= -f2- | tr -d '"'\''\r')
SECRET=${SECRET:-local-development-only-secret-key-change-me}

mint() {
  APP_JWT_SECRET="$SECRET" MEMBER_ID="$1" python3 - <<'PY'
import base64, hashlib, hmac, json, os, time
b = lambda r: base64.urlsafe_b64encode(r).rstrip(b"=")
now = int(time.time())
h = b(json.dumps({"alg": "HS256"}, separators=(",", ":")).encode())
p = b(json.dumps({"sub": os.environ["MEMBER_ID"], "typ": "access",
                  "iat": now, "exp": now + 1500}, separators=(",", ":")).encode())
si = h + b"." + p
print((si + b"." + b(hmac.new(os.environ["APP_JWT_SECRET"].encode(),
                              si, hashlib.sha256).digest())).decode())
PY
}

TOKEN=$(mint "$MEMBER")
TMP=$(mktemp)
trap 'rm -f "$TMP"' EXIT

# 한 번 쏘고 "코드 Retry-After 에러코드" 를 출력한다.
hit() {
  local hdr code ra body
  hdr=$(curl -s -D - -o "$TMP" --max-time 25 -X POST "$URL" \
        -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
        -d '{"question":"한도 검증"}')
  code=$(grep -i '^HTTP/' <<<"$hdr" | tr -d '\r' | awk '{print $2}')
  ra=$(grep -i '^retry-after' <<<"$hdr" | tr -d '\r' | awk '{print $2}')
  body=$(python3 -c "import json;print(json.load(open('$TMP')).get('code',''))" 2>/dev/null)
  printf '%s|%s|%s\n' "${code:-???}" "${ra:--}" "${body:--}"
}

echo "대상: memberId=$MEMBER projectId=$PROJECT"
# 한도는 application.yml 의 ai.rate-limit 값이다(운영 기본 10/30, dev 는 크게). 여기에 숫자를
# 적으면 설정을 바꿀 때마다 거짓이 되므로, 몇 회차에 막혔는지는 실행 결과로 보여준다.
echo "기대: 한도까지 503(AI_001) → 넘는 순간 429(AI_004) + Retry-After"
echo
printf '%4s  %-5s  %-12s  %s\n' 회차 상태 Retry-After 코드
printf '%4s  %-5s  %-12s  %s\n' ---- ----- ------------ --------
FIRST_429_AT=""
FIRST_RA=""
for i in $(seq 1 12); do
  IFS='|' read -r code ra ecode <<<"$(hit)"
  printf '%4d  %-5s  %-12s  %s\n' "$i" "$code" "$ra" "$ecode"
  if [ "$code" = "429" ] && [ -z "$FIRST_429_AT" ]; then
    FIRST_429_AT=$i
    FIRST_RA=$ra
  fi
done

echo
if [ -z "$FIRST_429_AT" ]; then
  echo "❌ 12회 안에 429 가 안 나왔다. 이 회원이 이미 창을 넘겼거나 한도 설정이 다르다."
  exit 1
fi
echo "429 최초 발생: ${FIRST_429_AT}회차, Retry-After=${FIRST_RA}초"
if [ "${FIRST_RA:-0}" -gt 60 ]; then
  echo "  → 60 초 초과: 분 한도가 아니라 시간당 30회 한도에 걸렸다."
  echo "    (이 회원으로 이미 30회를 썼다. 다른 memberId 로 다시 하거나 정시를 기다린다.)"
  exit 0
fi

echo
echo "── Retry-After 경계 확인 (절반 대기 → 아직 막힘 / 완전 대기 → 통과) ──"
python3 -c "import time,sys; time.sleep(int(sys.argv[1])/2)" "$FIRST_RA"
IFS='|' read -r code _ _ <<<"$(hit)"
printf '  절반(%d초) 경과 : %s  %s\n' "$((FIRST_RA/2))" "$code" \
  "$([ "$code" = 429 ] && echo '✅ 미리 열리지 않는다' || echo '❌ 너무 일찍 열렸다')"
python3 -c "import time,sys; time.sleep(int(sys.argv[1])/2+1)" "$FIRST_RA"
IFS='|' read -r code _ _ <<<"$(hit)"
printf '  완전(%d초) 경과 : %s  %s\n' "$((FIRST_RA+1))" "$code" \
  "$([ "$code" != 429 ] && echo '✅ 기다리면 통과한다' || echo '❌ 여전히 막힌다')"
