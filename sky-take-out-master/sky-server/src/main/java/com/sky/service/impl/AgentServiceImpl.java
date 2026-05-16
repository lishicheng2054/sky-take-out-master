package com.sky.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.sky.agent.AgentToolFunctions;
import com.sky.context.BaseContext;
import com.sky.dto.AgentChatDTO;
import com.sky.service.AgentService;
import com.sky.vo.AgentChatVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class AgentServiceImpl implements AgentService {

    @Value("${sky.ai.api-key}")
    private String apiKey;

    @Value("${sky.ai.base-url:https://api.deepseek.com}")
    private String baseUrl;

    @Value("${sky.ai.model:deepseek-chat}")
    private String model;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private AgentToolFunctions toolFunctions;

    private final RestTemplate restTemplate = new RestTemplate();

    private static final String SESSION_KEY_PREFIX = "agent:session:";
    private static final int SESSION_TTL_MINUTES = 30;
    private static final int MAX_HISTORY_MESSAGES = 20;

    private static final String SYSTEM_PROMPT =
            "你是苍穹外卖的智能点餐助手。你可以帮用户查询菜品和套餐、管理购物车、下单、查询和取消订单。" +
            "请用友好、简洁的语言回复用户。" +
            "查询菜品调用 queryDish；查询套餐调用 querySetmeal；" +
            "加菜品到购物车调用 addToCart；加套餐到购物车调用 addSetmealToCart；" +
            "查看购物车调用 showCart；清空购物车调用 cleanCart；" +
            "下单调用 placeOrder；取消订单调用 cancelOrder；查询订单调用 queryOrder。";

    private static final JSONArray TOOLS = JSON.parseArray("[" +
        "{\"type\":\"function\",\"function\":{\"name\":\"queryDish\",\"description\":\"查询菜品列表，可按关键词筛选\",\"parameters\":{\"type\":\"object\",\"properties\":{\"keyword\":{\"type\":\"string\",\"description\":\"菜品名称关键词，为空则查全部\"}},\"required\":[]}}}," +
        "{\"type\":\"function\",\"function\":{\"name\":\"querySetmeal\",\"description\":\"查询套餐列表，可按关键词筛选\",\"parameters\":{\"type\":\"object\",\"properties\":{\"keyword\":{\"type\":\"string\",\"description\":\"套餐名称关键词，为空则查全部\"}},\"required\":[]}}}," +
        "{\"type\":\"function\",\"function\":{\"name\":\"showCart\",\"description\":\"查看当前购物车内容\",\"parameters\":{\"type\":\"object\",\"properties\":{}}}}," +
        "{\"type\":\"function\",\"function\":{\"name\":\"cleanCart\",\"description\":\"清空购物车\",\"parameters\":{\"type\":\"object\",\"properties\":{}}}}," +
        "{\"type\":\"function\",\"function\":{\"name\":\"addToCart\",\"description\":\"将指定菜品加入购物车\",\"parameters\":{\"type\":\"object\",\"properties\":{\"dishName\":{\"type\":\"string\",\"description\":\"菜品名称\"}},\"required\":[\"dishName\"]}}}," +
        "{\"type\":\"function\",\"function\":{\"name\":\"addSetmealToCart\",\"description\":\"将指定套餐加入购物车\",\"parameters\":{\"type\":\"object\",\"properties\":{\"setmealName\":{\"type\":\"string\",\"description\":\"套餐名称\"}},\"required\":[\"setmealName\"]}}}," +
        "{\"type\":\"function\",\"function\":{\"name\":\"placeOrder\",\"description\":\"将购物车中的商品提交下单\",\"parameters\":{\"type\":\"object\",\"properties\":{\"remark\":{\"type\":\"string\",\"description\":\"订单备注，可为空\"}},\"required\":[]}}}," +
        "{\"type\":\"function\",\"function\":{\"name\":\"cancelOrder\",\"description\":\"取消指定订单\",\"parameters\":{\"type\":\"object\",\"properties\":{\"orderId\":{\"type\":\"integer\",\"description\":\"订单ID\"}},\"required\":[\"orderId\"]}}}," +
        "{\"type\":\"function\",\"function\":{\"name\":\"queryOrder\",\"description\":\"查询当前用户最近的订单列表\",\"parameters\":{\"type\":\"object\",\"properties\":{}}}}" +
    "]");

    @Override
    public AgentChatVO chat(AgentChatDTO dto) {
        String sessionId = dto.getSessionId();
        if (sessionId == null || sessionId.trim().isEmpty()) {
            sessionId = UUID.randomUUID().toString();
        }

        Long userId = BaseContext.getCurrentId();
        String redisKey = SESSION_KEY_PREFIX + (userId != null ? userId : sessionId);

        List<JSONObject> history = loadHistory(redisKey);

        // 添加用户消息
        JSONObject userMsg = new JSONObject();
        userMsg.put("role", "user");
        userMsg.put("content", dto.getMessage());
        history.add(userMsg);

        List<AgentChatVO.ToolCallVO> toolCallResults = new ArrayList<>();
        String finalReply;

        try {
            // 第一次调用
            JSONObject response = callAI(history, true);
            JSONObject choice = response.getJSONArray("choices").getJSONObject(0);
            JSONObject assistantMsg = choice.getJSONObject("message");
            String finishReason = choice.getString("finish_reason");

            if ("tool_calls".equals(finishReason) && assistantMsg.containsKey("tool_calls")) {
                history.add(assistantMsg);
                JSONArray toolCalls = assistantMsg.getJSONArray("tool_calls");

                for (int i = 0; i < toolCalls.size(); i++) {
                    JSONObject tc = toolCalls.getJSONObject(i);
                    String toolCallId = tc.getString("id");
                    String toolName = tc.getJSONObject("function").getString("name");
                    String argsStr = tc.getJSONObject("function").getString("arguments");

                    String toolResult = executeTool(toolName, argsStr);
                    toolCallResults.add(AgentChatVO.ToolCallVO.builder()
                            .toolName(toolName)
                            .args(argsStr)
                            .result(toolResult)
                            .build());

                    JSONObject toolResultMsg = new JSONObject();
                    toolResultMsg.put("role", "tool");
                    toolResultMsg.put("tool_call_id", toolCallId);
                    toolResultMsg.put("content", toolResult);
                    history.add(toolResultMsg);
                }

                // 第二次调用获取最终回复
                JSONObject finalResponse = callAI(history, false);
                finalReply = finalResponse.getJSONArray("choices")
                        .getJSONObject(0).getJSONObject("message").getString("content");

                JSONObject finalAssistantMsg = new JSONObject();
                finalAssistantMsg.put("role", "assistant");
                finalAssistantMsg.put("content", finalReply);
                history.add(finalAssistantMsg);
            } else {
                finalReply = assistantMsg.getString("content");
                JSONObject savedMsg = new JSONObject();
                savedMsg.put("role", "assistant");
                savedMsg.put("content", finalReply);
                history.add(savedMsg);
            }
        } catch (Exception e) {
            log.error("Agent 调用失败", e);
            finalReply = "抱歉，服务暂时不可用，请稍后再试。";
        }

        saveHistory(redisKey, history);

        return AgentChatVO.builder()
                .sessionId(sessionId)
                .reply(finalReply)
                .toolCalls(toolCallResults)
                .build();
    }

    private JSONObject callAI(List<JSONObject> history, boolean withTools) {
        // 构建完整消息列表（加 system prompt）
        JSONArray messages = new JSONArray();
        JSONObject systemMsg = new JSONObject();
        systemMsg.put("role", "system");
        systemMsg.put("content", SYSTEM_PROMPT);
        messages.add(systemMsg);
        messages.addAll(history);

        JSONObject body = new JSONObject();
        body.put("model", model);
        body.put("messages", messages);
        if (withTools) {
            body.put("tools", TOOLS);
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);

        HttpEntity<String> entity = new HttpEntity<>(body.toJSONString(), headers);
        ResponseEntity<String> response = restTemplate.exchange(
                baseUrl + "/v1/chat/completions",
                HttpMethod.POST,
                entity,
                String.class
        );

        return JSON.parseObject(response.getBody());
    }

    private String executeTool(String toolName, String argsStr) {
        try {
            JSONObject args = argsStr != null && !argsStr.isEmpty()
                    ? JSON.parseObject(argsStr) : new JSONObject();
            switch (toolName) {
                case "queryDish":
                    return toolFunctions.queryDish(args.getString("keyword"));
                case "querySetmeal":
                    return toolFunctions.querySetmeal(args.getString("keyword"));
                case "showCart":
                    return toolFunctions.showCart();
                case "cleanCart":
                    return toolFunctions.cleanCart();
                case "addToCart":
                    return toolFunctions.addToCart(args.getString("dishName"));
                case "addSetmealToCart":
                    return toolFunctions.addSetmealToCart(args.getString("setmealName"));
                case "placeOrder":
                    return toolFunctions.placeOrder(args.getString("remark"));
                case "cancelOrder":
                    return toolFunctions.cancelOrder(args.getLong("orderId"));
                case "queryOrder":
                    return toolFunctions.queryOrder();
                default:
                    return "未知工具：" + toolName;
            }
        } catch (Exception e) {
            log.error("执行工具 {} 失败", toolName, e);
            return "工具执行失败：" + e.getMessage();
        }
    }

    private List<JSONObject> loadHistory(String redisKey) {
        try {
            String json = redisTemplate.opsForValue().get(redisKey);
            if (json == null || json.isEmpty()) return new ArrayList<>();
            JSONArray arr = JSON.parseArray(json);
            List<JSONObject> list = new ArrayList<>();
            for (int i = 0; i < arr.size(); i++) {
                list.add(arr.getJSONObject(i));
            }
            return list;
        } catch (Exception e) {
            log.warn("加载会话历史失败", e);
            return new ArrayList<>();
        }
    }

    private void saveHistory(String redisKey, List<JSONObject> messages) {
        try {
            List<JSONObject> toSave = messages;
            if (messages.size() > MAX_HISTORY_MESSAGES) {
                toSave = messages.subList(messages.size() - MAX_HISTORY_MESSAGES, messages.size());
            }
            JSONArray arr = new JSONArray();
            arr.addAll(toSave);
            redisTemplate.opsForValue().set(redisKey, arr.toJSONString(),
                    SESSION_TTL_MINUTES, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("保存会话历史失败", e);
        }
    }
}
