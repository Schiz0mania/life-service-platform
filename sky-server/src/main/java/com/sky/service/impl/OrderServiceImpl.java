package com.sky.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.github.xiaoymin.knife4j.core.util.CollectionUtils;
import com.sky.constant.MessageConstant;
import com.sky.context.BaseContext;
import com.sky.dto.*;
import com.sky.entity.*;
import com.sky.exception.AddressBookBusinessException;
import com.sky.exception.OrderBusinessException;
import com.sky.exception.ShoppingCartBusinessException;
import com.sky.mapper.*;
import com.sky.result.PageResult;
import com.sky.service.OrderService;
import com.sky.utils.WeChatPayUtil;
import com.sky.vo.OrderPaymentVO;
import com.sky.vo.OrderStatisticsVO;
import com.sky.vo.OrderSubmitVO;
import com.sky.vo.OrderVO;
import com.sky.websocket.WebSocketServer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class OrderServiceImpl implements OrderService {
    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private OrderDetailMapper orderDetailMapper;

    @Autowired
    private ShoppingCartMapper shoppingCartMapper;

    @Autowired
    private AddressBookMapper addressBookMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private WeChatPayUtil weChatPayUtil;
    @Autowired
    private WebSocketServer webSocketServer;


    @Override
    @Transactional
    public OrderSubmitVO submitOrder(OrdersSubmitDTO ordersSubmitDTO) {
        //check for anomalies
            //address check
        AddressBook addressBook = addressBookMapper.getById(ordersSubmitDTO.getAddressBookId());
        if (addressBook == null) {
            throw new AddressBookBusinessException(MessageConstant.ACCOUNT_NOT_FOUND);
        }
            //check for carts
        ShoppingCart shoppingCart = ShoppingCart.builder().userId(BaseContext.getCurrentId()).build();

        List<ShoppingCart> carts=  shoppingCartMapper.find(shoppingCart);

        if(carts==null || carts.size()==0){
            throw new ShoppingCartBusinessException(MessageConstant.SHOPPING_CART_IS_NULL);
        }

        //insert one entry in orders table
        Orders orders = new Orders();
        BeanUtils.copyProperties(ordersSubmitDTO,orders);
        orders.setOrderTime(LocalDateTime.now());
        orders.setPayStatus(Orders.UN_PAID);
        orders.setStatus(Orders.PENDING_PAYMENT);
        orders.setNumber(String.valueOf(System.currentTimeMillis()));
        orders.setPhone(addressBook.getPhone());
        orders.setConsignee(addressBook.getConsignee());
        orders.setUserId(BaseContext.getCurrentId());

        orderMapper.insert(orders);


        //insert mutiple entries in order_detils
        List<OrderDetail> orderDetailList=new ArrayList<>();
        for(ShoppingCart cart:carts){
            // seal cart item into order_detils
            OrderDetail orderDetail = new OrderDetail();
            BeanUtils.copyProperties(cart,orderDetail);
            orderDetail.setOrderId(orders.getId());

            orderDetailList.add(orderDetail);
        }
        //insert
        orderDetailMapper.insertBatch(orderDetailList);


        // clean user carts
        shoppingCartMapper.deleteByUserId(BaseContext.getCurrentId());

        // build vo result
        OrderSubmitVO orderSubmitVO = OrderSubmitVO.builder().orderTime(LocalDateTime.now())
                .id(orders.getId())
                .orderNumber(orders.getNumber())
                .orderAmount(orders.getAmount())
                .build();

        return orderSubmitVO;
    }

    /**
     * 订单支付
     *
     * @param ordersPaymentDTO
     * @return
     */
    public OrderPaymentVO payment(OrdersPaymentDTO ordersPaymentDTO) throws Exception {
        // 当前登录用户id
        Long userId = BaseContext.getCurrentId();
        User user = userMapper.getById(userId);

        //调用微信支付接口，生成预支付交易单
        JSONObject jsonObject = weChatPayUtil.pay(
                ordersPaymentDTO.getOrderNumber(), //商户订单号
                new BigDecimal(0.01), //支付金额，单位 元
                "苍穹外卖订单", //商品描述
                user.getOpenid() //微信用户的openid
        );

        if (jsonObject.getString("code") != null && jsonObject.getString("code").equals("ORDERPAID")) {
            throw new OrderBusinessException("该订单已支付");
        }

        OrderPaymentVO vo = jsonObject.toJavaObject(OrderPaymentVO.class);
        vo.setPackageStr(jsonObject.getString("package"));

        return vo;
    }

    /**
     * 支付成功，修改订单状态
     *
     * @param outTradeNo
     */
    public void paySuccess(String outTradeNo) {

        // 根据订单号查询订单
        Orders ordersDB = orderMapper.getByNumber(outTradeNo);

        // 根据订单id更新订单的状态、支付方式、支付状态、结账时间
        Orders orders = Orders.builder()
                .id(ordersDB.getId())
                .status(Orders.TO_BE_CONFIRMED)
                .payStatus(Orders.PAID)
                .checkoutTime(LocalDateTime.now())
                .build();

        orderMapper.update(orders);

        // 通知接单
        Map map=new HashMap();
        map.put("type",1);//1表示来单提示 2表示客户催单
        map.put("orderId",ordersDB.getId());
        map.put("content","订单号:"+outTradeNo);


        String json = JSONObject.toJSONString(map);
        log.info("通知接单：{}",json);
        webSocketServer.sendToAllClient(json);




    }


    /**
     * 用户端-页面查询
     */
    @Override
    public PageResult pageQuery4User(int page, int pageSize, Integer status) {
        PageHelper.startPage(page, pageSize);

        //根据用户id查询订单 orders

        // OrdersPageQueryDTO
        OrdersPageQueryDTO ordersPageQueryDTO = new OrdersPageQueryDTO();
        ordersPageQueryDTO.setPage(page);
        ordersPageQueryDTO.setPageSize(pageSize);
        ordersPageQueryDTO.setStatus(status);
        ordersPageQueryDTO.setUserId(BaseContext.getCurrentId());

        //查询orders表
        Page<Orders> ordersPage=orderMapper.pageQuery(ordersPageQueryDTO);

        //查询每个orders的order——detail
        List<OrderVO> orderVOList = new ArrayList();
        if(ordersPage != null && ordersPage.getTotal() > 0){
            for(Orders order:ordersPage){
                Long orderId = order.getId();
                //查询order_detail
                List<OrderDetail> orderDetailList=orderDetailMapper.getByOrderId(orderId);

                //封装为vo
                OrderVO orderVO = new OrderVO();
                BeanUtils.copyProperties(order,orderVO);
                orderVO.setOrderDetailList(orderDetailList);

                orderVOList.add(orderVO);
            }
        }

        return new PageResult(orderVOList.size(),orderVOList);


    }

    /**
     * 用户端-订单详细
     */
    @Override
    public OrderVO orderDetails(Long orderId) {

        //根据id查orders
        Orders order=orderMapper.getByOrderId(orderId);
        // 查orders_detail
        List<OrderDetail> orderDetailList=orderDetailMapper.getByOrderId(order.getId());
        //封装
        OrderVO orderVO = new OrderVO();
        BeanUtils.copyProperties(order,orderVO);
        orderVO.setOrderDetailList(orderDetailList);


        return orderVO;
    }

    /**
     * 用户端-取消订单
     */
    @Override
    public void cancel(Long orderId) {
//        - 待支付1和待接单2状态下，用户可直接取消订单 1,2直接取消
//        - 商家已接单状态下，用户取消订单需电话沟通商家 3 需要电话沟通
//        - 派送中状态下，用户取消订单需电话沟通商家  4 需要电话沟通
//        - 如果在待接单状态下取消订单，需要给用户退款   2 还需要退款
//        - 取消订单后需要将订单状态修改为“已取消”
        // 首先查
        Orders order=orderMapper.getByOrderId(orderId);
        if(order!=null){
           Integer orderStatus=order.getStatus();
            //订单状态 1待付款 2待接单 3已接单 4派送中 5已完成 6已取消
           if(orderStatus > 2){
               //不可取消
               throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
           }
           if(orderStatus == Orders.TO_BE_CONFIRMED){
                //退款
               log.info("用户退款");
               order.setPayStatus(Orders.REFUND);
            }
           //更新相关字段
           order.setStatus(Orders.CANCELLED);
           order.setCancelReason("用户自行取消");
           order.setCancelTime(LocalDateTime.now());
           orderMapper.update(order);


        }else{
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }


    }

    /**
     * 用户端-再来一单
     * */
    @Override
    public void repetitionOrder(Long orderId) {
        //把当前这个order的菜品加入购物车
        // 查对应的order——detail
        List<OrderDetail> orderDetails=orderDetailMapper.getByOrderId(orderId);
        // detail转成购物车对象
        List<ShoppingCart> shoppingCartList = orderDetails.stream().map(x -> {
            ShoppingCart shoppingCart = new ShoppingCart();
            BeanUtils.copyProperties(x, shoppingCart, "id");
            shoppingCart.setUserId(BaseContext.getCurrentId());
            shoppingCart.setCreateTime(LocalDateTime.now());

            return shoppingCart;
        }).collect(Collectors.toList());

        //插
        shoppingCartMapper.insertBatch(shoppingCartList);

    }

    /**
     * 客户端-订单页面查询
     */
    @Override
    public PageResult conditionSearch(OrdersPageQueryDTO ordersPageQueryDTO) {
        PageHelper.startPage(ordersPageQueryDTO.getPage(), ordersPageQueryDTO.getPageSize());
        // 查 order
        Page<Orders> page = orderMapper.pageQuery(ordersPageQueryDTO);

        // 封装为 orderVo
        List<OrderVO> orderVOList = getOrderVOList(page);



        return new PageResult(page.getTotal(),orderVOList);
    }

    @Override
    public OrderStatisticsVO statistics() {
        //查 order 表，获取各个状态的计数
        Integer toBeConfirmed = orderMapper.countStatus(Orders.TO_BE_CONFIRMED);
        Integer confirmed = orderMapper.countStatus(Orders.CONFIRMED);
        Integer deliveryInProgress= orderMapper.countStatus(Orders.DELIVERY_IN_PROGRESS);

        //封装vo
        OrderStatisticsVO orderStatisticsVO = new OrderStatisticsVO();
        orderStatisticsVO.setToBeConfirmed(toBeConfirmed);
        orderStatisticsVO.setConfirmed(confirmed);
        orderStatisticsVO.setDeliveryInProgress(deliveryInProgress);

        return orderStatisticsVO;
    }

    @Override
    public void confirmOrder(OrdersConfirmDTO ordersConfirmDTO) {
        Orders order = new Orders();
        order.setId(ordersConfirmDTO.getId());
        order.setStatus(Orders.CONFIRMED);
        orderMapper.update(order);
    }

    @Override
    public void rejectOrder(OrdersRejectionDTO ordersRejectionDTO) {
        // 只有待接单，才可以拒绝
        //需要指定拒绝原因
        // 若已完成支付需要退款
        //先查
        Orders orderDB = orderMapper.getByOrderId(ordersRejectionDTO.getId());
        if(orderDB == null){
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }else{
            if(orderDB.getStatus()!=Orders.TO_BE_CONFIRMED){
                throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
            }else{
                // 可以拒单
                Orders order = new Orders();
                //先看退不退款
                if(Objects.equals(orderDB.getPayStatus(), Orders.PAID)){

                    log.info("用户退款");
                    order.setPayStatus(Orders.REFUND);
                }

                //取消订单，修改状态，和原因
                order.setId(orderDB.getId());
                order.setStatus(Orders.CANCELLED);
                order.setRejectionReason(ordersRejectionDTO.getRejectionReason());
                order.setCancelTime(LocalDateTime.now());
                orderMapper.update(order);
            }
        }


    }

    @Override
    public void deliverOrder(Long orderId) {
//        - 派送订单其实就是将订单状态修改为“派送中”
//        - 只有状态为“待派送”的订单可以执行派送订单操作

        Orders orderDB = orderMapper.getByOrderId(orderId);
        if(orderDB == null){
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }else{
            if(!Objects.equals(orderDB.getStatus(), Orders.CONFIRMED)){
                throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
            }else{
                //更新状态
                Orders order = new Orders();
                order.setId(orderId);
                order.setStatus(Orders.DELIVERY_IN_PROGRESS);
                orderMapper.update(order);
            }


        }
    }

    @Override
    public void completeOrder(Long orderId) {
//
//        - 完成订单其实就是将订单状态修改为“已完成”
//        - 只有状态为“派送中”的订单可以执行订单完成操作
        Orders orderDB = orderMapper.getByOrderId(orderId);
        if(orderDB == null){
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }else{
            if(!Objects.equals(orderDB.getStatus(), Orders.DELIVERY_IN_PROGRESS)){
                throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
            }else{
                Orders order = new Orders();
                order.setId(orderId);
                order.setStatus(Orders.COMPLETED);
                order.setDeliveryTime(LocalDateTime.now());
                orderMapper.update(order);

            }
        }

    }

    @Override
    public void reminder(Long orderId) {
        //先查是否存在
        Orders orderDB= orderMapper.getByOrderId(orderId);
        if(orderDB == null){
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        //提醒
        // 通知接单
        Map map=new HashMap();
        map.put("type",2);//1表示来单提示 2表示客户催单
        map.put("orderId",orderDB.getId());
        map.put("content","订单号:"+orderDB.getNumber());

        String json = JSONObject.toJSONString(map);
        log.info("通知接单：{}",json);
        webSocketServer.sendToAllClient(json);

    }

    /**
     * 客户端 - order转ordervo
     */
    private List<OrderVO> getOrderVOList(Page<Orders> page) {
        List<OrderVO> orderVOList = new ArrayList<>();

        List<Orders> ordersList = page.getResult();
        if (!CollectionUtils.isEmpty(ordersList)) {
            for (Orders orders : ordersList) {

                OrderVO orderVO = new OrderVO();
                BeanUtils.copyProperties(orders, orderVO);
                //转化 orderDetailList 转字符 添加到 orderDishes
                String orderDishes = getOrderDishesStr(orders);

                // 将订单菜品信息封装到orderVO中，并添加到orderVOList
                orderVO.setOrderDishes(orderDishes);
                orderVOList.add(orderVO);
            }
        }
        return orderVOList;


    }
    /**
     * 客户端-ordervo orderDishes 补齐
     */
    private String getOrderDishesStr(Orders orders) {
        // 查order_detial
        List<OrderDetail> orderDetailList = orderDetailMapper.getByOrderId(orders.getId());
        // 拼接
        // 将每一条订单菜品信息拼接为字符串（格式：宫保鸡丁*3；）
        List<String> orderDishList = orderDetailList.stream().map(x -> {
            String orderDish = x.getName() + "*" + x.getNumber() + ";";
            return orderDish;
        }).collect(Collectors.toList());

        // 将该订单对应的所有菜品信息拼接在一起
        return String.join("", orderDishList);


    }


}
