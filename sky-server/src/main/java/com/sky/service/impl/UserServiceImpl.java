package com.sky.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.sky.constant.MessageConstant;
import com.sky.dto.UserLoginDTO;
import com.sky.entity.User;
import com.sky.exception.LoginFailedException;
import com.sky.mapper.UserMapper;
import com.sky.properties.WeChatProperties;
import com.sky.service.UserService;
import com.sky.utils.HttpClientUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class UserServiceImpl implements UserService {

    public static final String WX_LOGIN = "https://api.weixin.qq.com/sns/jscode2session";
    @Autowired
    private WeChatProperties weChatProperties;
    @Autowired
    private UserMapper userMapper;


    /*
    * 微信登录
    * */
    @Override
    public User wxLogin(UserLoginDTO userLoginDTO) {
        //调用微信接口服务，获得当前用户openid
        String openid = getOpenid(userLoginDTO.getCode());
            //是否为空
            if(openid==null){
                throw new LoginFailedException(MessageConstant.LOGIN_FAILED);
            }

            //是否新用户
            User user =  userMapper.getUserByOpenId(openid);
            if(user==null){
                //注册
                user=User.builder()
                        .openid(openid)
                        .createTime(LocalDateTime.now())
                        .build();

                userMapper.insertUser(user);
            }



        return user;
    }

    private String getOpenid(String code) {

        //首先封装请求body
        Map<String, String> map = new HashMap<>();
        map.put("appid", weChatProperties.getAppid());
        map.put("secret", weChatProperties.getSecret());
        map.put("js_code",code);
        map.put("grant_type","authorization_code");
        //发请求
        String json=HttpClientUtil.doGet(WX_LOGIN,map);

        //接受
        JSONObject jsonObject = JSONObject.parseObject(json);
        String openid = jsonObject.getString("openid");
        return openid;

    }
}
