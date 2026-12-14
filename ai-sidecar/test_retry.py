import httpx
import pytest

from retry import retry_with_backoff


def test_retry_succeeds_first_attempt():
    calls = []
    result = retry_with_backoff(lambda: 42, sleep=lambda _: calls.append("sleep"))
    assert result == 42
    assert calls == []


def test_retry_succeeds_on_third_attempt():
    sleeps = []
    attempts = {"n": 0}

    def operation():
        attempts["n"] += 1
        if attempts["n"] < 3:
            raise ConnectionError("transient")
        return "ok"

    result = retry_with_backoff(operation, sleep=lambda s: sleeps.append(s))
    assert result == "ok"
    assert attempts["n"] == 3
    assert sleeps == [1.0, 2.0]


def test_retry_exhausts_attempts():
    sleeps = []

    def operation():
        raise ConnectionError("down")

    with pytest.raises(ConnectionError):
        retry_with_backoff(operation, sleep=lambda s: sleeps.append(s))
    assert sleeps == [1.0, 2.0]


def test_retry_non_transient_error_is_immediate():
    sleeps = []

    def operation():
        raise RuntimeError("bug")

    with pytest.raises(RuntimeError):
        retry_with_backoff(operation, sleep=lambda s: sleeps.append(s))
    assert sleeps == []


def test_retry_httpx_timeout_is_transient():
    sleeps = []
    calls = {"n": 0}

    def operation():
        calls["n"] += 1
        if calls["n"] == 1:
            raise httpx.TimeoutException("slow")
        return "ok"

    assert retry_with_backoff(operation, sleep=lambda s: sleeps.append(s)) == "ok"
    assert sleeps == [1.0]


def test_retry_transient_http_status():
    sleeps = []
    calls = {"n": 0}

    def operation():
        calls["n"] += 1
        if calls["n"] == 1:
            request = httpx.Request("POST", "https://example.com")
            response = httpx.Response(503, request=request)
            raise httpx.HTTPStatusError("unavailable", request=request, response=response)
        return "ok"

    assert retry_with_backoff(operation, sleep=lambda s: sleeps.append(s)) == "ok"
    assert sleeps == [1.0]


def test_retry_non_transient_http_status_immediate():
    sleeps = []

    def operation():
        request = httpx.Request("POST", "https://example.com")
        response = httpx.Response(400, request=request)
        raise httpx.HTTPStatusError("bad request", request=request, response=response)

    with pytest.raises(httpx.HTTPStatusError):
        retry_with_backoff(operation, sleep=lambda s: sleeps.append(s))
    assert sleeps == []
