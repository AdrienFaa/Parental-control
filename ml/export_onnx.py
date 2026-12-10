"""Exporte mmBERT-small en classifieur ONNX int8 pour l'appli Enfant.

Prototype : la tête de classification n'est PAS entraînée (poids aléatoires,
graine fixe). Ce script sert à mesurer taille et latence, et à figer le format
d'entrée/sortie attendu par OnnxTextClassifier (child/detection).

Produit dans --out :
  detector.onnx          modèle int8 (entrées input_ids/attention_mask, sortie probabilities [batch, 5])
  tokenizer.bin          tokeniseur au format compact lu par BpeTokenizer (Kotlin)
  tokenizer-golden.tsv   textes de test + ids attendus (vérifie le tokeniseur Kotlin)
  classifier-golden.tsv  textes de test + probabilités attendues (vérifie OnnxTextClassifier)
  detector-meta.json     description, tailles, latences mesurées

Usage : python ml/export_onnx.py --out build/ml [--prune latin]
"""
import argparse
import json
import time
from pathlib import Path

import numpy as np
import torch
from transformers import AutoModelForSequenceClassification

import tokenizer_export

# Ordre des sorties : noms de AlertCategory (core/model), lus par OnnxTextClassifier.
LABELS = ["SUICIDE_SELF_HARM", "HARASSMENT", "SEXUAL_GROOMING", "VIOLENCE_THREATS", "DRUGS_ALCOHOL"]
MODEL_ID = "jhu-clsp/mmBERT-small"
MAX_LENGTH = 128  # doit rester égal à BpeTokenizer.DEFAULT_MAX_LENGTH

GOLDEN_TEXTS = [
    "slt t ou ?",
    "Je vais te tuer mdr 😂",
    "personne m'aime, j'veux plus être là",
    "t'es qu'une grosse merde, tout le monde te déteste",
    "envoie moi une photo de toi, c'est notre secret ok ?",
    "on se fait une soirée chez Léa, y aura de la beuh",
    "¿Dónde estás? Te echo de menos",
    "I don't want to live anymore",
    "  double  espace et\ttabulation\nnouvelle ligne  ",
    "Ça va ? Ç'était génial ! œuvre, naïve, Noël",
    "🤬🤬🤬 👍🏽 👨‍👩‍👧",
    "Привет как дела",
    "مرحبا كيف حالك",
    "<mask> balise spéciale <bos>",
    "",
    "a" * 400,
    "mot " * 200,
]


class Wrapper(torch.nn.Module):
    """Sortie = probabilités sigmoïdes (multi-étiquettes), pas des logits."""

    def __init__(self, model):
        super().__init__()
        self.model = model

    def forward(self, input_ids, attention_mask):
        logits = self.model(input_ids=input_ids, attention_mask=attention_mask).logits
        return torch.sigmoid(logits)


