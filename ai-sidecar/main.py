from datetime import datetime, timezone

from fastapi import Depends, FastAPI, HTTPException

from parsers import InvoiceParser, get_parser
from schemas import ParseRequest, ParseResponse

app = FastAPI(
    title="P2P AI Sidecar",
    description="LLM invoice extraction and FRED market verification for the P2P reconciliation engine",
    version="0.2.0",
)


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
    parser: InvoiceParser = Depends(get_parser),
):
    """W2-2: deterministic/LLM structured extraction. FRED + brief arrive in W2-3/W2-4."""
    if not request.raw_invoice_text.strip():
        raise HTTPException(status_code=400, detail="raw_invoice_text must not be blank")

    try:
        parsed = parser.parse(request.raw_invoice_text, request.sku_catalog)
    except ValueError as error:
        raise HTTPException(status_code=422, detail=str(error)) from error

    return ParseResponse(
        status="PARSED",
        message=f"Invoice extracted via {getattr(parser, 'provider_name', 'stub')}",
        parsed_invoice=parsed,
        fred_analysis=None,
        ai_resolution_brief=None,
    )
