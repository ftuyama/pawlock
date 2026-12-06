#!/usr/bin/env python3
"""
Bancada de avaliação.

Roda a mesma pipeline do app sobre recortes exportados do celular:
  recorte -> embedding (o mesmo .tflite) [+ layout de cor] -> kNN -> decisão

Uso:
  .venv/bin/python tools/eval.py --feature both
  .venv/bin/python tools/eval.py --feature embed --leave-one-session-out
  .venv/bin/python tools/eval.py --feature both --stress

Recortes: tools/crops/<gata>/*.jpg
"""

import argparse
import glob
import os
import re
from collections import defaultdict

import numpy as np
from PIL import Image, ImageEnhance, ImageFilter

SIZE = 224          # entrada do MobileNetV3
CELLS = 4           # grade do layout de cor
MATCH = 0.70        # Config.MATCH_SCORE
GAP = 0.05          # Config.AMBIGUITY_GAP
TOP_K = 3           # média dos 3 melhores, igual ao Gallery.kt


# ---------------------------------------------------------------- dados

def load_crops(root):
    cats = {}
    for folder in sorted(glob.glob(os.path.join(root, "*"))):
        if not os.path.isdir(folder):
            continue
        files = sorted(glob.glob(os.path.join(folder, "*.jpg")))
        if files:
            cats[os.path.basename(folder)] = files
    return cats


def session_of(path):
    """Recortes da mesma visita: nome começa com o millis do momento."""
    stamp = int(re.match(r"(\d+)", os.path.basename(path)).group(1))
    return stamp // 10000  # 10 s por sessão


def split_sessions(paths):
    """Agrupa em visitas: quebra quando o millis salta mais de 5 s."""
    out, current = [], []
    last = None
    for path in sorted(paths):
        stamp = int(re.match(r"(\d+)", os.path.basename(path)).group(1))
        if last is not None and stamp - last > 5000:
            out.append(current)
            current = []
        current.append(path)
        last = stamp
    if current:
        out.append(current)
    return out


# ---------------------------------------------------------------- features

GRAY_WORLD = True


def gray_world(img):
    """Neutraliza o balanço de branco do celular: sem isso, cor vira relógio."""
    a = np.asarray(img, dtype=np.float32) + 1e-6
    if not GRAY_WORLD:
        return a
    return a * (a.mean() / a.reshape(-1, 3).mean(axis=0)).reshape(1, 1, 3)


def color_layout(img):
    """Grade CELLS x CELLS com média RGB + saturação por célula."""
    a = gray_world(img).clip(0, 255) / 255.0
    hi = a.max(axis=2)
    lo = a.min(axis=2)
    sat = np.where(hi > 1e-6, (hi - lo) / hi, 0.0)
    h, w = a.shape[:2]
    ch, cw = h // CELLS, w // CELLS
    vec = []
    for cy in range(CELLS):
        for cx in range(CELLS):
            cell = a[cy * ch:(cy + 1) * ch, cx * cw:(cx + 1) * cw]
            s = sat[cy * ch:(cy + 1) * ch, cx * cw:(cx + 1) * cw]
            vec.extend(cell.reshape(-1, 3).mean(axis=0))
            vec.append(float(s.mean()))
    return np.asarray(vec, dtype=np.float32)


def embed(interp, img):
    a = np.asarray(img.resize((SIZE, SIZE), Image.BILINEAR), dtype=np.float32)
    a = ((a - 127.5) / 127.5)[None, ...]
    interp.set_tensor(interp.get_input_details()[0]["index"], a)
    interp.invoke()
    vec = interp.get_tensor(interp.get_output_details()[0]["index"]).reshape(-1)
    return vec / max(np.linalg.norm(vec), 1e-6)


def features(interp, img, mode):
    parts = []
    if mode in ("embed", "both"):
        parts.append(embed(interp, img))
    if mode in ("color", "both"):
        parts.append(color_layout(img))
    vec = np.concatenate(parts)
    return vec / max(np.linalg.norm(vec), 1e-6)


# ---------------------------------------------------------------- kNN

def score_against(gallery, query):
    """Igual ao Gallery.recognize: média dos 3 melhores cossenos."""
    sims = sorted((float(np.dot(g, query)) for g in gallery), reverse=True)[:TOP_K]
    return float(np.mean(sims))


def classify(gallery_by_cat, query):
    scores = {cat: score_against(vecs, query) for cat, vecs in gallery_by_cat.items() if vecs}
    if not scores:
        return None, 0.0, False
    ranked = sorted(scores.items(), key=lambda kv: kv[1], reverse=True)
    best, best_score = ranked[0]
    second = ranked[1][1] if len(ranked) > 1 else -1.0
    if best_score < MATCH:
        return None, best_score, False
    return best, best_score, (second >= 0 and best_score - second < GAP)


# ---------------------------------------------------------------- avaliação

def leave_one_out(interp, cats, mode):
    """Cada recorte é testado contra os outros da mesma gata (consistência)."""
    vectors = {cat: [features(interp, Image.open(p).convert("RGB"), mode) for p in paths]
               for cat, paths in cats.items()}
    rows = []
    for cat, vecs in vectors.items():
        for i in range(len(vecs)):
            others = vecs[:i] + vecs[i + 1:]
            rows.append((cat, score_against(others, vecs[i])))
    return rows


def leave_one_session_out(interp, cats, mode):
    """Treina com as visitas antigas, testa na visita mais nova. É o teste que importa."""
    rows = []
    for cat, paths in cats.items():
        sessions = split_sessions(paths)
        if len(sessions) < 2:
            continue
        vecs = [features(interp, Image.open(p).convert("RGB"), mode) for p in paths]
        index = {p: v for p, v in zip(paths, vecs)}
        for held in range(1, len(sessions)):
            gallery = [index[p] for s in sessions[:held] for p in s]
            for p in sessions[held]:
                rows.append((cat, score_against(gallery, index[p])))
    return rows


