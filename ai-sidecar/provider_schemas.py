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
        return {
            key: _strip_metadata(value)
            for key, value in node.items()
            if key not in {"title", "description", "default", "examples"}
        }
    if isinstance(node, list):
        return [_strip_metadata(item) for item in node]
    return node


def openai_json_schema() -> dict:
    """Inline refs, add additionalProperties:false and require every property."""
    raw = LlmInvoiceExtraction.model_json_schema()
    defs = raw.get("$defs", {})
    schema = _resolve_refs(raw, defs)
    schema = _strip_metadata(schema)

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
            elif key in {"required", "enum", "format", "minimum", "maximum"}:
                result[key] = value
        return result

    return convert(schema)
