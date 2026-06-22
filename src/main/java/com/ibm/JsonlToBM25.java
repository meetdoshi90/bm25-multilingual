package com.ibm;

import me.tongfei.progressbar.ProgressBar;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.ar.ArabicAnalyzer;
import org.apache.lucene.analysis.bn.BengaliAnalyzer;
import org.apache.lucene.analysis.th.ThaiAnalyzer;
import org.apache.lucene.analysis.ru.RussianAnalyzer;
import org.apache.lucene.analysis.fa.PersianAnalyzer;
import org.apache.lucene.analysis.fi.FinnishAnalyzer;
import org.apache.lucene.analysis.id.IndonesianAnalyzer;
import org.apache.lucene.analysis.te.TeluguAnalyzer;
import org.apache.lucene.analysis.da.DanishAnalyzer;
import org.apache.lucene.analysis.sv.SwedishAnalyzer;
import org.apache.lucene.analysis.cz.CzechAnalyzer;
import org.apache.lucene.analysis.nl.DutchAnalyzer;
import org.apache.lucene.analysis.de.GermanAnalyzer;
import org.apache.lucene.analysis.fr.FrenchAnalyzer;
import org.apache.lucene.analysis.hi.HindiAnalyzer;
import org.apache.lucene.analysis.it.ItalianAnalyzer;
import org.apache.lucene.analysis.cjk.CJKAnalyzer;
import org.apache.lucene.analysis.pt.PortugueseAnalyzer;
import org.apache.lucene.analysis.es.SpanishAnalyzer;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.TextField;
import org.apache.lucene.document.Field;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.search.CollectorManager;
import org.apache.lucene.search.TopScoreDocCollectorManager;
import org.apache.lucene.search.TopScoreDocCollector;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.similarities.BM25Similarity;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.apache.lucene.store.FSDirectory;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class JsonlToBM25 {
    public static Analyzer getAnalyzerForLang(String langCode) {
        if (langCode == null) {
            return new StandardAnalyzer();
        }
        switch (langCode.toLowerCase()) {
            case "hi": return new HindiAnalyzer();
            case "bn": return new BengaliAnalyzer();
            case "th": return new ThaiAnalyzer();
            case "ru": return new RussianAnalyzer();
            case "fa": return new PersianAnalyzer();
            case "fi": return new FinnishAnalyzer();
            case "id": return new IndonesianAnalyzer();
            case "te": return new TeluguAnalyzer();
            case "da": return new DanishAnalyzer();
            case "sv": return new SwedishAnalyzer();
            case "mr": return new HindiAnalyzer(); // hindi analyzer for marathi
            case "fr": return new FrenchAnalyzer();
            case "de": return new GermanAnalyzer();
            case "es": return new SpanishAnalyzer();
            case "nl": return new DutchAnalyzer();
            case "it": return new ItalianAnalyzer();
            case "pt": return new PortugueseAnalyzer();
            case "ar": return new ArabicAnalyzer();
            case "cz": case "cs": return new CzechAnalyzer();
            case "cjk": return new CJKAnalyzer();  // for CJK / Asian languages
            default:
                return new StandardAnalyzer();
        }
    }

    public static double similarity(String s1, String s2) {
        String[] a1 = s1.toLowerCase().split("\\s+");
        String[] a2 = s2.toLowerCase().split("\\s+");
        Set<String> set1 = new HashSet<>(Arrays.asList(a1));
        Set<String> set2 = new HashSet<>(Arrays.asList(a2));
        Set<String> intersection = new HashSet<>(set1);
        intersection.retainAll(set2);
        int inter = intersection.size();
        int union = new HashSet<>(set1).size() + new HashSet<>(set2).size() - inter;
        if (union == 0) return 0;
        return (double) inter / union;
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 5) {
            System.err.println("Usage: java com.ibm.JsonlToBM25 <docs_jsonl> <queries_jsonl> <output_jsonl> <index_path> <langCode>");
            System.exit(1);
        }
        String docsPath = args[0];
        String queriesPath = args[1];
        String outputPath = args[2];
        String indexDirPathFromArgs = args[3];
        String langCode = args[4];

        ObjectMapper mapper = new ObjectMapper();

        System.out.println("Using langcode: " + langCode);
        Analyzer analyzer = getAnalyzerForLang(langCode);
        // ByteBuffersDirectory dir = new ByteBuffersDirectory();
        Path indexPath = Paths.get(indexDirPathFromArgs);
        FSDirectory dir = FSDirectory.open(indexPath);
        IndexWriterConfig iwc = new IndexWriterConfig(analyzer);
        iwc.setSimilarity(new BM25Similarity());
        // iwc.setRAMBufferSizeMB(256.0);  // e.g. 256 MB

        // Indexing
        try (IndexWriter writer = new IndexWriter(dir, iwc);
             BufferedReader docReader = Files.newBufferedReader(Paths.get(docsPath))) {

            long totalDocs = Files.lines(Paths.get(docsPath)).count();
            try (ProgressBar pb = new ProgressBar("Indexing docs", totalDocs)) {
                String line;
                while ((line = docReader.readLine()) != null) {
                    pb.step();
                    if (line.trim().isEmpty()) continue;
                    JsonNode obj = mapper.readTree(line);
                    JsonNode textNode = obj.get("text");
                    if (textNode == null) continue;
                    String text = textNode.asText();

                    Document luceneDoc = new Document();
                    luceneDoc.add(new TextField("content", text, Field.Store.YES));
                    writer.addDocument(luceneDoc);
                }
            }
        }

        // Searching
        DirectoryReader reader = DirectoryReader.open(dir);
        List<LeafReaderContext> leaves = reader.leaves();
        System.out.println("Number of segments = " + leaves.size());

        for (int i = 0; i < leaves.size(); i++) {
            System.out.println("Segment " + i + ": " + leaves.get(i).reader().toString());
        }
        int numThreads = Math.min(leaves.size(), 32);
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        System.out.println("Using " + numThreads + " threads for search");
        IndexSearcher searcher = new IndexSearcher(reader, executor);
        searcher.setSimilarity(new BM25Similarity());
        QueryParser parser = new QueryParser("content", analyzer);
        final double THRESHOLD = 0.95; // Similarity threshold to remove positive if retrieved in the negative 
        int availableCores = Runtime.getRuntime().availableProcessors();
        int queryWorkers = Math.min(Math.min(availableCores, Math.max(1, leaves.size())), 32);
        System.out.println("Parallelizing across queries with " + queryWorkers + " worker threads.");
        ExecutorService queryPool = Executors.newFixedThreadPool(queryWorkers);
        
        // long totalQueries = Files.lines(Paths.get(queriesPath)).count();
        final long MAX_QUERIES = 10_000_000L;
        long totalQueries = Math.min(
            MAX_QUERIES,
            Files.lines(Paths.get(queriesPath)).count()
        );
        long submitted = 0;

        // Use a thread-safe counter for errors if you want to track
        final Object writeLock = new Object();    // lock for writing + progress update

        try (ProgressBar pbq = new ProgressBar("Processing queries", totalQueries);
            BufferedReader queryReader = Files.newBufferedReader(Paths.get(queriesPath));
            BufferedWriter out = Files.newBufferedWriter(Paths.get(outputPath))) {

            String qline;
            while ((qline = queryReader.readLine()) != null) {


                if (submitted >= MAX_QUERIES) {
                    break;
                }
                submitted++;
                final String line = qline;
                // submit task for each query line
                queryPool.submit(() -> {
                    try {
                        if (line.trim().isEmpty()) return;

                        // Parse into JSON
                        ObjectNode qobj = (ObjectNode) mapper.readTree(line);
                        String queryText = qobj.has("query") ? qobj.get("query").asText() : null;
                        if (queryText == null) return;

                        // get positive doc string (first pos entry) - same as before
                        String posDoc = null;
                        if (qobj.has("pos")) {
                            JsonNode posNode = qobj.get("pos");
                            if (posNode.isArray() && posNode.size() > 0) {
                                posDoc = posNode.get(0).asText();
                            }
                        }

                        // QueryParser is NOT thread-safe -> create per task
                        QueryParser localParser = new QueryParser("content", analyzer);
                        org.apache.lucene.search.Query luceneQuery =
                            localParser.parse(QueryParser.escape(queryText));

                        // Create a CollectorManager per query (recommended for parallel collection)
                        CollectorManager<TopScoreDocCollector, TopDocs> mgr = new TopScoreDocCollectorManager(3, null, Integer.MAX_VALUE);

                        // Perform the search (searcher is shared and was created with an Executor)
                        TopDocs hits = searcher.search(luceneQuery, mgr);

                        List<String> neg = new ArrayList<>();
                        for (ScoreDoc sd : hits.scoreDocs) {
                            Document d = searcher.storedFields().document(sd.doc); // consider optimizing with docValues if hot path
                            String content = d.get("content");
                            boolean accept = true;
                            if (posDoc != null) {
                                double sim = similarity(content, posDoc);
                                if (sim >= THRESHOLD) accept = false;
                            }
                            if (accept) neg.add(content);
                        }
                        qobj.set("neg", mapper.valueToTree(neg));

                        // Safely write output line and update progress bar (single synchronized block)
                        synchronized (writeLock) {
                            out.write(mapper.writeValueAsString(qobj));
                            out.newLine();
                            pbq.step();
                        }
                    } catch (Exception e) {
                        // handle per-task exception: log or collect
                        System.err.println("Error processing query line: " + e.getMessage());
                        e.printStackTrace();
                        // optionally increment progress anyway under lock
                        synchronized (writeLock) {
                            pbq.step();
                        }
                    }
                });
            }

            // all tasks submitted; shutdown and await termination
            queryPool.shutdown();
            // wait until all tasks finish (choose a generous timeout)
            boolean finished = queryPool.awaitTermination(6, java.util.concurrent.TimeUnit.HOURS); 
            // wait 6 hours before terminating
            if (!finished) {
                System.err.println("Query pool did not finish within timeout; forcing shutdown.");
                queryPool.shutdownNow();
            }
        }

        reader.close();
        dir.close();
        System.out.println("Done. Output written to: " + outputPath);
    }
}

// mvn exec:java -Dexec.mainClass="com.ibm.JsonlToBM25" -Dexec.args="/dccstor/sdg/meet/data/fineweb/fineweb_2_hin_small.json /dccstor/retrieve-rerank2/irl/multilingual_syn_ft_data/v1_rm_dup/generate_query_answer_hindi_v1.json /proj/sdg/mulitlingual-granite-r2/data/bm25-mined-hn-lucene/generate_query_answer_hindi_v1_small.jsonl ./index/hindi_small hi"
