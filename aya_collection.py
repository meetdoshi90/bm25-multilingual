import os
import json
from datasets import load_dataset
from argparse import ArgumentParser
from tqdm import tqdm

parser = ArgumentParser()
parser.add_argument("--lang", type=str, help='language selection', required=True)
args = parser.parse_args()
print(args)

# Map the ISO codes to dataset subset names
language_subsets = {
    "arb": "standard_arabic",
    "ben": "bengali",
    "ces": "czech",
    "deu": "german",
    "eng": "english",
    "fin": "finnish",
    "fra": "french",
    "hin": "hindi",
    "ind": "indonesian",
    "ita": "italian",
    "jpn": "japanese",
    "kor": "korean",
    "nld": "dutch",
    "pes": "iranian_persian",
    "por": "portuguese",
    "rus": "russian",
    "swh": "swahili",
    "spa": "spanish",
    "tel": "telugu",
    "tha": "thai",
    "yor": "yoruba",
    "zho": ["chinese", "simplified_chinese", 'traditional_chinese']
}

output_dir = "/proj/sdg/mulitlingual-granite-r2/data/aya-collection/"
# os.makedirs(output_dir, exist_ok=True)

for iso_code, subset in language_subsets.items():
    if not iso_code == args.lang:
        continue
    # Some languages (like Chinese) have multiple subset names
    subset_names = subset if isinstance(subset, list) else [subset]

    # Create a combined output file for this ISO code
    jsonl_path = os.path.join(output_dir, f"{iso_code}.jsonl")
    with open(jsonl_path, "w", encoding="utf-8") as out_file:
        total_written = 0

        for name in subset_names:
            print(f"→ Streaming subset {name} for ISO code {iso_code}")

            # Stream `train` split
            ds = load_dataset(
                "CohereLabs/aya_collection_language_split",
                name,
                split="train",
                streaming=True,
            )

            for example in tqdm(ds):
                # Filter by the ISO language code + length
                if example.get("language") == iso_code and \
                   isinstance(example.get("targets"), str) and \
                   len(example["targets"]) > 20:
                    
                    record = {
                        "query": example.get("inputs"),
                        "pos": [example.get("targets")]
                    }
                    out_file.write(json.dumps(record, ensure_ascii=False) + "\n")
                    total_written += 1

                    # Optional: progress print
                    if total_written % 500000 == 0:
                        print(f"  · {total_written} lines written for {iso_code}")

        print(f"✔ Finished {iso_code}: {total_written} lines → {jsonl_path}\n")
