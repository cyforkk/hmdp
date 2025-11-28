package com.hmdp.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 阿里百炼大模型配置属性（使用 LangChain4j）
 */
@Data
@Component
@ConfigurationProperties(prefix = "ali.dashscope")
public class AliModelProperties {

    /**
     * API Key
     */
    private String apiKey;

    /**
     * 默认模型名称
     * 可选值：qwen-max, qwen-plus, qwen-turbo, qwen-long 等
     */
    private String modelName = "qwen-max";

    /**
     * 温度参数 (0.0-2.0)，值越大输出越随机
     */
    private Float temperature = 0.85f;

    /**
     * Top-P 采样参数 (0.0-1.0)
     */
    private Double topP = 0.8;

    /**
     * 最大生成 token 数
     */
    private Integer maxTokens = 1500;

    /**
     * 请求超时时间（秒）
     */
    private Integer timeout = 60;

    /**
     * 是否启用搜索功能
     */
    private Boolean enableSearch = false;
}
