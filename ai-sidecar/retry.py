"""Retry helper with injectable sleep so tests run instantaneously."""

import time
from collections.abc import Callable
from typing import TypeVar

from pydantic import ValidationError

T = TypeVar("T")

DEFAULT_ATTEMPTS = 3
DEFAULT_BACKOFF = (1.0, 2.0, 4.0)
TRANSIENT_ERRORS: tuple[type[BaseException], ...] = (ValidationError, TimeoutError, ConnectionError)


def retry_with_backoff(
    operation: Callable[[], T],
    *,
    attempts: int = DEFAULT_ATTEMPTS,
    backoff: tuple[float, ...] = DEFAULT_BACKOFF,
    sleep: Callable[[float], None] = time.sleep,
) -> T:
    last_error: BaseException | None = None
    for attempt in range(attempts):
        try:
            return operation()
        except TRANSIENT_ERRORS as error:
            last_error = error
            if attempt < attempts - 1:
                sleep(backoff[attempt] if attempt < len(backoff) else backoff[-1])
    raise last_error  # type: ignore[misc]
