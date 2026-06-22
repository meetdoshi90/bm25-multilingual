#!/usr/bin/env bash
set -euo pipefail

INPUT_DIR="/proj/sdg/mulitlingual-granite-r2/data/bm25-mined-hn-lucene"
OUTPUT_DIR="/proj/sdg/mulitlingual-granite-r2/data/aya-dataset-bm25-mined-hn-lucene-filt-scores-0.7abs-0.95percpos"

mkdir -p "$OUTPUT_DIR"

for input_file in "$INPUT_DIR"/*.jsonl; do
    # skip if no files match
    [ -e "$input_file" ] || continue

    filename=$(basename "$input_file")          # e.g. generate_query_answer_german_v1.jsonl
    filesuffix="${filename%.jsonl}"             # strip .jsonl
    echo $filesuffix
    output_file="$OUTPUT_DIR/$filename"
    echo $input_file $output_file
    
    bsub \
      -J "$filesuffix" \
      -oo "$filesuffix.out" \
      -eo "$filesuffix.err" \
      -U infusion \
      -n 1 \
      -R "span[ptile=1]" \
      -R "rusage[mem=400G]" \
      -gpu "num=1:mode=exclusive_process:gmodel=NVIDIAH10080GBHBM3" \
      python3 filter.py "$input_file" "$output_file"
done
