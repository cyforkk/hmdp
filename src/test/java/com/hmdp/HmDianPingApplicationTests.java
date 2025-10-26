package com.hmdp;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import cn.hutool.core.lang.UUID;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.Shop;
import com.hmdp.entity.User;
import com.hmdp.service.IUserService;
import com.hmdp.service.impl.ShopServiceImpl;
import com.hmdp.utils.CacheClient;
import com.hmdp.utils.RedisIdWorker;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;

import javax.annotation.Resource;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.stream.Collectors;

import static com.hmdp.utils.RedisConstants.*;

@SpringBootTest
class HmDianPingApplicationTests {

    @Autowired
    private IUserService userService;

    @Autowired

    private StringRedisTemplate stringRedisTemplate;


    @Resource
    private ShopServiceImpl shopService;
    @Resource
    private CacheClient cacheClient;
    @Resource
    private RedisIdWorker redisIdWorker;

    private ExecutorService es = Executors.newFixedThreadPool(500);
    @Test
    public void testIdWorker() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(300);
        Runnable task = () -> {
                for (int i = 0; i < 100; i++) {
                    long id = redisIdWorker.nextId("order");
                    System.out.println("id = " + id);
                }
                latch.countDown();
            };
        long begin = System.currentTimeMillis();
        for (int i = 0; i < 300; i++) {
            es.submit(task);
        }
        latch.await();
        long end = System.currentTimeMillis();
        System.out.println("耗时：" + (end - begin));
    }
    @Test
    void testSaveShop() throws InterruptedException {
       // shopService.saveShop2Redis(1L, 10L);
        long id = 2L;
        Shop shop = shopService.getById(id);

        cacheClient.setWithLogicExpire(CACHE_SHOP_KEY + id, shop, 10L, TimeUnit.SECONDS);
    }
    @Test
    void loadShopData() {
        // 1.查询店铺信息
        List<Shop> list = shopService.list();
        // 2.把店铺分组，按照typeId分组，typeId一致的放到一个集合
        Map<Long, List<Shop>> map = list.stream().collect(Collectors.groupingBy(Shop::getTypeId));
        // 3.分批完成写入Redis
        for (Map.Entry<Long, List<Shop>> entry : map.entrySet()) {
            // 3.1.获取类型id
            Long typeId = entry.getKey();
            String key = SHOP_GEO_KEY + typeId;
            // 3.2.获取同类型的店铺的集合
            List<Shop> value = entry.getValue();
            List<RedisGeoCommands.GeoLocation<String>> locations = new ArrayList<>(value.size());
            // 3.3.写入redis GEOADD key 经度 纬度 member
            for (Shop shop : value) {
                // stringRedisTemplate.opsForGeo().add(key, new Point(shop.getX(), shop.getY()), shop.getId().toString());
                locations.add(new RedisGeoCommands.GeoLocation<>(
                        shop.getId().toString(),
                        new Point(shop.getX(), shop.getY())
                ));
            }
            stringRedisTemplate.opsForGeo().add(key, locations);
        }
    }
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
    
    @Test
    public void testHyperLogLog(){
        String[] values = new String[1000];
        int j = 0;
        for (int i = 0; i < 1000000; i++) {
            j = i % 1000;
            values[j] = "user_" + i;
            if(j % 1000 == 999){
                stringRedisTemplate.opsForHyperLogLog().add("hl1", values);
            }
        }
        long count = stringRedisTemplate.opsForHyperLogLog().size("hl1");
        System.out.println("count: " + count);
        }
}
