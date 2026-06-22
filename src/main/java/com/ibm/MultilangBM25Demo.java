package com.ibm;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.hi.HindiAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.TextField;
import org.apache.lucene.document.Field;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.similarities.BM25Similarity;
import org.apache.lucene.store.ByteBuffersDirectory;

public class MultilangBM25Demo {
    public static void main(String[] args) throws Exception {
        Analyzer analyzer = new HindiAnalyzer();
        IndexWriterConfig config = new IndexWriterConfig(analyzer);
        config.setSimilarity(new BM25Similarity());

        ByteBuffersDirectory dir = new ByteBuffersDirectory();
        try (IndexWriter writer = new IndexWriter(dir, config)) {
            String[] docs = {
                "यह एक हिन्दी वाक्य है।",
                "Another English sentence for testing.",
                "एक और हिन्दी दस्तावेज़।",
                "नील आर्मस्ट्रांग चंद्रमा पर सबसे पहले उतरे"
            };
            for (String text : docs) {
                Document doc = new Document();
                doc.add(new TextField("content", text, Field.Store.YES));
                writer.addDocument(doc);
            }
        }
        //mvn clean compile
        //mvn compile exec:java

        try (DirectoryReader reader = DirectoryReader.open(dir)) {
            IndexSearcher searcher = new IndexSearcher(reader);
            searcher.setSimilarity(new BM25Similarity());

            QueryParser parser = new QueryParser("content", analyzer);
            org.apache.lucene.search.Query query = parser.parse("चंद्रमा पर उतरने वाला पहला व्यक्ति");

            TopDocs results = searcher.search(query, 10);
            int hitsCount = searcher.count(query);

            System.out.println("Total hits: " + hitsCount);

            for (ScoreDoc sd : results.scoreDocs) {
                Document d = searcher.storedFields().document(sd.doc);
                System.out.println("Doc: " + d.get("content") + " => score=" + sd.score);
            }
        }
    }
}
