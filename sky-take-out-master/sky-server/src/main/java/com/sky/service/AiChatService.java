package com.sky.service;

public interface AiChatService {
    /**
     * 智能问答
     * @param question 用户问题
     * @return AI 回答
     */
    String chat(String question);

    /**
     * 菜品推荐
     * @param preferences 用户口味偏好
     * @return 推荐菜品
     */
    String recommendDishes(String preferences);

    /**
     * 订单咨询
     * @param orderId 订单 ID
     * @return 订单状态信息
     */
    String orderInquiry(Long orderId);
}