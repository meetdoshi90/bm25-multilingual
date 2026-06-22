import json
import os
from typing import List, Dict, Any
import torch
import numpy as np
from transformers import AutoTokenizer, AutoModel
from pathlib import Path
from tqdm import tqdm

# python3 filter.py /proj/sdg/mulitlingual-granite-r2/data/bm25-mined-hn-lucene-filt/generate_query_answer_german_v1.jsonl /proj/sdg/mulitlingual-granite-r2/data/bm25-mined-hn-lucene-filt-scores/generate_query_answer_german_v1.jsonl
MODEL_NAME = "ibm-granite/granite-embedding-278m-multilingual"

# Setup device
device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
print("Using device:", device)

tokenizer = AutoTokenizer.from_pretrained(MODEL_NAME)
model = AutoModel.from_pretrained(MODEL_NAME)
model = model.to(device)
model.eval()

try:
    model = torch.compile(model)
    print("Model compiled with torch.compile")
except Exception as e:
    print("Warning: torch.compile failed, using eager mode. Exception:", e)

def embed_texts(texts: List[str], batch_size: int = 32) -> np.ndarray:
    all_embs = []
    for i in range(0, len(texts), batch_size):
        batch = texts[i:i+batch_size]
        with torch.no_grad():
            inputs = tokenizer(
                batch,
                padding=True,
                truncation=True,
                return_tensors="pt",
                max_length=512
            ).to(device)
            outputs = model(**inputs)
            token_embeddings = outputs.last_hidden_state  # (batch, seq_len, hidden)
            attention_mask = inputs.attention_mask.unsqueeze(-1)  # (batch, seq_len, 1)
            summed = torch.sum(token_embeddings * attention_mask, dim=1)
            counts = torch.clamp(attention_mask.sum(dim=1), min=1e-9)
            mean_pooled = summed / counts
            emb = mean_pooled.cpu().numpy()
            emb = emb / np.linalg.norm(emb, axis=1, keepdims=True)
            all_embs.append(emb)
    return np.vstack(all_embs)

def chunk_text(text: str, max_tokens: int = 512, overlap_tokens: int = 0) -> List[str]:
    tokens = tokenizer.encode(text, add_special_tokens=False)
    chunks = []
    for i in range(0, len(tokens), max_tokens - overlap_tokens):
        chunk_tokens = tokens[i:i + max_tokens]
        chunk_text = tokenizer.decode(chunk_tokens, skip_special_tokens=True)
        chunks.append(chunk_text)
        if i + max_tokens >= len(tokens) or (i + max_tokens >= 10000):
            break
    return chunks

def cosine_sim(a: np.ndarray, b: np.ndarray) -> np.ndarray:
    return np.dot(a, b.T)

def filter_examples(
    examples: List[Dict[str, Any]],
    threshold_pos: float = 0.7,
    neg_sim_lower: float = 0.0,
    neg_sim_upper: float = 0.95
) -> List[Dict[str, Any]]:
    out = []
    for ex in tqdm(examples):
        query = ex["query"]
        pos_list = ex.get("pos", [])
        neg_list = ex.get("neg", [])
        query_emb = embed_texts([query])[0]
        pos_chunks = []
        for p in pos_list:
            pos_chunks.extend(chunk_text(p, max_tokens=512))
        if not pos_chunks:
            print(f'Skipping no positive chunks found {query}')
            continue
        pos_embs = embed_texts(pos_chunks)
        pos_sims = cosine_sim(query_emb[np.newaxis, :], pos_embs)[0]
        best_pos = float(np.max(pos_sims))
        if best_pos < threshold_pos:
            print(f'Skipping positive {best_pos} {threshold_pos}')
            continue

        neg_scores = []
        kept_negs = []
        for neg in neg_list:
            neg_chunks = chunk_text(neg, max_tokens=512)
            if not neg_chunks:
                print(f'Skipping no negative chunks')
                continue
            neg_embs = embed_texts(neg_chunks)
            neg_sims = cosine_sim(query_emb[np.newaxis, :], neg_embs)[0]
            best_neg = float(np.max(neg_sims))
            if neg_sim_lower * best_pos <= best_neg < neg_sim_upper * best_pos:
                kept_negs.append(neg)
                neg_scores.append(best_neg)
            else:
                print(f'Skipping negative: {best_pos} {best_neg}')
        if len(kept_negs)==0:
            continue
        new_ex = {
            "query": query,
            "pos": pos_list,
            "neg": kept_negs,
            "pos_scores": [best_pos],
            "neg_scores": neg_scores
        }
        out.append(new_ex)
    return out

def process_file(path: str, output_path: str):
    with open(path, "r", encoding="utf-8") as fin:
        examples = [json.loads(line) for line in tqdm(fin)]

    print(f"Total examples loaded: {len(examples)}")

    filtered = filter_examples(examples)

    print(f"Examples kept after filtering: {len(filtered)}")

    with open(output_path, "w", encoding="utf-8") as fout:
        for ex in tqdm(filtered):
            fout.write(json.dumps(ex, ensure_ascii=False) + "\n")

if __name__ == "__main__":
    import sys
    if len(sys.argv) != 3:
        print("Usage: python filter_script.py input.jsonl output.jsonl")
        exit(1)
    input_file = sys.argv[1]
    output_file = sys.argv[2]
    process_file(input_file, output_file)
