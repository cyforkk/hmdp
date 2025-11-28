package com.hmdp;

import com.hmdp.service.IAliModelService;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

/**
 * 阿里百炼大模型测试类（基于 LangChain4j）
 *
 * 使用前请先在 application.yaml 中配置你的 API Key
 */
@SpringBootTest
public class AliModelTest {

    @Resource
    private IAliModelService aliModelService;

    /**
     * 测试简单对话
     */
    @Test
    public void testSimpleChat() {
        String prompt = "你好，请用一句话介绍你自己";
        System.out.println("用户: " + prompt);

        String response = aliModelService.chat(prompt);
        System.out.println("AI: " + response);
    }

    /**
     * 测试指定模型
     */
    @Test
    public void testChatWithModel() {
        String prompt = "用一句话介绍Spring Boot";

        // 使用 qwen-turbo 模型（更快）
        String response = aliModelService.chat(prompt, "qwen-turbo");
        System.out.println("AI (turbo): " + response);
    }

    /**
     * 测试多轮对话
     */
    @Test
    public void testChatWithHistory() {
        // 构建历史对话
        List<ChatMessage> messages = new ArrayList<>();

        // 第一轮
        messages.add(new UserMessage("我在学习黑马点评项目"));
        messages.add(new AiMessage("很好！黑马点评是一个基于Redis的项目，可以学到很多实战技术。"));

        // 第二轮
        messages.add(new UserMessage("这个项目用到了哪些Redis数据结构？"));
        messages.add(new AiMessage("主要用到了String、Hash、Set、ZSet、GEO等数据结构。"));

        // 第三轮 - 基于前面的上下文继续提问
        messages.add(new UserMessage("ZSet在项目中具体用在什么场景？"));

        System.out.println("=== 多轮对话测试 ===");
        String response = aliModelService.chatWithHistory(messages);
        System.out.println("AI: " + response);
    }

    /**
     * 测试流式输出
     */
    @Test
    public void testStreamChat() {
        String prompt = "写一首关于春天的诗";
        System.out.println("用户: " + prompt);
        System.out.print("AI: ");

        aliModelService.chatStream(prompt, text -> {
            System.out.print(text);  // 实时打印每个文本片段
        });

        System.out.println("\n[流式输出完成]");

        // 等待一下，确保异步操作完成
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    /**
     * 测试流式多轮对话
     */
    @Test
    public void testStreamChatWithHistory() {
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(new UserMessage("请介绍一下Redis"));

        System.out.println("=== 流式多轮对话测试 ===");
        System.out.print("AI: ");

        aliModelService.chatStreamWithHistory(messages, text -> {
            System.out.print(text);
        });

        System.out.println("\n[流式输出完成]");

        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    /**
     * 测试系统提示词
     */
    @Test
    public void testWithSystemPrompt() {
        List<ChatMessage> messages = new ArrayList<>();

        // 设置系统角色
        messages.add(new SystemMessage(
                "你是一个专业的Redis技术专家，擅长解答Redis相关问题。" +
                        "回答时请：1. 简洁明了 2. 举例说明 3. 指出常见陷阱"
        ));

        // 用户提问
        messages.add(new UserMessage("Redis的缓存穿透如何解决？"));

        System.out.println("=== 系统提示词测试 ===");
        String response = aliModelService.chatWithHistory(messages);
        System.out.println("专家: " + response);
    }

    /**
     * 测试业务场景：技术问答
     */
    @Test
    public void testTechnicalQA() {
        String prompt = "Redis 分布式锁的实现原理是什么？需要注意哪些问题？";
        System.out.println("问题: " + prompt);

        String response = aliModelService.chat(prompt);
        System.out.println("回答: " + response);
    }

    /**
     * 测试业务场景：代码生成
     */
    @Test
    public void testCodeGeneration() {
        String prompt = "用Java写一个简单的Redis工具类，包含基本的get和set方法";
        System.out.println("需求: " + prompt);

        String response = aliModelService.chat(prompt);
        System.out.println("生成的代码:\n" + response);
    }

    /**
     * 测试异常处理
     */
    @Test
    public void testErrorHandling() {
        try {
            // 空消息列表
            List<ChatMessage> emptyMessages = new ArrayList<>();
            String response = aliModelService.chatWithHistory(emptyMessages);
            System.out.println(response);
        } catch (Exception e) {
            System.err.println("捕获到异常: " + e.getMessage());
        }
    }
}
