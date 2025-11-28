package com.hmdp.service.impl;

import com.hmdp.config.AliModelProperties;
import com.hmdp.service.IAliModelService;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.model.StreamingResponseHandler;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.StreamingChatLanguageModel;
import dev.langchain4j.model.dashscope.QwenChatModel;
import dev.langchain4j.model.dashscope.QwenStreamingChatModel;
import dev.langchain4j.model.output.Response;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * 阿里百炼大模型服务实现类（基于 LangChain4j）
 */
@Slf4j
@Service
public class AliModelServiceImpl implements IAliModelService {

    @Resource
    private AliModelProperties properties;

    private ChatLanguageModel chatModel;
    private StreamingChatLanguageModel streamingChatModel;

    /**
     * 初始化模型
     */
    @PostConstruct
    public void init() {
        log.info("初始化阿里百炼大模型，使用 LangChain4j，模型：{}", properties.getModelName());

        // 初始化同步模型
        chatModel = QwenChatModel.builder()
                .apiKey(properties.getApiKey())
                .modelName(properties.getModelName())
                .temperature(properties.getTemperature())
                .topP(properties.getTopP())
                .maxTokens(properties.getMaxTokens())
                .enableSearch(properties.getEnableSearch())
                .build();

        // 初始化流式模型
        streamingChatModel = QwenStreamingChatModel.builder()
                .apiKey(properties.getApiKey())
                .modelName(properties.getModelName())
                .temperature(properties.getTemperature())
                .topP(properties.getTopP())
                .maxTokens(properties.getMaxTokens())
                .enableSearch(properties.getEnableSearch())
                .build();

        log.info("阿里百炼大模型初始化完成");
    }

    @Override
    public String chat(String prompt) {
        return chat(prompt, properties.getModelName());
    }

    @Override
    public String chat(String prompt, String modelName) {
        try {
            log.info("调用阿里大模型，model={}, prompt={}", modelName, prompt);

            // 如果指定的模型与当前模型不同，创建新的模型实例
            ChatLanguageModel model = chatModel;
            if (!modelName.equals(properties.getModelName())) {
                model = QwenChatModel.builder()
                        .apiKey(properties.getApiKey())
                        .modelName(modelName)
                        .temperature(properties.getTemperature())
                        .topP(properties.getTopP())
                        .maxTokens(properties.getMaxTokens())
                        .enableSearch(properties.getEnableSearch())
                        .build();
            }

            String response = model.generate(prompt);
            log.info("模型响应: {}", response);
            return response;

        } catch (Exception e) {
            log.error("调用阿里大模型失败", e);
            throw new RuntimeException("AI 服务调用失败: " + e.getMessage());
        }
    }

    @Override
    public String chatWithHistory(List<ChatMessage> messages) {
        try {
            log.info("多轮对话，历史消息数={}", messages != null ? messages.size() : 0);

            if (messages == null || messages.isEmpty()) {
                throw new IllegalArgumentException("消息列表不能为空");
            }

            String response = chatModel.generate(messages).content().text();
            log.info("模型响应: {}", response);
            return response;

        } catch (Exception e) {
            log.error("多轮对话失败", e);
            throw new RuntimeException("AI 服务调用失败: " + e.getMessage());
        }
    }

    @Override
    public void chatStream(String prompt, Consumer<String> callback) {
        try {
            log.info("流式对话，prompt={}", prompt);

            CompletableFuture<Void> future = new CompletableFuture<>();

            streamingChatModel.generate(prompt, new StreamingResponseHandler<dev.langchain4j.data.message.AiMessage>() {
                @Override
                public void onNext(String token) {
                    // 接收每个增量 token
                    if (token != null && !token.isEmpty()) {
                        callback.accept(token);
                    }
                }

                @Override
                public void onComplete(Response<dev.langchain4j.data.message.AiMessage> response) {
                    // 流式输出完成
                    log.info("流式对话完成");
                    future.complete(null);
                }

                @Override
                public void onError(Throwable error) {
                    // 发生错误
                    log.error("流式对话失败", error);
                    future.completeExceptionally(error);
                }
            });

            // 等待流式输出完成
            future.join();

        } catch (Exception e) {
            log.error("流式对话失败", e);
            throw new RuntimeException("AI 服务调用失败: " + e.getMessage());
        }
    }

    @Override
    public void chatStreamWithHistory(List<ChatMessage> messages, Consumer<String> callback) {
        try {
            log.info("流式多轮对话，历史消息数={}", messages != null ? messages.size() : 0);

            if (messages == null || messages.isEmpty()) {
                throw new IllegalArgumentException("消息列表不能为空");
            }

            CompletableFuture<Void> future = new CompletableFuture<>();

            streamingChatModel.generate(messages, new StreamingResponseHandler<dev.langchain4j.data.message.AiMessage>() {
                @Override
                public void onNext(String token) {
                    if (token != null && !token.isEmpty()) {
                        callback.accept(token);
                    }
                }

                @Override
                public void onComplete(Response<dev.langchain4j.data.message.AiMessage> response) {
                    log.info("流式多轮对话完成");
                    future.complete(null);
                }

                @Override
                public void onError(Throwable error) {
                    log.error("流式多轮对话失败", error);
                    future.completeExceptionally(error);
                }
            });

            // 等待流式输出完成
            future.join();

        } catch (Exception e) {
            log.error("流式多轮对话失败", e);
            throw new RuntimeException("AI 服务调用失败: " + e.getMessage());
        }
    }
}
