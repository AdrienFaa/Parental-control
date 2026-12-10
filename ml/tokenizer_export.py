"""Conversion du tokeniseur Hugging Face (BPE + Metaspace, type Gemma) vers le
format binaire compact lu par BpeTokenizer (child/detection, Kotlin).

Option d'élagage : on ne garde que les jetons en écriture latine, chiffres,
ponctuation, symboles et émojis (français, anglais, espagnol…). Le reste passe
par les jetons d'octets (byte fallback), ce qui reste correct mais moins précis.

Format (big-endian, lu avec java.io.DataInputStream) :
  "PCTK" | version:int=1
  bos:int eos:int pad:int unk:int
  nAdded:int  puis (utf8 String, id:int) * nAdded        -- reconnus dans le texte brut
  nChars:int  puis (codePoint:int, id:int) * nChars       -- symboles initiaux du BPE
  256 * id:int                                            -- <0x00>..<0xFF>, -1 si absent
  nMerges:int puis (left:int, right:int, result:int)      -- rang = position
"""
import json
import struct
import unicodedata
from pathlib import Path

MAGIC = b"PCTK"


def _keep_char(ch: str) -> bool:
    if ord(ch) < 0x250:  # ASCII + Latin-1 + Latin étendu A/B
        return True
    cat = unicodedata.category(ch)
    if cat[0] in "PSNZ":  # ponctuation, symboles (émojis), chiffres, espaces
        return True
    if ch in "‍️︎▁":  # ZWJ, sélecteurs de variante, ▁
        return True
    if 0x1F3FB <= ord(ch) <= 0x1F3FF:  # teintes de peau
        return True
    try:
        return "LATIN" in unicodedata.name(ch) or "COMBINING" in unicodedata.name(ch)
    except ValueError:
        return False


def keep_token(tok: str) -> bool:
    return all(_keep_char(c) for c in tok)


def prune(tokenizer_json: dict) -> tuple[dict, list[int]]:
    """Retourne (tokenizer.json élagué, liste des anciens ids gardés, dans l'ordre des nouveaux ids)."""
    tj = json.loads(json.dumps(tokenizer_json))
    vocab: dict[str, int] = tj["model"]["vocab"]
    added_ids = {a["id"] for a in tj["added_tokens"]}
    kept_old = sorted(
        i for t, i in vocab.items()
        if i in added_ids or (t.startswith("<0x") and len(t) == 6) or keep_token(t)
    )
    remap = {old: new for new, old in enumerate(kept_old)}
    inv = {i: t for t, i in vocab.items()}
    tj["model"]["vocab"] = {inv[old]: new for old, new in remap.items()}
    kept_tokens = tj["model"]["vocab"]
    merges = []
    for m in tj["model"]["merges"]:
        a, b = _split_merge(m)
        if a in kept_tokens and b in kept_tokens and (a + b) in kept_tokens:
            merges.append(m)
    tj["model"]["merges"] = merges
    for a in tj["added_tokens"]:
        a["id"] = remap[a["id"]]
    for st in tj["post_processor"]["special_tokens"].values():
        st["ids"] = [remap[i] for i in st["ids"]]
    return tj, kept_old


def _split_merge(m):
    if isinstance(m, list):
        return m[0], m[1]
    parts = m.split(" ")
    if len(parts) != 2:
        raise ValueError(f"fusion inattendue : {m!r}")
    return parts[0], parts[1]


def check_supported(tj: dict) -> None:
    """Le tokeniseur Kotlin n'implémente que cette configuration : on échoue sinon."""
    assert tj["model"]["type"] == "BPE" and tj["model"]["byte_fallback"], tj["model"]["type"]
    assert tj["model"].get("continuing_subword_prefix") in (None, "")
    assert tj["model"].get("end_of_word_suffix") in (None, "")
    assert tj["normalizer"] == {"type": "Replace", "pattern": {"String": " "}, "content": "▁"}, tj["normalizer"]
    pre = tj["pre_tokenizer"]
    assert pre["type"] == "Metaspace" and pre["replacement"] == "▁", pre
    assert pre.get("prepend_scheme", "always") == "always" and pre.get("split", True), pre
    single = tj["post_processor"]["single"]
    assert [list(s)[0] for s in single] == ["SpecialToken", "Sequence", "SpecialToken"], single


def write_binary(tj: dict, path: Path) -> None:
    check_supported(tj)
    vocab: dict[str, int] = tj["model"]["vocab"]
    specials = {a["content"]: a["id"] for a in tj["added_tokens"]}
    chars = sorted((ord(t), i) for t, i in vocab.items() if len(t) == 1)
    byte_ids = [vocab.get(f"<0x{b:02X}>", -1) for b in range(256)]
    merges = []
    for m in tj["model"]["merges"]:
        a, b = _split_merge(m)
        merges.append((vocab[a], vocab[b], vocab[a + b]))
    added = sorted(specials.items(), key=lambda kv: kv[1])

    with open(path, "wb") as f:
        f.write(MAGIC)
        f.write(struct.pack(">i", 1))
        f.write(struct.pack(">iiii", specials["<bos>"], specials["<eos>"], specials["<pad>"], specials["<unk>"]))
        f.write(struct.pack(">i", len(added)))
        for content, i in added:
            assert "\0" not in content and all(ord(c) < 0x10000 for c in content), content
            raw = content.encode("utf-8")
            f.write(struct.pack(">H", len(raw)) + raw)  # format de DataOutputStream.writeUTF (BMP)
            f.write(struct.pack(">i", i))
        f.write(struct.pack(">i", len(chars)))
        for cp, i in chars:
            f.write(struct.pack(">ii", cp, i))
        f.write(struct.pack(">256i", *byte_ids))
        f.write(struct.pack(">i", len(merges)))
        for a, b, r in merges:
            f.write(struct.pack(">iii", a, b, r))


def load(path: Path) -> dict:
    return json.loads(Path(path).read_text(encoding="utf-8"))
