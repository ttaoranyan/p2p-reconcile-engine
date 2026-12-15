"""Provider-compatible JSON schemas derived from LlmInvoiceExtraction.

Pydantic emits $defs/$ref, which neither OpenAI strict Structured Outputs nor
Gemini's responseSchema accept. These builders inline references and apply each
provider's structural rules.
"""

from schemas import LlmInvoiceExtraction


def _resolve_refs(node, defs):
    if isinstance(node, dict):
        if "$ref" in node:
            name = node["$ref"].split("/")[-1]
            return _resolve_refs(defs[name], defs)
        return {key: _resolve_refs(value, defs) for key, value in node.items() if key != "$defs"}
    if isinstance(node, list):
        return [_resolve_refs(item, defs) for item in node]
    return node


def _strip_metadata(node):
    if isinstance(node, dict):
        result = {}
        for key, value in node.items():
            if key in {"title", "default", "examples"}:
                continue
            # "description" is metadata only when its value is a string. When the
            # value is a property schema dict it is a real field name and must stay.
            if key == "description" and isinstance(value, str):
                continue
            result[key] = _strip_metadata(value)
        return result
    if isinstance(node, list):
        return [_strip_metadata(item) for item in node]
    return node


def _normalize_decimal_types(node):
    """Map Pydantic's Decimal anyOf number|string to plain string.

    StrictDecimalModel rejects JSON floats, so the provider schema must never
    advertise "number" for a Decimal field.
    """
    if isinstance(node, dict):
        if "anyOf" in node and isinstance(node["anyOf"], list):
            options = node["anyOf"]
            types = {option.get("type") for option in options if isinstance(option, dict)}
            if "number" in types and types <= {"number", "string", "null"}:
                if "null" in types:
                    return {"anyOf": [{"type": "string"}, {"type": "null"}]}
                return {"type": "string"}
        if node.get("type") == "number":
            result = dict(node)
            result["type"] = "string"
            return result
        return {key: _normalize_decimal_types(value) for key, value in node.items()}
    if isinstance(node, list):
        return [_normalize_decimal_types(item) for item in node]
    return node


def openai_json_schema() -> dict:
    """Inline refs, add additionalProperties:false and require every property."""
    raw = LlmInvoiceExtraction.model_json_schema()
    defs = raw.get("$defs", {})
    schema = _resolve_refs(raw, defs)
    schema = _strip_metadata(schema)
    schema = _normalize_decimal_types(schema)

    def apply(node):
        if not isinstance(node, dict):
            return node
        if node.get("type") == "object" and "properties" in node:
            node["additionalProperties"] = False
            node["required"] = list(node["properties"].keys())
        for key in ("properties", "$defs"):
            if key in node and isinstance(node[key], dict):
                for value in node[key].values():
                    apply(value)
        if "items" in node:
            apply(node["items"])
        if "anyOf" in node:
            for option in node["anyOf"]:
                apply(option)

    apply(schema)
    return schema


def gemini_json_schema() -> dict:
    """Flat Gemini responseSchema: uppercase types, no $ref/additionalProperties."""
    raw = LlmInvoiceExtraction.model_json_schema()
    defs = raw.get("$defs", {})
    schema = _resolve_refs(raw, defs)
    schema = _strip_metadata(schema)
    schema = _normalize_decimal_types(schema)

    type_map = {"string": "STRING", "integer": "INTEGER", "number": "NUMBER",
                "boolean": "BOOLEAN", "object": "OBJECT", "array": "ARRAY", "null": "NULL"}

    def convert(node):
        if not isinstance(node, dict):
            return node
        result = {}
        for key, value in node.items():
            if key == "type":
                result[key] = type_map.get(value, value.upper()) if isinstance(value, str) else [
                    type_map.get(v, str(v).upper()) for v in value]
            elif key == "properties":
                result[key] = {name: convert(prop) for name, prop in value.items()}
            elif key == "items":
                result[key] = convert(value)
            elif key == "anyOf":
                converted = [convert(option) for option in value]
                non_null = [option for option in converted if option.get("type") != "NULL"]
                result.update(non_null[0] if non_null else converted[0])
                if any(option.get("type") == "NULL" for option in converted):
                    result["nullable"] = True
            elif key in {"required", "enum", "format", "minimum", "maximum"}:
                result[key] = value
        return result

    return convert(schema)
