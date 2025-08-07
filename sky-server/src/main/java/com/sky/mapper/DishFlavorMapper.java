package com.sky.mapper;

import com.sky.entity.DishFlavor;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface DishFlavorMapper {

    /*
    *
    * 批量插入
    * */
    void insertBatch(List<DishFlavor> dishFlavors);



    void deleteByDishIds(List<Long> dishIds);

    List<DishFlavor> getFlavorsByDishId(Long DishId);

    void deleteByDishId(Long DishId);
}
