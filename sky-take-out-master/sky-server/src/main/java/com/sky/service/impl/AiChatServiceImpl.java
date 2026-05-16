package com.sky.service.impl;

import com.alibaba.dashscope.aigc.generation.Generation;
import com.alibaba.dashscope.aigc.generation.GenerationParam;
import com.alibaba.dashscope.aigc.generation.GenerationResult;
import com.alibaba.dashscope.common.Message;
import com.alibaba.dashscope.common.Role;
import com.sky.service.AiChatService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Arrays;

@Service
@Slf4j
public class AiChatServiceImpl implements AiChatService {
    
    @Value("${sky.ai.api-key}")
    private String apiKey;
    
    private static final String SYSTEM_PROMPT = "你是一家外卖餐厅的智能助手，擅长回答顾客关于菜品、订单、配送等问题。请提供友好、专业的服务。";

    @Override
    public String chat(String question) {
        try {
            Generation gen = new Generation();
            Message systemMsg = Message.builder()
                    .role(Role.SYSTEM.getValue())
                    .content(SYSTEM_PROMPT)
                    .build();
            Message userMsg = Message.builder()
                    .role(Role.USER.getValue())
                    .content(question)
                    .build();
            
            GenerationParam param = GenerationParam.builder()
                    .apiKey(apiKey)
                    .model("qwen-turbo")
                    .messages(Arrays.asList(systemMsg, userMsg))
                    .resultFormat(GenerationParam.ResultFormat.MESSAGE)
                    .build();
            
            GenerationResult result = gen.call(param);
            return result.getOutput().getChoices().get(0).getMessage().getContent();
        } catch (Exception e) {
            log.error("AI 问答失败", e);
            return "抱歉，AI 助手暂时不可用，请稍后再试。";
        }
    }

    @Override
    public String recommendDishes(String preferences) {
        String question = "请根据以下口味偏好推荐菜品：" + preferences;
        return chat(question);
    }

    @Override
    public String orderInquiry(Long orderId) {
        // 这里可以结合实际的订单查询逻辑
        return chat("请查询订单 " + orderId + " 的状态和详细信息");
    }
}
