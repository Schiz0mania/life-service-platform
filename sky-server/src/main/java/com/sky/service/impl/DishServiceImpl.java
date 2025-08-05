package com.sky.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.sky.dto.DishDTO;
import com.sky.dto.DishPageQueryDTO;
import com.sky.entity.Dish;
import com.sky.entity.DishFlavor;
import com.sky.mapper.DishFlavorMapper;
import com.sky.mapper.DishMapper;
import com.sky.result.PageResult;
import com.sky.service.DishService;
import com.sky.vo.DishVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
public class DishServiceImpl implements DishService {

    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private DishFlavorMapper dishFlavorMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addDishWithFlavor(DishDTO dishDTO) {
        // 这里需要进行两个表插入
        //------------dish插入
            //dto 传递给 entity
        Dish dish = new Dish();
        BeanUtils.copyProperties(dishDTO,dish);
            //剩余字段自动填充即可
        //持久化
        dishMapper.addDish(dish);

        Long dishId = dish.getId();//根据xml主键回显


        //------------dish_flavor插入n个口味
        List<DishFlavor> dishFlavors = dishDTO.getFlavors();


        if(dishFlavors!=null && dishFlavors.size()>0){
            dishFlavors.forEach(dishFlavor->{
                dishFlavor.setDishId(dishId);//此处id需要上面插入后返回
            });
            dishFlavorMapper.insertBatch(dishFlavors);

        }




    }

    @Override
    public PageResult page(DishPageQueryDTO dishPageQueryDTO) {
        PageHelper.startPage(dishPageQueryDTO.getPage(),dishPageQueryDTO.getPageSize());

        //这里需要返回vo对象
        Page<DishVO> page=dishMapper.page(dishPageQueryDTO);

        //TODO：1）这边前端仅查询禁售商品还是会显示全部，但是显示在售商品就不会。



        return new PageResult(page.getTotal(),page.getResult());
    }
}
