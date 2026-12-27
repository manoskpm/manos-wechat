import types

from app import config as C
from app import cost
from app.translator import _kind, build_request, build_title_request


def _usage(i=0, o=0, r=0, w=0):
    return types.SimpleNamespace(input_tokens=i, output_tokens=o, cache_read_input_tokens=r,
                                 cache_creation_input_tokens=w)


def test_cost_adds_up_by_kind(tmp_path, monkeypatch):
    monkeypatch.setattr(C, "data_dir", lambda: tmp_path)
    assert "아직" in cost.report()
    cost.record("out", "claude-sonnet-5-5", _usage(1000, 500, 2000, 0))
    cost.record("out", "claude-sonnet-5-5", _usage(1000, 500, 2000, 0))
    cost.record("in", "some-new-model", _usage(10, 10))
    k = cost.load()["kinds"]
    assert k["out"]["n"] == 2 and abs(k["out"]["usd"] - 0.0144) < 1e-9
    text = cost.report()
    assert "답장 후보 만들기: 2건, 1건 약 10.08원" in text
    assert "빠졌어요" in text


def test_kind_is_read_from_request():
    for direction in ("in", "intent", "summary", "out"):
        req = build_request(cfg={}, user_instructions="", vendor="", history=[], direction=direction, text="你好")
        assert _kind(req) == direction
    assert _kind(build_title_request({}, b"x")) == "title"


def test_fast_reply_setting():
    args = dict(user_instructions="", vendor="", history=[], direction="out", text="안녕하세요")
    assert build_request(cfg={}, **args)["model"] == "claude-sonnet-5-5"
    req = build_request(cfg={"fast_outgoing": True}, **args)
    assert req["model"] == "claude-haiku-5-5" and _kind(req) == "out"
