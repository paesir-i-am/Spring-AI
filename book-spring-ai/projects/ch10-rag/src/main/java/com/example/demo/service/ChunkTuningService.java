package com.example.demo.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentReader;
import org.springframework.ai.document.DocumentTransformer;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class ChunkTuningService {

  @Autowired private VectorStore vectorStore;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private RagService2 ragService2;

  public void clearVectorStore() {
    jdbcTemplate.update("TRUNCATE TABLE vector_store");
  }

  public int etlFromPath(String filePath, String source, int chunkSize, int minChunkSizeChars) throws IOException {
    Resource resource = new FileSystemResource(filePath);
    List<Document> documents = readWithFallback(resource);
    for (Document d : documents) d.getMetadata().put("source", source);
    DocumentTransformer transformer = new TokenTextSplitter(chunkSize, minChunkSizeChars, 5, 10000, true);
    List<Document> transformed = transformer.apply(documents);
    vectorStore.add(transformed);
    return transformed != null ? transformed.size() : 0;
  }

  public String sweep(String path, String source, String question, double score, String chunkSizesCsv, String minChunkSizesCsv) throws IOException {
    List<Integer> chunkSizes = parseCsvInts(chunkSizesCsv);
    List<Integer> minSizes = parseCsvInts(minChunkSizesCsv);

    StringBuilder report = new StringBuilder();
    report.append("[RAG 청크 스윕 실행]\n");
    report.append(String.format(Locale.US, "path=%s\nsource=%s\nquestion=%s\n\n", path, source, question));

    int combos = 0;
    for (int c : chunkSizes) {
      for (int m : minSizes) {
        combos++;
        clearVectorStore();
        long t0 = System.currentTimeMillis();
        int chunks = etlFromPath(path, source, c, m);
        long t1 = System.currentTimeMillis();
        String answer = ragService2.chatWithMultiQuery(question, score, source);
        long t2 = System.currentTimeMillis();
        int ansTokens = approxTokenCount(answer);
        report.append(String.format(Locale.US,
            "chunk=%d min=%d | chunks=%d | etlMs=%d | qaMs=%d | ansTokens=%d\n미리보기: %s\n\n",
            c, m, chunks, (t1 - t0), (t2 - t1), ansTokens,
            answer == null ? "(null)" : answer.replaceAll("\n", " ").substring(0, Math.min(answer.length(), 300))
        ));
      }
    }
    report.append("총 조합: ").append(combos).append("\n");
    report.append("권장: 정답 여부는 화면에서 정성평가, 지연/토큰은 수치로 함께 고려.\n");
    return report.toString();
  }

  private List<Document> readWithFallback(Resource resource) throws IOException {
    try {
      DocumentReader reader = new PagePdfDocumentReader(resource);
      return reader.read();
    } catch (RuntimeException ex) {
      DocumentReader reader = new TikaDocumentReader(resource);
      return reader.read();
    }
  }

  private static List<Integer> parseCsvInts(String csv) {
    List<Integer> out = new ArrayList<>();
    if (csv == null || csv.isBlank()) return out;
    for (String s : csv.split(",")) {
      if (!s.isBlank()) out.add(Integer.parseInt(s.trim()));
    }
    return out;
  }

  private static int approxTokenCount(String text) {
    if (text == null || text.isBlank()) return 0;
    return Math.max(1, text.trim().split("\\s+").length);
  }
}

