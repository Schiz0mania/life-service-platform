package com.sky.service.impl;

import com.sky.context.BaseContext;
import com.sky.dto.ShoppingCartDTO;
import com.sky.entity.Dish;
import com.sky.entity.Setmeal;
import com.sky.entity.ShoppingCart;
import com.sky.mapper.DishMapper;
import com.sky.mapper.SetmealMapper;
import com.sky.mapper.ShoppingCartMapper;
import com.sky.service.ShoppingCartService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;


@Service
@Slf4j
public class ShoppingCartServiceImpl implements ShoppingCartService {

    @Autowired
    private ShoppingCartMapper shoppingCartMapper;

    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private SetmealMapper setmealMapper;

    @Override
    public void addShoppingCart(ShoppingCartDTO shoppingCartDTO) {
        //添加购物车，分为添加和增加分量减少分操作

        //封装好对象
        ShoppingCart shoppingCart = new ShoppingCart();
        BeanUtils.copyProperties(shoppingCartDTO,shoppingCart);

        //读取用户id
        shoppingCart.setUserId(BaseContext.getCurrentId());
        //查询
            //先查是否已经存在
        List<ShoppingCart> result = shoppingCartMapper.find(shoppingCart);
        if(result!=null && result.size()>0){
            //数量变化
            ShoppingCart cart = result.get(0);
            cart.setNumber(cart.getNumber()+1);
            shoppingCartMapper.updateNumberById(cart);
        }else{
            Long dishId=shoppingCart.getDishId();
            Long setmealId=shoppingCart.getSetmealId();
            //对于普通菜品，读取id和口味
            if(dishId!=null){

                //先查询菜品信息
                Dish dish=dishMapper.getById(dishId);
                shoppingCart.setName(dish.getName());
                shoppingCart.setImage(dish.getImage());
                shoppingCart.setAmount(dish.getPrice());
            }
            //对于套餐。读取套餐id
            if(setmealId!=null){
                Setmeal setmeal=setmealMapper.getById(setmealId);
                shoppingCart.setName(setmeal.getName());
                shoppingCart.setImage(setmeal.getImage());
                shoppingCart.setAmount(setmeal.getPrice());
            }
            shoppingCart.setNumber(1);
            shoppingCart.setCreateTime(LocalDateTime.now());

            shoppingCartMapper.insert(shoppingCart);


        }

    }

    @Override
    public List<ShoppingCart> showShoppingCart() {
        ShoppingCart shoppingCart = new ShoppingCart();
        //获取用户id
        shoppingCart.setUserId(BaseContext.getCurrentId());


        //查就行了

        return shoppingCartMapper.find(shoppingCart);
    }

    @Override
    public void clean() {
        //清除当前用户id对应的所有购物车信息即可
        shoppingCartMapper.deleteByUserId(BaseContext.getCurrentId());
    }

    @Override
    public void sub(ShoppingCartDTO shoppingCartDTO) {
        //这边收到dto 找餐品 很显然，然后减1；
        //首先构建，找，删1，插入
        ShoppingCart cart = new ShoppingCart();
        BeanUtils.copyProperties(shoppingCartDTO,cart);
        cart.setUserId(BaseContext.getCurrentId());
        //找
        List<ShoppingCart> Result = shoppingCartMapper.find(cart);
        if(Result!=null&&Result.size()>0){
            cart=Result.get(0);
            if(cart.getNumber() == 1) {//直接删
                shoppingCartMapper.deleteById(cart.getId());
            }else{//update
                cart.setNumber(cart.getNumber()-1);
                shoppingCartMapper.updateNumberById(cart);
            }
        }


    }
}
