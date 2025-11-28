package com.hmdp.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AI 聊天请求
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiChatRequest {

    /**
     * 用户输入内容
     */
    private String prompt;

    /**
     * 指定模型（可选）
     * 可选值：qwen-max, qwen-plus, qwen-turbo, qwen-long
     */
    private String model;
}
