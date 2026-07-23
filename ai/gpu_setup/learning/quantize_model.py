import os
import sys
import json
import urllib.request
import zipfile
import subprocess
from pathlib import Path

# 경로 설정
base_dir = Path(__file__).parent
model_dir = base_dir / "model"
quan_dir = base_dir / "quan"
llama_cpp_dir = base_dir / "llama.cpp"
llama_quantize_exe = base_dir / "llama-quantize.exe"

unquantized_gguf = quan_dir / "unquantized.gguf"
quantized_gguf = quan_dir / "qwen2.5-7b-q5_k_m.gguf"


def run_cmd(cmd, cwd=None):
    print(f"\n▶ 실행 중: {' '.join(cmd)}")
    result = subprocess.run(cmd, cwd=cwd)
    if result.returncode != 0:
        print(f"❌ 명령어 실행 실패: {' '.join(cmd)}")
        sys.exit(1)


def ensure_llama_cpp():
    if not llama_cpp_dir.exists():
        print("\n📥 llama.cpp 저장소를 클론합니다...")
        run_cmd(
            ["git", "clone", "https://github.com/ggerganov/llama.cpp.git"],
            cwd=str(base_dir),
        )
    else:
        print("\n llama.cpp 저장소가 이미 존재합니다.")


def download_llama_quantize():
    if llama_quantize_exe.exists():
        print("\n llama-quantize.exe가 이미 존재합니다.")
        return

    print("\n Windows용 llama-quantize.exe를 다운로드합니다...")
    # GitHub API로 최신 릴리즈 정보 가져오기
    req = urllib.request.Request(
        "https://api.github.com/repos/ggerganov/llama.cpp/releases/latest",
        headers={"User-Agent": "Mozilla/5.0"},
    )
    with urllib.request.urlopen(req) as response:
        release_data = json.loads(response.read().decode())

    # 윈도우용 바이너리 찾기 (보통 llama-xxxx-bin-win-XXXX-x64.zip 형식)
    download_url = None

    # 가벼운 base 바이너리나 openblas 바이너리를 우선적으로 찾음
    for asset in release_data.get("assets", []):
        name = asset["name"]
        if (
            name.startswith("llama-")
            and "bin-win" in name
            and "x64" in name
            and "openblas" not in name
            and "vulkan" not in name
        ):
            download_url = asset["browser_download_url"]
            break

    if not download_url:
        for asset in release_data.get("assets", []):
            if (
                asset["name"].startswith("llama-")
                and "bin-win" in asset["name"]
                and "x64" in asset["name"]
            ):
                download_url = asset["browser_download_url"]
                break

    if not download_url:
        print(" Windows용 컴파일된 바이너리를 릴리즈에서 찾을 수 없습니다.")
        sys.exit(1)

    zip_path = base_dir / "llama_bin.zip"
    print(f"다운로드 URL: {download_url}")
    urllib.request.urlretrieve(download_url, zip_path)

    print(" 압축 해제 중...")
    with zipfile.ZipFile(zip_path, "r") as zip_ref:
        for member in zip_ref.namelist():
            # 필요한 실행파일과 DLL 파일들만 추출
            if member.endswith("llama-quantize.exe") or member.endswith(".dll"):
                filename = os.path.basename(member)
                if not filename:
                    continue
                source = zip_ref.open(member)
                target = open(base_dir / filename, "wb")
                with source, target:
                    import shutil

                    shutil.copyfileobj(source, target)

    os.remove(zip_path)
    print("✅ llama-quantize.exe 다운로드 및 추출 완료.")


def main():
    if not model_dir.exists():
        print(f" 오류: 양자화할 모델 폴더 '{model_dir}'가 없습니다.")
        sys.exit(1)

    quan_dir.mkdir(parents=True, exist_ok=True)

    # 1. 의존성 도구 준비
    ensure_llama_cpp()
    download_llama_quantize()

    # 2. HuggingFace(Safetensors) ➔ GGUF(F16/F32) 1차 변환
    print(" 1단계: HuggingFace 모델을 GGUF(원본 가중치) 포맷으로 변환합니다...")
    convert_script = llama_cpp_dir / "convert_hf_to_gguf.py"
    run_cmd(
        [
            sys.executable,
            str(convert_script),
            str(model_dir),
            "--outfile",
            str(unquantized_gguf),
        ]
    )

    # 3. GGUF ➔ Q5_K_M 2차 양자화
    print(" 2단계: GGUF 모델을 Q5_K_M으로 양자화합니다...")
    run_cmd(
        [str(llama_quantize_exe), str(unquantized_gguf), str(quantized_gguf), "Q5_K_M"]
    )

    # 4. 임시 파일 삭제
    if unquantized_gguf.exists():
        os.remove(unquantized_gguf)
        print(" 임시 비양자화 파일(unquantized.gguf) 삭제 완료.")

    print(f" 모든 과정이 완료되었습니다!\n최종 파일: {quantized_gguf}")


if __name__ == "__main__":
    main()
