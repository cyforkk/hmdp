package com.hmdp.controller;

import com.hmdp.dto.AiChatHistoryRequest;
import com.hmdp.dto.AiChatRequest;
import com.hmdp.dto.Result;
import com.hmdp.service.IAliModelService;
import dev.langchain4j.data.message.ChatMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import javax.annotation.Resource;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * AI 聊天控制器（基于 LangChain4j）
 */
@Slf4j
@RestController
@RequestMapping("/ai")
public class AiChatController {

    @Resource
    private IAliModelService aliModelService;

    private final ExecutorService executor = Executors.newCachedThreadPool();

    /**
     * 简单对话
     * POST /ai/chat
     * {
     *   "prompt": "你好，请介绍一下你自己"
     * }
     */
    @PostMapping("/chat")
    public Result chat(@RequestBody AiChatRequest request) {
        try {
            log.info("收到聊天请求: {}", request.getPrompt());

            String response;
            if (request.getModel() != null && !request.getModel().isEmpty()) {
                response = aliModelService.chat(request.getPrompt(), request.getModel());
            } else {
                response = aliModelService.chat(request.getPrompt());
            }

            return Result.ok(response);

        } catch (Exception e) {
            log.error("聊天失败", e);
            return Result.fail("AI 服务异常: " + e.getMessage());
        }
    }

    /**
     * 多轮对话（带历史上下文）
     * POST /ai/chat/history
     * {
     *   "history": [
     *     {"role": "user", "content": "你好"},
     *     {"role": "assistant", "content": "你好！有什么可以帮助你的吗？"}
     *   ],
     *   "prompt": "介绍一下黑马点评项目",
     *   "systemPrompt": "你是一个 Java 技术专家"
     * }
     */
    @PostMapping("/chat/history")
    public Result chatWithHistory(@RequestBody AiChatHistoryRequest request) {
        try {
            log.info("收到多轮对话请求，历史消息数: {}",
                    request.getHistory() != null ? request.getHistory().size() : 0);

            List<ChatMessage> messages = request.toChatMessages();
            String response = aliModelService.chatWithHistory(messages);
            return Result.ok(response);

        } catch (Exception e) {
            log.error("多轮对话失败", e);
            return Result.fail("AI 服务异常: " + e.getMessage());
        }
    }

    /**
     * 流式输出对话（SSE）
     * GET /ai/chat/stream?prompt=介绍一下Spring Boot
     *
     * 前端使用 EventSource 接收：
     * const eventSource = new EventSource('/ai/chat/stream?prompt=你好');
     * eventSource.onmessage = (event) => {
     *   console.log(event.data);
     * };
     */
    @GetMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@RequestParam String prompt) {
        log.info("收到流式对话请求: {}", prompt);

        SseEmitter emitter = new SseEmitter(60000L);  // 60秒超时

        executor.execute(() -> {
            try {
                aliModelService.chatStream(prompt, text -> {
                    try {
                        emitter.send(SseEmitter.event()
                                .data(text)
                                .name("message"));
                    } catch (IOException e) {
                        log.error("发送 SSE 消息失败", e);
                        emitter.completeWithError(e);
                    }
                });

                // 发送完成标记
                emitter.send(SseEmitter.event()
                        .data("[DONE]")
                        .name("done"));
                emitter.complete();
                log.info("流式对话完成");

            } catch (Exception e) {
                log.error("流式对话异常", e);
                emitter.completeWithError(e);
            }
        });

        return emitter;
    }

    /**
     * 流式多轮对话（SSE）
     * POST /ai/chat/stream/history
     */
    @PostMapping(value = "/chat/stream/history", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStreamWithHistory(@RequestBody AiChatHistoryRequest request) {
        log.info("收到流式多轮对话请求，历史消息数: {}",
                request.getHistory() != null ? request.getHistory().size() : 0);

        SseEmitter emitter = new SseEmitter(60000L);

        executor.execute(() -> {
            try {
                List<ChatMessage> messages = request.toChatMessages();

                aliModelService.chatStreamWithHistory(messages, text -> {
                    try {
                        emitter.send(SseEmitter.event()
                                .data(text)
                                .name("message"));
                    } catch (IOException e) {
                        log.error("发送 SSE 消息失败", e);
                        emitter.completeWithError(e);
                    }
                });

                emitter.send(SseEmitter.event()
                        .data("[DONE]")
                        .name("done"));
                emitter.complete();
                log.info("流式多轮对话完成");

            } catch (Exception e) {
                log.error("流式多轮对话异常", e);
                emitter.completeWithError(e);
            }
        });

        return emitter;
    }

    /**
     * 测试接口 - 快速验证 AI 服务是否正常
     * GET /ai/test?text=你好
     */
    @GetMapping("/test")
    public Result test(@RequestParam(defaultValue = "你好，请介绍一下你自己") String text) {
        try {
            String response = aliModelService.chat(text);
            return Result.ok(response);
        } catch (Exception e) {
            log.error("测试失败", e);
            return Result.fail("AI 服务异常: " + e.getMessage());
        }
    }
}
