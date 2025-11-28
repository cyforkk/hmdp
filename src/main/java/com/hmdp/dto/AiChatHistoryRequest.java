package com.hmdp.dto;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 多轮对话请求（基于 LangChain4j）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiChatHistoryRequest {

    /**
     * 历史消息列表
     */
    private List<MessageDTO> history;

    /**
     * 新的用户输入
     */
    private String prompt;

    /**
     * 系统提示词（可选）
     */
    private String systemPrompt;

    /**
     * 转换为 LangChain4j 的 ChatMessage 列表
     */
    public List<ChatMessage> toChatMessages() {
        List<ChatMessage> messages = new java.util.ArrayList<>();

        // 添加系统消息（如果有）
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            messages.add(new SystemMessage(systemPrompt));
        }

        // 添加历史消息
        if (history != null && !history.isEmpty()) {
            messages.addAll(history.stream()
                    .map(MessageDTO::toChatMessage)
                    .collect(Collectors.toList()));
        }

        // 添加新的用户输入
        if (prompt != null && !prompt.isEmpty()) {
            messages.add(new UserMessage(prompt));
        }

        return messages;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MessageDTO {
        /**
         * 角色：system, user, assistant
         */
        private String role;

        /**
         * 消息内容
         */
        private String content;

        /**
         * 转换为 LangChain4j 的 ChatMessage 对象
         */
        public ChatMessage toChatMessage() {
            if ("system".equalsIgnoreCase(role)) {
                return new SystemMessage(content);
            } else if ("assistant".equalsIgnoreCase(role) || "ai".equalsIgnoreCase(role)) {
                return new AiMessage(content);
            } else {
                return new UserMessage(content);
            }
        }
    }
}