def confusion(interp, cats, mode):
    """Matriz de confusão usando os outros recortes como galeria."""
    vectors = {cat: [features(interp, Image.open(p).convert("RGB"), mode) for p in paths]
               for cat, paths in cats.items()}
    matrix = defaultdict(int)
    unknown = defaultdict(int)
    for cat, vecs in vectors.items():
        for i in range(len(vecs)):
            gallery = {c: (v[:i] + v[i + 1:] if c == cat else v) for c, v in vectors.items()}
            guess, _, _ = classify(gallery, vecs[i])
            if guess is None:
                unknown[cat] += 1
            else:
                matrix[(cat, guess)] += 1
    return matrix, unknown, vectors


# ---------------------------------------------------------------- estresse

def stress_variants(img, rng):
    """Perturbações que a gata e o celular produzem de verdade."""
    w, h = img.size
    yield "original", img
    yield "escuro", ImageEnhance.Brightness(img).enhance(0.7)
    yield "claro", ImageEnhance.Brightness(img).enhance(1.3)
    yield "desfoque", img.filter(ImageFilter.GaussianBlur(2.0))
    yield "wb_quente", _white_balance(img, (1.12, 1.0, 0.88))
    yield "wb_frio", _white_balance(img, (0.88, 1.0, 1.12))
    yield "oclusao", _occlude(img, 0.35)
    yield "jitter", img.crop((int(w * 0.1), int(h * 0.1), int(w * 0.9), int(h * 0.9))).resize((w, h))


def _white_balance(img, gains):
    a = np.asarray(img, dtype=np.float32) * np.asarray(gains, dtype=np.float32)
    return Image.fromarray(a.clip(0, 255).astype(np.uint8))


def _occlude(img, fraction):
    a = np.asarray(img).copy()
    h, w = a.shape[:2]
    side = int((w * h * fraction) ** 0.5)
    a[h // 2 - side // 2:h // 2 + side // 2, w // 2 - side // 2:w // 2 + side // 2] = 0
    return Image.fromarray(a)


def run_stress(interp, cats, mode):
    vectors = {cat: [features(interp, Image.open(p).convert("RGB"), mode) for p in paths]
               for cat, paths in cats.items()}
    rng = np.random.default_rng(0)
    per_variant = defaultdict(list)
    for cat, paths in cats.items():
        for p in paths:
            img = Image.open(p).convert("RGB")
            for label, variant in stress_variants(img, rng):
                vec = features(interp, variant, mode)
                gallery = {c: v for c, v in vectors.items() if v}
                # a galeria inclui o próprio recorte original: medimos o quanto a perturbação afasta
                guess, score, _ = classify(gallery, vec)
                per_variant[label].append((cat, score, guess == cat))
    return per_variant


# ---------------------------------------------------------------- relatório

def report(rows):
    scores = np.array([s for _, s in rows])
    above = float((scores >= MATCH).mean())
    print(f"  recortes         {len(rows)}")
    print(f"  similaridade     média {scores.mean():.3f}  min {scores.min():.3f}  "
          f"p10 {np.percentile(scores, 10):.3f}  max {scores.max():.3f}")
    print(f"  >= {MATCH}          {above * 100:.1f}%  (o resto viraria '?')")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--crops", default="tools/crops")
    ap.add_argument("--model", default="android/app/src/main/assets/mobilenet_v3_small_100_224_embedder.tflite")
    ap.add_argument("--feature", choices=["embed", "color", "both"], default="both")
    ap.add_argument("--leave-one-session-out", action="store_true")
    ap.add_argument("--stress", action="store_true")
    ap.add_argument("--no-gray-world", action="store_true")
    args = ap.parse_args()

    global GRAY_WORLD
    GRAY_WORLD = not args.no_gray_world

    from ai_edge_litert.interpreter import Interpreter
    interp = Interpreter(model_path=args.model)
    interp.allocate_tensors()

    cats = load_crops(args.crops)
    if not cats:
        print(f"nenhum recorte em {args.crops}/<gata>/")
        return

    print(f"feature = {args.feature}  gray_world = {GRAY_WORLD}\n")
    for cat, paths in cats.items():
        print(f"{cat}: {len(paths)} recortes em {len(split_sessions(paths))} visitas")

    if args.leave_one_session_out:
        print("\n== entre visitas (treina no passado, testa na visita nova) ==")
        rows = leave_one_session_out(interp, cats, args.feature)
        if rows:
            report(rows)
        else:
            print("  precisa de 2+ visitas por gata")

    print("\n== dentro da mesma visita (consistência) ==")
    report(leave_one_out(interp, cats, args.feature))

    if len(cats) > 1:
        print("\n== confusão ==")
        matrix, unknown, _ = confusion(interp, cats, args.feature)
        for (real, guess), n in sorted(matrix.items()):
            flag = "  <-- ERRO" if real != guess else ""
            print(f"  {real:10s} -> {guess:10s} {n:4d}{flag}")
        for cat, n in unknown.items():
            print(f"  {cat:10s} -> ?          {n:4d}")

    if args.stress:
        print("\n== estresse (recorte original na galeria, variante como consulta) ==")
        for label, items in run_stress(interp, cats, args.feature).items():
            scores = np.array([s for _, s, _ in items])
            ok = np.mean([hit for _, _, hit in items])
            print(f"  {label:10s} acerto {ok * 100:5.1f}%  similaridade média {scores.mean():.3f}")


if __name__ == "__main__":
    main()
