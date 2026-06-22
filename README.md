# BM25 Hard Negative Mining at Scale Using Lucene

This repository provides a pipeline for **large-scale BM25 hard negative mining** using **Apache Lucene**.

- **BM25 retrieval** is performed entirely on **CPU** using Lucene.
- **Filtering and re-ranking** of mined candidates is performed on **GPU** using the `granite-278m-multilingual` model.

---

## Requirements

### Java and Lucene

You need to install **Apache Lucene**. This codebase was tested with:

- **Lucene version:** 10.3.2  
  https://github.com/apache/lucene/tree/releases/lucene/10.3.2

Make sure a compatible **JDK** is installed (JDK 21 was used).

Set your `JAVA_HOME` environment variable:
```bash
export JAVA_HOME=~/java/JAVA_21/usr/lib/jvm/openlogic-openjdk-21-hotspot
````

Add Java to your `PATH`:

```bash
export PATH="$JAVA_HOME/bin:$PATH"
```

---

### Maven

Install Maven (tested with version 3.9.6) and add it to your `PATH`:

```bash
export PATH=~/java/maven/apache-maven-3.9.6/bin/:$PATH
```

---

## Build Instructions

From the repository root, build the project using:

```bash
mvn clean install
```

---

## Hard Negative Mining with BM25

The main entry point for BM25-based hard negative mining is:

```
JsonlToBM25.java
```

This class performs BM25 retrieval over documents mined from Lakehouse using Lucene. I have already added a lot of language specific analyzers in this function `getAnalyzerForLang`, feel free to import more if any language is missing.

If you want to test whether the mining is being done correctly you can use a sample script in the same folder named `MultilangBM25Demo.java` and replace the `JsonlToBM25` class in `pom.xml` before building the repo again.

---

### Example Command

```bash
mvn exec:java \
  -Dexec.mainClass="com.ibm.JsonlToBM25" \
  -Dexec.args="~/data/fineweb/fineweb_2_hin_small.json \
               ~/multilingual_syn_ft_data/v1_rm_dup/generate_query_answer_hindi_v1.json \
               ~/data/bm25-mined-hn-lucene/generate_query_answer_hindi_v1_small.jsonl \
               ./index/hindi_small \
               hi"
```

---

### Scripted Usage

An example script is provided in `run.sh`.

You need to specify the following paths:

* **`DOC_DIR`**
  Directory containing documents to be indexed by BM25.

* **`QUERY_DIR`**
  Query directory where each file is in **BGE format**, where each line contains:

  * `query`: a string
  * `pos`: a list of string of positive documents

* **`OUT_DIR`**
  Output directory. The output for each file is written in **BGE format**, where each line contains:

  * `query`: a string
  * `pos`: list of string of positive documents
  * `neg`: list of string of mined hard negative documents

---

## Filtering and Re-ranking

After BM25 hard negatives are mined, filtering and re-ranking are performed on GPU using the `granite-278m-multilingual` model.

Use the provided script:

```bash
filter.sh
```

This script applies **positive-score thresholding**, using the **0.95 percentile positive score heuristic**, following the approach used in **NV-Embed**.

---
