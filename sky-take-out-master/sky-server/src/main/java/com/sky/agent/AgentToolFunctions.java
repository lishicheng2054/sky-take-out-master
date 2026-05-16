package com.sky.agent;

import com.alibaba.fastjson.JSON;
import com.sky.context.BaseContext;
import com.sky.dto.OrdersSubmitDTO;
import com.sky.dto.ShoppingCartDTO;
import com.sky.entity.*;
import com.sky.mapper.AddressBookMapper;
import com.sky.mapper.CategoryMapper;
import com.sky.mapper.DishMapper;
import com.sky.mapper.OrderMapper;
import com.sky.mapper.SetmealMapper;
import com.sky.service.OrderService;
import com.sky.service.ShoppingCartService;
import com.sky.vo.OrderSubmitVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@Slf4j
public class AgentToolFunctions {

    @Autowired
    private DishMapper dishMapper;

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private ShoppingCartService shoppingCartService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private AddressBookMapper addressBookMapper;

    @Autowired
    private SetmealMapper setmealMapper;

    @Autowired
    private CategoryMapper categoryMapper;

    private Long ensureUserId() {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            userId = 4L;
            BaseContext.setCurrentId(userId);
        }
        return userId;
    }

    public String queryDish(String keyword) {
        try {
            Dish query = new Dish();
            query.setStatus(1);
            List<Dish> dishes = dishMapper.list(query);
            if (keyword != null && !keyword.trim().isEmpty()) {
                String kw = keyword.trim();
                dishes = dishes.stream()
                        .filter(d -> d.getName() != null && d.getName().contains(kw))
                        .collect(Collectors.toList());
            }
            if (dishes.isEmpty()) return "未找到相关菜品";
            List<Map<String, Object>> result = dishes.stream().limit(10).map(d -> {
                Map<String, Object> item = new HashMap<>();
                item.put("id", d.getId());
                item.put("name", d.getName());
                item.put("price", d.getPrice());
                item.put("description", d.getDescription());
                return item;
            }).collect(Collectors.toList());
            return JSON.toJSONString(result);
        } catch (Exception e) {
            log.error("queryDish 失败", e);
            return "查询菜品失败：" + e.getMessage();
        }
    }

    public String querySetmeal(String keyword) {
        try {
            Setmeal query = new Setmeal();
            query.setStatus(1);
            List<Setmeal> setmeals = setmealMapper.list(query);
            if (keyword != null && !keyword.trim().isEmpty()) {
                String kw = keyword.trim();
                setmeals = setmeals.stream()
                        .filter(s -> s.getName() != null && s.getName().contains(kw))
                        .collect(Collectors.toList());
            }
            if (setmeals.isEmpty()) return "未找到相关套餐";
            List<Map<String, Object>> result = setmeals.stream().limit(10).map(s -> {
                Map<String, Object> item = new HashMap<>();
                item.put("id", s.getId());
                item.put("name", s.getName());
                item.put("price", s.getPrice());
                item.put("description", s.getDescription());
                return item;
            }).collect(Collectors.toList());
            return JSON.toJSONString(result);
        } catch (Exception e) {
            log.error("querySetmeal 失败", e);
            return "查询套餐失败：" + e.getMessage();
        }
    }

    public String showCart() {
        try {
            ensureUserId();
            List<ShoppingCart> items = shoppingCartService.showShoppingCart();
            if (items == null || items.isEmpty()) return "购物车是空的";
            List<Map<String, Object>> result = items.stream().map(i -> {
                Map<String, Object> item = new HashMap<>();
                item.put("name", i.getName());
                item.put("number", i.getNumber());
                item.put("amount", i.getAmount());
                return item;
            }).collect(Collectors.toList());
            return JSON.toJSONString(result);
        } catch (Exception e) {
            log.error("showCart 失败", e);
            return "查看购物车失败：" + e.getMessage();
        }
    }

    public String cleanCart() {
        try {
            ensureUserId();
            shoppingCartService.cleanShoppingCart();
            return "购物车已清空";
        } catch (Exception e) {
            log.error("cleanCart 失败", e);
            return "清空购物车失败：" + e.getMessage();
        }
    }

    public String addToCart(String dishName) {
        try {
            ensureUserId();
            Dish query = new Dish();
            query.setStatus(1);
            List<Dish> dishes = dishMapper.list(query);
            Dish target = dishes.stream()
                    .filter(d -> d.getName() != null && d.getName().contains(dishName.trim()))
                    .findFirst().orElse(null);
            if (target == null) return "未找到菜品：" + dishName + "，请确认名称是否正确";
            ShoppingCartDTO cartDTO = new ShoppingCartDTO();
            cartDTO.setDishId(target.getId());
            shoppingCartService.addShoppingCart(cartDTO);
            return "已将「" + target.getName() + "」加入购物车，价格：¥" + target.getPrice();
        } catch (Exception e) {
            log.error("addToCart 失败", e);
            return "加入购物车失败：" + e.getMessage();
        }
    }

    public String addSetmealToCart(String setmealName) {
        try {
            ensureUserId();
            Setmeal query = new Setmeal();
            query.setStatus(1);
            List<Setmeal> setmeals = setmealMapper.list(query);
            Setmeal target = setmeals.stream()
                    .filter(s -> s.getName() != null && s.getName().contains(setmealName.trim()))
                    .findFirst().orElse(null);
            if (target == null) return "未找到套餐：" + setmealName + "，请确认名称是否正确";
            ShoppingCartDTO cartDTO = new ShoppingCartDTO();
            cartDTO.setSetmealId(target.getId());
            shoppingCartService.addShoppingCart(cartDTO);
            return "已将套餐「" + target.getName() + "」加入购物车，价格：¥" + target.getPrice();
        } catch (Exception e) {
            log.error("addSetmealToCart 失败", e);
            return "加入购物车失败：" + e.getMessage();
        }
    }

    public String placeOrder(String remark) {
        try {
            Long userId = ensureUserId();
            AddressBook addrQuery = new AddressBook();
            addrQuery.setUserId(userId);
            List<AddressBook> addresses = addressBookMapper.list(addrQuery);
            if (addresses == null || addresses.isEmpty()) return "您还没有收货地址，请先添加地址后再下单";
            AddressBook address = addresses.stream()
                    .filter(a -> a.getIsDefault() != null && a.getIsDefault() == 1)
                    .findFirst().orElse(addresses.get(0));
            OrdersSubmitDTO submitDTO = new OrdersSubmitDTO();
            submitDTO.setAddressBookId(address.getId());
            submitDTO.setPayMethod(1);
            submitDTO.setDeliveryStatus(1);
            submitDTO.setRemark(remark != null ? remark : "");
            OrderSubmitVO vo = orderService.submitOrder(submitDTO);
            return "下单成功！订单号：" + vo.getOrderNumber() + "，金额：¥" + vo.getOrderAmount() + "，请尽快完成支付。";
        } catch (Exception e) {
            log.error("placeOrder 失败", e);
            return "下单失败：" + e.getMessage();
        }
    }

    public String cancelOrder(Long orderId) {
        try {
            ensureUserId();
            orderService.userCancelById(orderId);
            return "订单 " + orderId + " 已取消";
        } catch (Exception e) {
            log.error("cancelOrder 失败", e);
            return "取消订单失败：" + e.getMessage();
        }
    }

    public String queryOrder() {
        try {
            Long userId = ensureUserId();
            com.sky.dto.OrdersPageQueryDTO queryDTO = new com.sky.dto.OrdersPageQueryDTO();
            queryDTO.setUserId(userId);
            queryDTO.setPage(1);
            queryDTO.setPageSize(5);
            com.github.pagehelper.Page<Orders> page = orderMapper.pageQuery(queryDTO);
            List<Orders> orders = page.getResult();
            if (orders == null || orders.isEmpty()) return "暂无订单记录";
            List<Map<String, Object>> result = orders.stream().map(o -> {
                Map<String, Object> item = new HashMap<>();
                item.put("id", o.getId());
                item.put("number", o.getNumber());
                item.put("amount", o.getAmount());
                item.put("status", getStatusText(o.getStatus()));
                item.put("orderTime", o.getOrderTime() != null ? o.getOrderTime().toString() : "");
                return item;
            }).collect(Collectors.toList());
            return JSON.toJSONString(result);
        } catch (Exception e) {
            log.error("queryOrder 失败", e);
            return "查询订单失败：" + e.getMessage();
        }
    }

    private String getStatusText(Integer status) {
        if (status == null) return "未知";
        switch (status) {
            case 1: return "待付款";
            case 2: return "待接单";
            case 3: return "已接单";
            case 4: return "派送中";
            case 5: return "已完成";
            case 6: return "已取消";
            default: return "未知";
        }
    }
}
