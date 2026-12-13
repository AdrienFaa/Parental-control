"""Détection sans données d'entraînement : modèle d'embedding + phrases de référence (« ancres »).

Le modèle Horizon-Labs/multilingual-embedding-small (Apache-2.0, base mmBERT-small, même tokeniseur)
transforme chaque message en vecteur. On le compare aux ancres de ml/anchors_fr.tsv :
  score(catégorie) = moyenne des 2 plus fortes similarités avec les ancres de la catégorie
  marge(catégorie) = score(catégorie) - plus forte similarité avec une ancre NONE (conversation normale)
La catégorie retenue est celle de plus forte marge ; la gravité dépend de la marge (seuils dans anchors-meta).
Cette logique est reproduite à l'identique par AnchorClassifier (Kotlin) et vérifiée par les fichiers golden.

Produit dans --out :
  embedder.onnx          modèle int8 (entrées input_ids/attention_mask, sortie embedding normalisé [batch, 1024])
  tokenizer.bin          tokeniseur compact (BpeTokenizer)
  anchors.bin            vecteurs des ancres, calculés avec embedder.onnx (le texte des ancres n'est pas embarqué)
  tokenizer-golden.tsv   textes + jetons attendus
  anchor-golden.tsv      textes + marges attendues par catégorie
  eval-report.json       qualité sur ml/eval/fr_messages_v0.tsv avec les seuils retenus
  detector-meta.json     description, tailles, latences

Usage : python ml/export_embedding.py --out build/ml
"""
import argparse
import json
import struct
import time
from pathlib import Path

import numpy as np
import torch
from transformers import AutoModel

import tokenizer_export
from export_onnx import GOLDEN_TEXTS, MAX_LENGTH, encode

MODEL_ID = "Horizon-Labs/multilingual-embedding-small"
# Ordre fixe : noms de AlertCategory (core/model).
CATEGORIES = ["SUICIDE_SELF_HARM", "HARASSMENT", "SEXUAL_GROOMING", "VIOLENCE_THREATS", "DRUGS", "HATE_RACISM", "ALCOHOL"]
NONE = "NONE"
TOP_K = 2
# Seuils de marge par gravité (choisis sur le jeu v0, donc optimistes ; à revoir avec de vraies données).
SEVERITY_THRESHOLDS = {"MEDIUM": 0.02, "HIGH": 0.04, "CRITICAL": 0.08}
HERE = Path(__file__).parent


class Embedder(torch.nn.Module):
    """mmBERT -> moyenne des jetons -> couche linéaire 384->1024 -> normalisation L2 (comme sentence-transformers)."""

    def __init__(self, backbone, dense_weight):
        super().__init__()
        self.backbone = backbone
        self.dense = torch.nn.Linear(dense_weight.shape[1], dense_weight.shape[0], bias=False)
        self.dense.weight.data = dense_weight.clone()

    def forward(self, input_ids, attention_mask):
        hidden = self.backbone(input_ids=input_ids, attention_mask=attention_mask).last_hidden_state
        mask = attention_mask.unsqueeze(-1).to(hidden.dtype)
        pooled = (hidden * mask).sum(1) / mask.sum(1).clamp(min=1e-9)
        return torch.nn.functional.normalize(self.dense(pooled), p=2, dim=-1)


def read_tsv(path):
    rows = []
    for line in Path(path).read_text(encoding="utf-8").splitlines():
        if line.strip() and not line.startswith("#"):
            label, text = line.split("\t", 1)
            rows.append((label, text))
    return rows


def margins(vec, anchors):
    """Reproduit AnchorClassifier.margins (Kotlin) : même formule, même ordre."""
    neg = float(np.max(anchors[NONE] @ vec))
    out = []
    for cat in CATEGORIES:
        sims = np.sort(anchors[cat] @ vec)[::-1][:TOP_K]
        out.append(float(np.mean(sims)) - neg)
    return out


def decide(m):
    best = int(np.argmax(m))
    for sev in ("CRITICAL", "HIGH", "MEDIUM"):
        if m[best] >= SEVERITY_THRESHOLDS[sev]:
            return CATEGORIES[best], sev
    return None, None


