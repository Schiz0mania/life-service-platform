package com.sky.task;

import com.sky.constant.MessageConstant;
import com.sky.entity.Orders;
import com.sky.mapper.OrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@Slf4j
public class MyOrderTask {

    @Autowired
    private OrderMapper orderMapper;

    /**
     * 订单状态定时处理 - 处理超时订单
     * 每分钟触发一次
     */
    @Scheduled(cron="0 * * * * ? ")
    public void processTimeoutOrder(){
        log.info("定时处理超时订单:{}", LocalDateTime.now());
        // 查询待付款status=1,且order_time<(当前时间-15)
        List<Orders> timeoutOrderList= orderMapper.getByStatusAndOrderTime(Orders.PENDING_PAYMENT,LocalDateTime.now().minusMinutes(15));
        //修改这些orders的状态为取消
        if(timeoutOrderList != null && !timeoutOrderList.isEmpty()){
            for(Orders order:timeoutOrderList){
                order.setStatus(Orders.CANCELLED);
                order.setCancelReason("订单超时，自动取消");
                orderMapper.update(order);
            }

        }

    }


    /**
     * 订单状态定时处理 - 处理已送达订单
     * 每天凌晨1点触发一次
     */
    @Scheduled(cron="0 0 1 * * ?")
    //@Scheduled(cron="0/5 * * * * ?")
    public void processDeliveredOrder(){
        log.info("定时处理派送至订单:{}", LocalDateTime.now());
        // 查询待付款status=4,且order_time<(当前时间-1hour)
        List<Orders> timeoutOrderList= orderMapper.getByStatusAndOrderTime(Orders.DELIVERY_IN_PROGRESS,LocalDateTime.now().minusHours(1));
        //修改这些orders的状态为取消
        if(timeoutOrderList != null && !timeoutOrderList.isEmpty()){
            for(Orders order:timeoutOrderList){
                order.setStatus(Orders.COMPLETED);

                orderMapper.update(order);
            }

        }

    }

}
