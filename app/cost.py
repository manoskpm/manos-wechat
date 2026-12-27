"""AI 사용 비용 재기: 요청마다 AI가 알려 주는 사용량(토큰)으로 비용을 계산해 종류별로 쌓음.
대화 내용은 저장하지 않고 횟수·토큰·금액만 이 컴퓨터에 저장함."""
from __future__ import annotations

import json
import threading
import time

from . import config as C

# 100만 토큰당 달러: (입력, 출력, 저장해 둔 입력 다시 읽기, 저장해 두기) - 2026-12 요금
PRICES = {
    "claude-haiku-5-5": (0.10, 0.50, 0.01, 0.125),
    "claude-sonnet-5-5": (2.00, 10.00, 0.10, 2.50),
}
KINDS = {"in": "받은 글 번역", "out": "답장 후보 만들기", "out_fast": "답장 후보 (빠른 AI)", "intent": "속뜻 풀이", "summary": "대화 정리",
         "title": "대화방 이름 읽기"}
WON_PER_USD = 1400   # 원화 표시는 가정 환율

_lock = threading.Lock()


def path():
    return C.data_dir() / "cost.json"


def load() -> dict:
    try:
        d = json.loads(path().read_text(encoding="utf-8"))
        if isinstance(d, dict) and isinstance(d.get("kinds"), dict):
            return d
    except (OSError, ValueError):
        pass
    return {"since": time.strftime("%Y-%m-%d"), "kinds": {}}


def _num(usage, name: str) -> int:
    v = getattr(usage, name, 0)
    return v if isinstance(v, int) else 0


def record(kind: str, model: str, usage) -> None:
    """요청 1건의 사용량을 더함. 비용 기록이 실패해도 번역은 그대로 되어야 함."""
    if usage is None:
        return
    tokens = [_num(usage, n) for n in ("input_tokens", "output_tokens",
                                       "cache_read_input_tokens", "cache_creation_input_tokens")]
    price = next((p for name, p in PRICES.items() if str(model).startswith(name)), None)
    with _lock:
        d = load()
        k = d["kinds"].setdefault(kind, {"n": 0, "usd": 0.0, "in": 0, "out": 0, "unpriced": 0})
        k["n"] += 1
        k["in"] += tokens[0] + tokens[2] + tokens[3]
        k["out"] += tokens[1]
        if price:
            k["usd"] += sum(t * p for t, p in zip(tokens, price)) / 1_000_000
        else:
            k["unpriced"] += 1
        try:
            path().write_text(json.dumps(d, ensure_ascii=False), encoding="utf-8")
        except OSError:
            pass


def report() -> str:
    """⚙ 설정 → AI 비용 보기에 보여 줄 글."""
    d = load()
    if not d["kinds"]:
        return "아직 잰 기록이 없어요.\n번역을 몇 번 쓰면 여기에 1건당 비용이 나와요."
    lines, total, unpriced = [f"{d['since']}부터 잰 결과", ""], 0.0, 0
    for kind, name in KINDS.items():
        k = d["kinds"].get(kind)
        if not k:
            continue
        priced = k["n"] - k.get("unpriced", 0)
        unpriced += k.get("unpriced", 0)
        total += k["usd"]
        each = f"1건 약 {k['usd'] / priced * WON_PER_USD:.2f}원" if priced else "1건 비용 모름"
        lines.append(f"• {name}: {k['n']}건, {each}, 합계 약 {k['usd'] * WON_PER_USD:,.0f}원")
    lines += ["", f"전체 합계: 약 {total * WON_PER_USD:,.0f}원 (${total:.4f})",
              f"원화는 1달러 {WON_PER_USD:,}원으로 가정했어요. 실제 청구액은 Claude 사용 내역에서 확인해 주세요."]
    if unpriced:
        lines.append(f"요금을 모르는 AI 모델로 한 {unpriced}건은 금액에서 빠졌어요.")
    return "\n".join(lines)
