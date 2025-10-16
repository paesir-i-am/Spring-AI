package com.example.demo.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ChunkTuningPageController {
  @GetMapping("/chunk-tuning")
  public String chunkTuningPage() {
    return "chunk-tuning";
  }
}