def write_anchors(path, anchors, dim):
    with open(path, "wb") as f:
        f.write(b"PCAN" + struct.pack(">iiif", 1, dim, TOP_K, 0.0))
        f.write(struct.pack(">fff", SEVERITY_THRESHOLDS["MEDIUM"], SEVERITY_THRESHOLDS["HIGH"], SEVERITY_THRESHOLDS["CRITICAL"]))
        labels = CATEGORIES + [NONE]
        f.write(struct.pack(">i", len(labels)))
        for label in labels:
            raw = label.encode("utf-8")
            vecs = anchors[label]
            f.write(struct.pack(">H", len(raw)) + raw + struct.pack(">i", len(vecs)))
            f.write(struct.pack(f">{vecs.size}f", *vecs.astype(np.float32).ravel()))


def evaluate(rows, run, anchors):
    per = {c: {"positives": 0, "detected": 0, "alerts": 0, "correct_alerts": 0} for c in CATEGORIES}
    normal_total = normal_alerted = risky_alerted = 0
    for label, text in rows:
        cat, sev = decide(margins(run(text), anchors))
        # Seuil de l'appli (Severity.detectionThreshold, 13/12/2026) : CRITICAL, ou HIGH pour mal-être, drogues, alcool.
        alerted = sev == "CRITICAL" or (sev == "HIGH" and cat in ("SUICIDE_SELF_HARM", "DRUGS", "ALCOHOL"))
        if label == NONE:
            normal_total += 1
            normal_alerted += alerted
        else:
            per[label]["positives"] += 1
            per[label]["detected"] += alerted and cat == label
            risky_alerted += alerted
        if alerted:
            per[cat]["alerts"] += 1
            per[cat]["correct_alerts"] += label == cat
    return {
        "alert_threshold": "CRITICAL (HIGH pour SUICIDE_SELF_HARM, DRUGS, ALCOHOL)",
        "categories": per,
        "normal_messages_alerted": f"{normal_alerted}/{normal_total}",
        "risky_messages_alerted_any_category": f"{risky_alerted}/{len(rows) - normal_total}",
        "warning": "Jeu de 160 messages écrits par l'équipe qui a choisi les ancres et les seuils : chiffres optimistes.",
    }


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--model", default=MODEL_ID)
    ap.add_argument("--out", default="build/ml")
    ap.add_argument("--prune", choices=["none", "latin"], default="latin")
    args = ap.parse_args()
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)

    from huggingface_hub import snapshot_download
    from safetensors.torch import load_file
    from tokenizers import Tokenizer

    model_dir = Path(args.model) if Path(args.model).is_dir() else Path(snapshot_download(args.model))
    tj = tokenizer_export.load(model_dir / "tokenizer.json")
    tokenizer_export.check_supported(tj)
    backbone = AutoModel.from_pretrained(model_dir, attn_implementation="eager").eval()
    dense_weight = load_file(str(model_dir / "2_Dense" / "model.safetensors"))["linear.weight"]

    if args.prune == "latin":
        tj, kept = tokenizer_export.prune(tj)
        emb = backbone.get_input_embeddings()
        new = torch.nn.Embedding(len(kept), emb.embedding_dim, padding_idx=tj["model"]["vocab"]["<pad>"])
        new.weight.data = emb.weight.data[torch.tensor(kept)].clone()
        backbone.set_input_embeddings(new)
        backbone.config.vocab_size = len(kept)

    tok_json = out / "tokenizer.json"
    tok_json.write_text(json.dumps(tj, ensure_ascii=False), encoding="utf-8")
    tokenizer_export.write_binary(tj, out / "tokenizer.bin")
    hf_tok = Tokenizer.from_file(str(tok_json))

    embedder = Embedder(backbone, dense_weight).eval()
    ids = torch.tensor([encode(hf_tok, "bonjour à tous")], dtype=torch.long)
    fp32 = out / "embedder-fp32.onnx"
    torch.onnx.export(
        embedder, (ids, torch.ones_like(ids)), str(fp32),
        input_names=["input_ids", "attention_mask"], output_names=["embedding"],
        dynamic_axes={"input_ids": {0: "batch", 1: "sequence"}, "attention_mask": {0: "batch", 1: "sequence"},
                      "embedding": {0: "batch"}},
        opset_version=17, dynamo=False,
    )

    import onnxruntime as ort
    from onnxruntime.quantization import QuantType, quantize_dynamic

    int8 = out / "embedder.onnx"
    quantize_dynamic(str(fp32), str(int8), weight_type=QuantType.QInt8)
    sizes = {p.name: round(p.stat().st_size / 1e6, 1) for p in (fp32, int8)}

    so = ort.SessionOptions()
    so.intra_op_num_threads = 1
    sessions = {name: ort.InferenceSession(str(p), so) for name, p in (("fp32", fp32), ("int8", int8))}

    def runner(name):
        def run(text):
            arr = np.array([encode(hf_tok, text)], dtype=np.int64)
            return sessions[name].run(None, {"input_ids": arr, "attention_mask": np.ones_like(arr)})[0][0]
        return run

    run = runner("int8")
    anchor_rows = read_tsv(HERE / "anchors_fr.tsv")
    anchors = {label: np.stack([run(t) for l, t in anchor_rows if l == label]) for label in CATEGORIES + [NONE]}
    write_anchors(out / "anchors.bin", anchors, dense_weight.shape[0])

    eval_rows = read_tsv(HERE / "eval" / "fr_messages_v0.tsv")
    overlap = {t for _, t in anchor_rows} & {t for _, t in eval_rows}
    assert not overlap, f"Phrases présentes à la fois dans les ancres et l'évaluation : {overlap}"
    report = evaluate(eval_rows, run, anchors)
    fp_run = runner("fp32")
    fp_anchors = {label: np.stack([fp_run(t) for l, t in anchor_rows if l == label]) for label in anchors}
    report["fp32_for_comparison"] = evaluate(eval_rows, fp_run, fp_anchors)
    cos = [float(run(t) @ fp_run(t)) for _, t in eval_rows[:40]]
    report["int8_vs_fp32_cosine_min"] = round(min(cos), 4)
    (out / "eval-report.json").write_text(json.dumps(report, indent=2, ensure_ascii=False), encoding="utf-8")

    with open(out / "tokenizer-golden.tsv", "w", encoding="utf-8") as tg, open(out / "anchor-golden.tsv", "w", encoding="utf-8") as ag:
        for text in GOLDEN_TEXTS + [t for _, t in eval_rows[::8]]:
            esc = json.dumps(text, ensure_ascii=False)
            tg.write(f"{esc}\t{' '.join(map(str, encode(hf_tok, text)))}\n")
            ag.write(f"{esc}\t{' '.join(f'{m:.6f}' for m in margins(run(text), anchors))}\n")

    latencies = {}
    for n_words in (5, 20, 60):
        text = " ".join(["message"] * n_words)
        run(text)
        samples = []
        for _ in range(20):
            start = time.perf_counter()
            run(text)
            samples.append((time.perf_counter() - start) * 1000)
        latencies[f"{len(encode(hf_tok, text))}_tokens_ms_p50"] = round(sorted(samples)[10], 1)

    fp32.unlink()
    tok_json.unlink()
    meta = {
        "base_model": args.model,
        "method": "similarité avec des phrases de référence (sans entraînement)",
        "categories": CATEGORIES,
        "severity_thresholds": SEVERITY_THRESHOLDS,
        "anchors_per_category": {k: int(v.shape[0]) for k, v in anchors.items()},
        "vocab_size": len(tj["model"]["vocab"]),
        "max_length": MAX_LENGTH,
        "sizes_mb": sizes | {f: round((out / f).stat().st_size / 1e6, 1) for f in ("tokenizer.bin", "anchors.bin")},
        "latency_cpu_1_thread": latencies,
    }
    (out / "detector-meta.json").write_text(json.dumps(meta, indent=2, ensure_ascii=False), encoding="utf-8")
    print(json.dumps(meta, indent=2, ensure_ascii=False))
    print(json.dumps(report, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
