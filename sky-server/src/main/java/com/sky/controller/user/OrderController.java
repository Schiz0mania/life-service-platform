package com.sky.controller.user;

import com.sky.dto.OrdersPaymentDTO;
import com.sky.dto.OrdersSubmitDTO;
import com.sky.mapper.OrderMapper;
import com.sky.result.PageResult;
import com.sky.result.Result;
import com.sky.service.OrderService;
import com.sky.vo.OrderPaymentVO;
import com.sky.vo.OrderSubmitVO;
import com.sky.vo.OrderVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController("userOrderController")
@RequestMapping("/user/order")
@Api(tags= "用户端订单相关接口")
@Slf4j
public class OrderController {

    @Autowired
    private OrderService orderService;
    @Autowired
    private OrderMapper orderMapper;

    /**
     * 提交订单
     *
     *
     */
    @PostMapping("/submit")
    public Result<OrderSubmitVO> submit(@RequestBody OrdersSubmitDTO ordersSubmitDTO){
        log.info("用户提交订单：{}",ordersSubmitDTO);
        OrderSubmitVO orderSubmitVO = orderService.submitOrder(ordersSubmitDTO);
        return Result.success(orderSubmitVO);


    }


    /**
     * 订单支付
     *
     * @param ordersPaymentDTO
     * @return
     */
    @PutMapping("/payment")
    @ApiOperation("订单支付")
    public Result payment(@RequestBody OrdersPaymentDTO ordersPaymentDTO) throws Exception {
        log.info("订单支付：{}", ordersPaymentDTO);
//        OrderPaymentVO orderPaymentVO = orderService.payment(ordersPaymentDTO);
//        log.info("生成预支付交易单：{}", orderPaymentVO);
        orderService.paySuccess(ordersPaymentDTO.getOrderNumber());

        return Result.success(Result.success());
    }


    /**
     * 历史订单分页查询
     *
     *
     */
    @GetMapping("/historyOrders")
    @ApiOperation("历史交易分页查询")
    public Result<PageResult> page(int page, int pageSize, Integer status){
        log.info("用户端历史订单查询：状态量为{}",status);
        PageResult pageResult = orderService.pageQuery4User(page,pageSize,status);
        return Result.success(pageResult);

    }

    /**
     * 历史订单单个详细查询
     *
     *
     */
    @GetMapping("/orderDetail/{orderId}")
    @ApiOperation("查询单个订单详情")
    public Result<OrderVO>  orderDetail(@PathVariable("orderId") Long orderId){
        log.info("查询订单详情：{}",orderId);
        OrderVO orderVO=orderService.orderDetails(orderId);
        return Result.success(orderVO);
    }

    /**
     * 取消订单
     *
     *
     */
    @PutMapping("/cancel/{orderId}")
    @ApiOperation("取消指定订单")
    public Result cancel(@PathVariable("orderId") Long orderId){
        orderService.cancel(orderId);
        return Result.success(Result.success());
    }

    /**
     * 再来一单
     *
     *
     */
    @PostMapping("/repetition/{orderId}")
    @ApiOperation("用户再来一单")
    public Result repetition(@PathVariable("orderId") Long orderId){
        log.info("用户再来一单：{}",orderId);
        orderService.repetitionOrder(orderId);
        return Result.success();

    }



    /**
     * 催单
     *
     *
     */
    @GetMapping("/reminder/{orderId}")
    @ApiOperation("用户再来一单")
    public Result reminder(@PathVariable("orderId") Long orderId){
        orderService.reminder(orderId);
        return Result.success();
    }



}
