"""Downloads the speech models (not stored in git) and the speech library, and checks them."""
import hashlib, os, urllib.request
ROOT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "app")
HF = "https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/"
FILES = {
    "src/main/assets/models/sensevoice/model.int8.onnx": (HF + "model.int8.onnx", "c71f0ce00bec95b07744e116345e33d8cbbe08cef896382cf907bf4b51a2cd51"),
    "src/main/assets/models/sensevoice/tokens.txt": (HF + "tokens.txt", "f449eb28dc567533d7fa59be34e2abca8784f771850c78a47fb731a31429a1dc"),
    "src/main/assets/models/silero_vad.onnx": ("https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx",
                        "9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6"),
    "libs/sherpa-onnx-1.13.8.aar": ("https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.13.8/sherpa-onnx-1.13.8.aar",
                                    "633c24321e06b1fe79feafa03ea16cbc0f8a286641e2da3559bac91bdb13bd96"),
}


def good(path, want):
    if not os.path.isfile(path):
        return False
    with open(path, "rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest() == want


for name, (url, want) in FILES.items():
    path = os.path.join(ROOT, name)
    if not good(path, want):
        print("downloading", name)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        urllib.request.urlretrieve(url, path)
        if not good(path, want):
            raise SystemExit(f"{name}: wrong checksum")
    print("ok", name)
