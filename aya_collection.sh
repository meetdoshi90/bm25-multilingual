#!/bin/bash

for lang in arb ben ces deu eng fin fra hin ind ita jpn kor nld pes por rus spa swh tel tha yor zho
do
    bsub -q normal -n 1 -R "span[ptile=1]" -M 200GB \
        -J "${lang}" \
        -oo "$lang.out" \
        -eo "$lang.err" \
        python3 aya_dataset.py --lang $lang
done