from contextlib import asynccontextmanager
from datetime import datetime, timezone

import httpx
from fastapi import Depends, FastAPI, HTTPException, Request

from parsers import InvoiceParser, get_parser, set_shared_client
from schemas import ParseRequest, ParseResponse


@asynccontextmanager
async def lifespan(app: FastAPI):
    client = httpx.Client(timeout=30.0)
    app.state.http_client = client
    set_shared_client(client)
    try:
        yield
    finally:
        client.close()
        set_shared_client(None)


app = FastAPI(
    title="P2P AI Sidecar",
    description="LLM invoice extraction and FRED market verification for the P2P reconciliation engine",
    version="0.3.0",
    lifespan=lifespan,
)


def get_injected_parser(request: Request) -> InvoiceParser:
    return get_parser(client=getattr(request.app.state, "http_client", None))


@app.get("/health")
def health():
    return {
        "status": "UP",
        "service": "ai-sidecar",
        "timestamp": datetime.now(timezone.utc).isoformat(),
    }


@app.post("/parse-and-analyze", response_model=ParseResponse)
def parse_and_analyze(
    request: ParseRequest,
    parser: InvoiceParser = Depends(get_injected_parser),
):
    """W2-2: deterministic/LLM structured extraction. FRED + brief arrive in W2-3/W2-4."""
    if not request.raw_invoice_text.strip():
        raise HTTPException(status_code=400, detail="raw_invoice_text must not be blank")

    try:
        parsed = parser.parse(request.raw_invoice_text, request.sku_catalog)
    except ValueError as error:
        raise HTTPException(status_code=422, detail=str(error)) from error
    except httpx.HTTPStatusError as error:
        status_code = 503 if error.response.status_code in (429, 503) else 502
        raise HTTPException(status_code=status_code, detail="Upstream LLM error") from error
    except (httpx.TimeoutException, httpx.NetworkError, TimeoutError, ConnectionError) as error:
        raise HTTPException(status_code=503, detail="Upstream LLM unavailable") from error

    return ParseResponse(
        status="PARSED",
        message=f"Invoice extracted via {getattr(parser, 'provider_name', 'stub')}",
        parsed_invoice=parsed,
        fred_analysis=None,
        ai_resolution_brief=None,
    )
