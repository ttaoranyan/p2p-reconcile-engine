from datetime import datetime, timezone

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel

from schemas import ParsedInvoice

app = FastAPI(
    title="P2P AI Sidecar",
    description="LLM invoice extraction and FRED market verification for the P2P reconciliation engine",
    version="0.1.0",
)


class ParseRequest(BaseModel):
    raw_invoice_text: str
    po_number: str | None = None
    vendor_name: str | None = None


class ParseResponse(BaseModel):
    status: str
    message: str
    parsed_invoice: ParsedInvoice | None = None


@app.get("/health")
def health():
    return {
        "status": "UP",
        "service": "ai-sidecar",
        "timestamp": datetime.now(timezone.utc).isoformat(),
    }


@app.post("/parse-and-analyze", response_model=ParseResponse)
def parse_and_analyze(request: ParseRequest):
    """
    W2-1 scaffold: validates the request shape and echoes the ParsedInvoice
    schema. W2-2 replaces this stub with the real LLM structured parser.
    """
    if not request.raw_invoice_text.strip():
        raise HTTPException(status_code=400, detail="raw_invoice_text must not be blank")

    return ParseResponse(
        status="NOT_IMPLEMENTED",
        message="W2-1 scaffold - LLM parser arrives in W2-2",
        parsed_invoice=None,
    )
