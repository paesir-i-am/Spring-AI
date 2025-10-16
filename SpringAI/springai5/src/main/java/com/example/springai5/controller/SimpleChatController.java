package com.example.springai5.controller;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.model.ApiKey;

import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/chat")
public class SimpleChatController {

    private final ChatModel openaiModel;
    private final ChatModel groqModel;

    public SimpleChatController(
            ChatModel openaiModel,  // Spring AI가 자동으로 주입
            @Value("${groq.api-key}") String groqApiKey) {

        this.openaiModel = openaiModel;

        OpenAiApi groqApi = OpenAiApi.builder()
                .baseUrl("https://api.groq.com/openai")
                .apiKey(groqApiKey)
                .build();

        OpenAiChatOptions chatOptions = OpenAiChatOptions.builder()
                .model("llama3-70b-8192")
                .temperature(0.7)
                .build();

        groqModel = OpenAiChatModel.builder()
                .openAiApi(groqApi)
                .defaultOptions(chatOptions)
                .build();
    }

    @GetMapping("/openai")
    public String chatOpenAI(@RequestParam String message) {
        return openaiModel.call(message);
    }

    @GetMapping("/groq")
    public String chatGroq(@RequestParam String message) {
        return groqModel.call(message);
    }

    @GetMapping("/test")
    public String test() {
        return "Spring AI 연동 성공!";
    }
}

