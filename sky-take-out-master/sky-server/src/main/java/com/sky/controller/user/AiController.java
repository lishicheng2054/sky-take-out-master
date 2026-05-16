
package com.sky.controller.user;

import com.sky.result.Result;
import com.sky.service.AiChatService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;
import java.util.Map;

@RestController("userAiController")
@RequestMapping("/user/ai")
@Api(tags = "AI 助手相关接口")
@Slf4j
public class AiController {
    @Autowired
    private AiChatService aiChatService;

    /**
     * AI 智能问答
     */
    @PostMapping("/chat")
    @ApiOperation("AI 智能问答")
    public Result<Map<String, String>> chat(@RequestBody Map<String, String> request) {
        String question = request.get("question");
        log.info("用户提问：{}", question);
        
        String answer = aiChatService.chat(question);
        
        Map<String, String> response = new HashMap<>();
        response.put("question", question);
        response.put("answer", answer);
        
        return Result.success(response);
    }

    /**
     * 菜品推荐
     */
    @GetMapping("/recommend")
    @ApiOperation("菜品推荐")
    public Result<Map<String, String>> recommend(@RequestParam(required = false) String preferences) {
        log.info("用户口味偏好：{}", preferences);
        
        String recommendation = aiChatService.recommendDishes(
            preferences != null ? preferences : "大众口味"
        );
        
        Map<String, String> response = new HashMap<>();
        response.put("recommendation", recommendation);
        
        return Result.success(response);
    }

    /**
     * 订单咨询
     */
    @GetMapping("/order/{orderId}")
    @ApiOperation("订单咨询")
    public Result<Map<String, String>> orderInquiry(@PathVariable Long orderId) {
        log.info("订单咨询：{}", orderId);
        
        String info = aiChatService.orderInquiry(orderId);
        
        Map<String, String> response = new HashMap<>();
        response.put("orderInfo", info);
        
        return Result.success(response);
    }
}
