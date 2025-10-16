package com.example.demo.controller;

import com.example.demo.service.ChunkTuningService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/ai/chunk-tuning")
public class ChunkTuningApiController {

  @Autowired
  private ChunkTuningService service;

  @PostMapping(value = "/etl-path", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = MediaType.TEXT_PLAIN_VALUE)
  public String etlFromPath(
      @RequestParam("path") String path,
      @RequestParam("source") String source,
      @RequestParam(value = "chunkSize", defaultValue = "200") int chunkSize,
      @RequestParam(value = "minChunkSizeChars", defaultValue = "100") int minChunkSizeChars
  ) throws Exception {
    int chunks = service.etlFromPath(path, source, chunkSize, minChunkSizeChars);
    return "경로 기반 PDF ETL 완료 | chunks=" + chunks;
  }

  @PostMapping(value = "/sweep", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = MediaType.TEXT_PLAIN_VALUE)
  public String sweep(
      @RequestParam("path") String path,
      @RequestParam("source") String source,
      @RequestParam("question") String question,
      @RequestParam(value = "score", defaultValue = "0.0") double score,
      @RequestParam(value = "chunkSizes", defaultValue = "200,400,600") String chunkSizesCsv,
      @RequestParam(value = "minChunkSizes", defaultValue = "80,120,160") String minChunkSizesCsv
  ) throws Exception {
    return service.sweep(path, source, question, score, chunkSizesCsv, minChunkSizesCsv);
  }
}

