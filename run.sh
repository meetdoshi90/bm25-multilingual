#!/bin/bash
set -euo pipefail

DOC_DIR="/dccstor/sdg/meet/data/fineweb"
# QUERY_DIR="/dccstor/retrieve-rerank2/irl/multilingual_syn_ft_data/v1_rm_dup"
# QUERY_DIR="/proj/sdg/mulitlingual-granite-r2/data/aya-collection/"
QUERY_DIR="/proj/sdg/mulitlingual-granite-r2/data/aya-dataset/"
OUT_DIR="/proj/sdg/mulitlingual-granite-r2/data/bm25-mined-hn-lucene"

# Map doc-suffix (from docs JSON filename) → query-suffix + analyzer lang-code
# Format: [doccode] = "queryname:analyzerCode"
# declare -A LANG_MAP=(
#   ["hin"]="hindi:hi"
#   ["fra"]="french:fr"
#   ["deu"]="german:de"
#   ["spa"]="spanish:es"
#   ["nld"]="dutch:nl"
#   ["ita"]="italian:it"
#   ["por"]="port:pt"
#   ["arb"]="arabic:ar"
#   ["ces"]="czech:cs"
#   ["cmn"]="mandarin:cjk"
#   ["jpn"]="japanese:cjk"
#   ["kor"]="korean:cjk"
# )

declare -A LANG_MAP=(
  ["arb"]="arb:ar"
  ["ben"]="ben:bn"
  ["ces"]="ces:cs"
  ["cmn"]="zho:cjk"
  ["deu"]="deu:de"
  ["eng"]="eng:en"
  ["fas"]="pes:fa"
  ["fin"]="fin:fi"
  ["fra"]="fra:fr"
  ["hin"]="hin:hi"
  ["ind"]="ind:id"
  ["ita"]="ita:it"
  ["jpn"]="jpn:cjk"
  ["kor"]="kor:cjk"
  ["nld"]="nld:nl"
  ["por"]="por:pt"
  ["rus"]="rus:ru"
  ["spa"]="spa:es"
  ["swh"]="swh:sw"
  ["tel"]="tel:te"
  ["tha"]="tha:th"
  ["yor"]="yor:yo"
)

for docpath in "$DOC_DIR"/fineweb_2_*.json; do
    fname=$(basename "$docpath")
    # extract doc-language code from filename
    doccode="${fname#fineweb_2_}"
    doccode="${doccode%.json}"

    mapping=${LANG_MAP[$doccode]:-}
    if [ -z "$mapping" ]; then
    echo "WARNING: no mapping for docs-lang '$doccode' — skipping"
    printf "\n\n\n ERROR \n\n\n"
    continue
    fi

    query_suffix="${mapping%%:*}"
    analyzer_code="${mapping##*:}"

    # querypath="$QUERY_DIR/generate_query_answer_${query_suffix}_v1.json"
    querypath="$QUERY_DIR/${query_suffix}.jsonl"
    # outpath="$OUT_DIR/generate_query_answer_${query_suffix}_v1.jsonl"
    outpath="$OUT_DIR/${query_suffix}_aya_collection.jsonl"

    if [ ! -f "$querypath" ]; then
    echo "WARNING: query file not found: $querypath — skipping"
    continue
    fi

    indexpath="./index/$query_suffix"

    echo "Processing language '$doccode' → query '$query_suffix' (analyzer: $analyzer_code')"
    echo "  Docs:   $docpath"
    echo "  Queries: $querypath"
    echo "  Output: $outpath"
    echo "  Index path: $indexpath"


    bsub -q normal -n 1 -M 400GB -R "span[ptile=32]" \
    -oo $query_suffix.out \
    -eo $query_suffix.err \
    -J $query_suffix \
    mvn exec:java \
    -Dexec.mainClass="com.ibm.JsonlToBM25" \
    -Dexec.args="\"$docpath\" \"$querypath\" \"$outpath\" \"$indexpath\" \"$analyzer_code\""
    # exit 1
done



# mvn exec:java -Dexec.mainClass="com.ibm.JsonlToBM25" -Dexec.args="/dccstor/sdg/meet/data/fineweb/fineweb_2_hin_small.json /dccstor/retrieve-rerank2/irl/multilingual_syn_ft_data/v1_rm_dup/generate_query_answer_hindi_v1.json /proj/sdg/mulitlingual-granite-r2/data/bm25-mined-hn-lucene/generate_query_answer_hindi_v1.jsonl ./index/hi hi"