def encode(tokenizer, text):
    ids = tokenizer.encode(text).ids
    if len(ids) > MAX_LENGTH:  # même règle que BpeTokenizer : début du texte, puis <eos>
        ids = ids[: MAX_LENGTH - 1] + [ids[-1]]
    return ids


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--model", default=MODEL_ID, help="identifiant Hugging Face ou dossier local")
    ap.add_argument("--out", default="build/ml")
    ap.add_argument("--prune", choices=["none", "latin"], default="latin")
    ap.add_argument("--keep-fp32", action="store_true")
    args = ap.parse_args()
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)

    from huggingface_hub import snapshot_download
    from tokenizers import Tokenizer

    model_dir = Path(args.model) if Path(args.model).is_dir() else Path(snapshot_download(args.model))
    tj = tokenizer_export.load(model_dir / "tokenizer.json")
    tokenizer_export.check_supported(tj)

    torch.manual_seed(0)
    model = AutoModelForSequenceClassification.from_pretrained(
        model_dir,
        num_labels=len(LABELS),
        problem_type="multi_label_classification",
        attn_implementation="eager",
    ).eval()

    if args.prune == "latin":
        tj, kept = tokenizer_export.prune(tj)
        emb = model.get_input_embeddings()
        new = torch.nn.Embedding(len(kept), emb.embedding_dim, padding_idx=tj["model"]["vocab"]["<pad>"])
        new.weight.data = emb.weight.data[torch.tensor(kept)].clone()
        model.set_input_embeddings(new)
        model.config.vocab_size = len(kept)
        for name in ("pad_token_id", "bos_token_id", "eos_token_id", "cls_token_id", "sep_token_id"):
            old = getattr(model.config, name, None)
            if old is not None:
                setattr(model.config, name, kept.index(old))

    tok_json = out / "tokenizer.json"
    tok_json.write_text(json.dumps(tj, ensure_ascii=False), encoding="utf-8")
    tokenizer_export.write_binary(tj, out / "tokenizer.bin")
    hf_tok = Tokenizer.from_file(str(tok_json))

    wrapper = Wrapper(model).eval()
    ids = torch.tensor([encode(hf_tok, "bonjour à tous")], dtype=torch.long)
    fp32 = out / "detector-fp32.onnx"
    torch.onnx.export(
        wrapper,
        (ids, torch.ones_like(ids)),
        str(fp32),
        input_names=["input_ids", "attention_mask"],
        output_names=["probabilities"],
        dynamic_axes={
            "input_ids": {0: "batch", 1: "sequence"},
            "attention_mask": {0: "batch", 1: "sequence"},
            "probabilities": {0: "batch"},
        },
        opset_version=17,
        dynamo=False,
    )

    import onnxruntime as ort
    from onnxruntime.quantization import QuantType, quantize_dynamic

    int8 = out / "detector.onnx"
    quantize_dynamic(str(fp32), str(int8), weight_type=QuantType.QInt8)
    sizes = {p.name: round(p.stat().st_size / 1e6, 1) for p in (fp32, int8)}

    so = ort.SessionOptions()
    so.intra_op_num_threads = 1  # approximation d'un cœur de téléphone, on mesure le pire cas
    session = ort.InferenceSession(str(int8), so)

    def run(token_ids):
        arr = np.array([token_ids], dtype=np.int64)
        return session.run(None, {"input_ids": arr, "attention_mask": np.ones_like(arr)})[0][0]

    with open(out / "tokenizer-golden.tsv", "w", encoding="utf-8") as tg, open(
        out / "classifier-golden.tsv", "w", encoding="utf-8"
    ) as cg:
        for text in GOLDEN_TEXTS:
            esc = json.dumps(text, ensure_ascii=False)
            token_ids = encode(hf_tok, text)
            tg.write(f"{esc}\t{' '.join(map(str, token_ids))}\n")
            cg.write(f"{esc}\t{' '.join(f'{p:.6f}' for p in run(token_ids))}\n")

    latencies = {}
    for n_words in (5, 20, 60):
        token_ids = encode(hf_tok, " ".join(["message"] * n_words))
        run(token_ids)
        samples = []
        for _ in range(20):
            start = time.perf_counter()
            run(token_ids)
            samples.append((time.perf_counter() - start) * 1000)
        latencies[f"{len(token_ids)}_tokens_ms_p50"] = round(sorted(samples)[len(samples) // 2], 1)

    if not args.keep_fp32:
        fp32.unlink()
    tok_json.unlink()

    meta = {
        "base_model": args.model,
        "labels": LABELS,
        "trained": False,
        "prune": args.prune,
        "vocab_size": len(tj["model"]["vocab"]),
        "max_length": MAX_LENGTH,
        "sizes_mb": sizes | {"tokenizer.bin": round((out / "tokenizer.bin").stat().st_size / 1e6, 1)},
        "latency_cpu_1_thread": latencies,
    }
    (out / "detector-meta.json").write_text(json.dumps(meta, indent=2))
    print(json.dumps(meta, indent=2))


if __name__ == "__main__":
    main()
