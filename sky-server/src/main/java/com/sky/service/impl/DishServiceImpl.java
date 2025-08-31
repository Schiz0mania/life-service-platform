package com.sky.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.sky.constant.MessageConstant;
import com.sky.constant.StatusConstant;
import com.sky.dto.DishDTO;
import com.sky.dto.DishPageQueryDTO;
import com.sky.entity.Dish;
import com.sky.entity.DishFlavor;
import com.sky.entity.Setmeal;
import com.sky.exception.DeletionNotAllowedException;
import com.sky.mapper.DishFlavorMapper;
import com.sky.mapper.DishMapper;
import com.sky.mapper.SetmealDishMapper;
import com.sky.mapper.SetmealMapper;
import com.sky.result.PageResult;
import com.sky.service.DishService;
import com.sky.vo.DishVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@Slf4j
public class DishServiceImpl implements DishService {

    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private DishFlavorMapper dishFlavorMapper;
    @Autowired
    private SetmealDishMapper setmealDishMapper;
    @Autowired
    private SetmealMapper setmealMapper;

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




        return new PageResult(page.getTotal(),page.getResult());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBatch(List<Long> ids) {
        //可以一次删除一个，也可以批量(也是要保证原子性的)
        //起售中的不能删除
        for(Long id:ids){
            //检查是否可以删除
                //检查是否起售
            Dish dish=dishMapper.getById(id);
            if(Objects.equals(dish.getStatus(), StatusConstant.ENABLE)){
                //起售状态，不可删除
                throw new DeletionNotAllowedException(MessageConstant.DISH_ON_SALE);
            }
        }
        //套餐关联的菜品不能删除，
        List<Long> setmealIds=setmealDishMapper.getBySetmealIdByDishIds(ids);
        if(setmealIds!=null&&setmealIds.size()>0){
            throw new DeletionNotAllowedException(MessageConstant.DISH_BE_RELATED_BY_SETMEAL);
        }
        //删除菜品时对应的口味数据也要删除
      /*  for(Long id:ids){
            dishMapper.deleteById(id);
            dishFlavorMapper.deleteByDishId(id);
        }*/
        dishMapper.deleteByIds(ids);
        dishFlavorMapper.deleteByDishIds(ids);
        //todo:这边删除，不需要从oss下撤下图片么，应该要加吧



    }

    @Override
    public DishVO getDishWithFlavorById(Long id) {
        // 获取dish,这里需要菜品名称对应
        Dish dish=dishMapper.getById(id);
        DishVO dishVO=new DishVO();
        BeanUtils.copyProperties(dish,dishVO);

        //其次获取dish flavors
        List<DishFlavor> dishFlavors=dishFlavorMapper.getFlavorsByDishId(id);
        dishVO.setFlavors(dishFlavors);


        return dishVO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateDishWithFlavor(DishDTO dishDTO) {
        Dish dish=new Dish();
        BeanUtils.copyProperties(dishDTO,dish);

        //更新两张表
        //更新dish
        dishMapper.updateDish(dish);



        //更新dish_flavor表，先全删除，再插入
        //更具dish id，删除
        dishFlavorMapper.deleteByDishId(dishDTO.getId());

        //------------dish_flavor插入n个口味
        List<DishFlavor> dishFlavors = dishDTO.getFlavors();


        if(dishFlavors!=null&& dishFlavors.size()>0){

            dishFlavors.forEach(dishFlavor->{
                dishFlavor.setDishId(dishDTO.getId());//此处id需要上面插入后返回
            });
            dishFlavorMapper.insertBatch(dishFlavors);
        }


    }

    @Override
    public List<Dish> list(Long categoryId) {
        Dish dish=Dish.builder()
                .categoryId(categoryId)
                .status(StatusConstant.ENABLE)
                .build();
        return dishMapper.list(dish);
    }

    @Override
    /**
     * 条件查询菜品和口味
     * @param dish
     * @return
     */
    public List<DishVO> listWithFlavor(Dish dish) {
        List<Dish> dishList = dishMapper.list(dish);

        List<DishVO> dishVOList = new ArrayList<>();

        for (Dish d : dishList) {
            DishVO dishVO = new DishVO();
            BeanUtils.copyProperties(d,dishVO);

            //根据菜品id查询对应的口味
            List<DishFlavor> flavors = dishFlavorMapper.getFlavorsByDishId(d.getId());

            dishVO.setFlavors(flavors);
            dishVOList.add(dishVO);
        }

        return dishVOList;
    }

    @Override
    @Transactional
    public void updateStatusById(Long id, Integer status) {
        //若是菜品停售，也需要将套餐一并停售
        Dish dish = Dish.builder()
                .id(id)
                .status(status)
                .build();
        dishMapper.updateDish(dish);

        if (status == StatusConstant.DISABLE) {
            // 如果是停售操作，还需要将包含当前菜品的套餐也停售
            List<Long> dishIds = new ArrayList<>();
            dishIds.add(id);
            // select setmeal_id from setmeal_dish where dish_id in (?,?,?)
            List<Long> setmealIds = setmealDishMapper.getBySetmealIdByDishIds(dishIds);
            if (setmealIds != null && setmealIds.size() > 0) {
                for (Long setmealId : setmealIds) {
                    Setmeal setmeal = Setmeal.builder()
                            .id(setmealId)
                            .status(StatusConstant.DISABLE)
                            .build();
                    setmealMapper.update(setmeal);
                }
            }
        }



    }


}
