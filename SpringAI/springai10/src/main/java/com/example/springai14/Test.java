package com.example.springai14;

/*
 * Description    :
 * ProjectName    : springai10
 * PackageName    : com.example.springai14
 * FileName       : Test
 * Author         : paesir
 * Date           : 25. 8. 10.
 * ===========================================================
 * DATE                  AUTHOR       NOTE
 * -----------------------------------------------------------
 * 25. 8. 10.오후 2:15  paesir      최초 생성
 */


public class Test {
  public static void main(String[] args) {
    double[] a = {1, 2, 3};
    //double[] a = {4, 5, 6};
    double[] b = {3, 1, 2};
    double dot = 0.0, normA = 0.0, normB = 0.0;
    for (int i = 0; i < a.length; i++) {
      dot += a[i] * b[i];
      normA += a[i] * a[i];
      normB += b[i] * b[i];
    }
    double cosineSimilarity = dot / (Math.sqrt(normA) * Math.sqrt(normB));
    double cosineDistance = 1 - cosineSimilarity;
    System.out.println("Cosine Similarity: " + cosineSimilarity);
    System.out.println("Cosine Distance: " + cosineDistance);
  }
}
