package com.hmdp;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import cn.hutool.core.lang.UUID;
import com.hmdp.dto.UserDTO;
import com.hmdp.service.IUserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import com.hmdp.entity.User;
import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.hmdp.utils.RedisConstants.LOGIN_USER_KEY;

/**
 * ClassName: CreateToken
 * Package: com.hmdp.utils
 * Description:
 *
 * @Author Cyforkk
 * @Create 2025/10/23 下午8:23
 * @Version 1.0
 */
@SpringBootTest
class CreateToken {
    @Autowired
    private IUserService userService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Test
    public void tokenWriter() throws IOException {

        long start = System.currentTimeMillis();

        BufferedWriter writer = new BufferedWriter(new FileWriter("tokens.txt"));

        List<User> list = userService.list();

        for (User user : list) {

            //6.随机生成token，作为登陆令牌

            String token = UUID.randomUUID().toString(true);

            //7.将user转为Hash存储。调用工具类

            UserDTO userDTO = BeanUtil.copyProperties(user, UserDTO.class);

            Map<String, Object> usermap = BeanUtil.beanToMap(userDTO, new HashMap<>(),

                    CopyOptions.create()

                            .setIgnoreNullValue(true)

                            .setFieldValueEditor((Name, Value) -> Value.toString())

            );

            //8.存储到Redis中，并且设置token有效期

            String tokenKey = LOGIN_USER_KEY + token;

            stringRedisTemplate.opsForHash().putAll(tokenKey, usermap);

            //stringRedisTemplate.expire(tokenKey, LOGIN_USER_TTL, TimeUnit.MINUTES);



            writer.write(token);

            writer.newLine();

        }

        long end = System.currentTimeMillis();

        System.out.println("测试方法用时" + (end-start) + "ms");

    }
}
