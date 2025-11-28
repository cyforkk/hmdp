package com.hmdp.service;

import dev.langchain4j.data.message.ChatMessage;

import java.util.List;
import java.util.function.Consumer;

/**
 * 阿里百炼大模型服务接口（基于 LangChain4j）
 */
public interface IAliModelService {

    /**
     * 简单对话
     *
     * @param prompt 用户输入
     * @return AI 回复
     */
    String chat(String prompt);

    /**
     * 指定模型对话
     *
     * @param prompt    用户输入
     * @param modelName 模型名称
     * @return AI 回复
     */
    String chat(String prompt, String modelName);

    /**
     * 多轮对话（带历史上下文）
     *
     * @param messages 历史消息列表
     * @return AI 回复
     */
    String chatWithHistory(List<ChatMessage> messages);

    /**
     * 流式输出对话
     *
     * @param prompt   用户输入
     * @param callback 接收每个增量文本的回调函数
     */
    void chatStream(String prompt, Consumer<String> callback);

    /**
     * 流式输出多轮对话
     *
     * @param messages 历史消息列表
     * @param callback 接收每个增量文本的回调函数
     */
    void chatStreamWithHistory(List<ChatMessage> messages, Consumer<String> callback);
}
