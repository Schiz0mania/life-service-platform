package com.sky.mapper;

import com.github.pagehelper.Page;
import com.sky.annotation.AutoFill;
import com.sky.dto.EmployeePageQueryDTO;
import com.sky.entity.Employee;
import com.sky.enumeration.OperationType;
import com.sky.result.PageResult;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface EmployeeMapper {

    /**
     * 根据用户名查询员工
     * @param username
     * @return
     */
    @Select("select * from employee where username = #{username}")
    Employee getByUsername(String username);

    @AutoFill(value=OperationType.INSERT)
    @Insert("INSERT INTO employee (" +
            "name, username, password, phone, sex, id_number, " +
            "status, create_time, update_time, create_user, update_user" +
            ") VALUES (" +
            "#{name}, #{username}, #{password}, #{phone}, #{sex}, #{idNumber}, " +
            "#{status}, #{createTime}, #{updateTime}, #{createUser}, #{updateUser}" +
            ")")
    Integer addEmployee(Employee employee);

    //动态映射 select
    Page<Employee> pageQuery(EmployeePageQueryDTO employeePageQueryDTO);


    @Select("select * from employee where id =#{id}")
    Employee getById(long id);

    //动态映射 update
    @AutoFill(value=OperationType.UPDATE)
    void updateEmployee(Employee employee);
}
