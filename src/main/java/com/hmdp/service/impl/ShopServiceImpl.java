package com.hmdp.service.impl;

import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.benmanes.caffeine.cache.Cache;
import com.hmdp.config.RabbitConfig;
import com.hmdp.dto.Result;
import com.hmdp.entity.Shop;
import com.hmdp.mapper.ShopMapper;
import com.hmdp.service.IShopService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.CacheClient;
import com.hmdp.utils.RedisData;
import com.hmdp.utils.SystemConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.GeoResult;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.domain.geo.GeoReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.hmdp.utils.RedisConstants.*;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Slf4j
@Service
public class ShopServiceImpl extends ServiceImpl<ShopMapper, Shop> implements IShopService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private CacheClient cacheClient;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private Cache<String, Object> caffeineCache; // 注入一级缓存
    // 缓存 Key 前缀
    private static final String CACHE_SHOP_KEY = "cache:shop:";


    //    private static final ExecutorService CATCH_REBUILD_EXECUTOR = Executors.newFixedThreadPool(10);


    @Override
    public Result queryById(Long id) {
        //  缓存穿透 id2 -> getById(id2)
//        Shop shop = cacheClient.
//                queryWithPassThrough(CACHE_SHOP_KEY, id, Shop.class, this::getById, CACHE_SHOP_TTL, TimeUnit.MINUTES);
        //  互斥锁解决缓存击穿
        // Shop shop = queryWithMutex(id);
        //  逻辑过期解决缓存击穿
        // Shop shop = queryWithLogicalExpire(id);
        String key = CACHE_SHOP_KEY + id;

        // ============================================
        // 1. 查询一级缓存 (Caffeine)
        // ============================================
        Shop shop = (Shop) caffeineCache.getIfPresent(key);
        if (shop != null) {
            log.info("命中一级缓存：{}", shop);
            return Result.ok(shop); // 命中，直接返回 (速度极快，纳秒级)
        }
        // ============================================
        // 2. 查询二级缓存 (Redis)
        // ============================================
        shop = cacheClient.queryWithLogicalExpire(
                CACHE_SHOP_KEY, id, Shop.class, this::getById, 20L, TimeUnit.SECONDS);

        if(shop == null){
            return Result.fail("店铺不存在");
        }
        log.info("命中二级缓存：{}", shop);
        // 写 Caffeine (这里不需要设置时间，配置类里已经统一设置了10秒)
        caffeineCache.put(key, shop);

        return Result.ok(shop);
    }

/*

    public Shop queryWithLogicalExpire(Long id) {
        // 1. 查询redis缓存
        String key = CACHE_SHOP_KEY + id;
        // 2. redis中是否存在
        String json = stringRedisTemplate.opsForValue().get(key);
        // 3. 是否存在,不存在
        if (StrUtil.isBlank(json)) {
            return null;
        }
        // 存在，json反序列化对象
        RedisData redisData = JSONUtil.toBean(json, RedisData.class);
        Shop shop = JSONUtil.toBean((JSONObject) redisData.getData(), Shop.class);
        LocalDateTime expireTime = redisData.getExpireTime();
        // 判断是否过期
        if (expireTime.isAfter(LocalDateTime.now())) {
            // 未过期
            return shop;
        }
        // 已过期，需要缓存重建
        // 缓冲重建
        // 获取互斥锁
        String lockKey = LOCK_SHOP_KEY + id;
        boolean isLock = tryLock(lockKey);
        if(isLock){
            CATCH_REBUILD_EXECUTOR.submit(() -> {
                try {
                    // 重建缓存,测试20秒，实际30分钟
                    this.saveShop2Redis(id, 20L);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                } finally {
                    // 释放锁
                    unLock(lockKey);
                }

            });
        }
                // 8. 返回
        return shop;
    }
*/

    // 缓存击穿
  /*
    public Shop queryWithMutex(Long id) {
        // 1. 查询redis缓存
        String key = CACHE_SHOP_KEY + id;
        // 2. redis中是否存在
        String shopJson = stringRedisTemplate.opsForValue().get(key);
        // 3. 存在且非空，返回
        if (StrUtil.isNotBlank(shopJson)) {
            return JSONUtil.toBean(shopJson, Shop.class);
        }
        // 4. 判断是否为空值（已缓存的空值）
        if (shopJson != null) {
            return null;
        }
        // 实现缓存重构
        // 1. 获取互斥锁
        String lockKey = LOCK_SHOP_KEY + id;
        Shop shop = null;
        try{
            // 获取锁，如果获取失败则循环等待
            while (!tryLock(lockKey)) {
                Thread.sleep(50);
            }
            // 双重检查：获取锁后再次检查缓存是否存在
            shopJson = stringRedisTemplate.opsForValue().get(key);
            if (StrUtil.isNotBlank(shopJson)) {
                return JSONUtil.toBean(shopJson, Shop.class);
            }
            // 检查""
            if (shopJson != null) {
                return null;
            }
            // 查询数据库
            shop = getById(id);
            // 模拟延时
            Thread.sleep(200);
                // 查询数据库为空
                if (shop == null) {    // 不存在，写入redis缓存空值
                    stringRedisTemplate.opsForValue().set(key, "", CACHE_NULL_TTL, TimeUnit.MINUTES);
                    return null;
                }
                // 存在，写入redis缓存
                stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(shop), CACHE_SHOP_TTL, TimeUnit.MINUTES);
        }catch (Exception e ){
            throw new RuntimeException(e);
        }finally{
            // 释放锁
            unLock(lockKey);
        }

        return shop;
    }
*/
    public void saveShop2Redis(Long id, Long expireSeconds) throws InterruptedException {
        // 1. 查询店铺数据
        Shop shop = getById(id);
        // 测试，睡眠越长，越容易出现线程安全问题
//        Thread.sleep(200);
        // 2. 封装过期时间
        RedisData redisData = new RedisData();
        redisData.setData(shop);
        redisData.setExpireTime(LocalDateTime.now().plusSeconds(expireSeconds));
        // 3. 写入redis缓存
        stringRedisTemplate.opsForValue().set(CACHE_SHOP_KEY + id, JSONUtil.toJsonStr(redisData));
    }

    //缓存穿透
/*
    public Shop queryWithPassThrough(Long id) {
        // 1. 查询redis缓存
        String key = CACHE_SHOP_KEY + id;
        // 2. redis中是否存在
        String shopJson = stringRedisTemplate.opsForValue().get(key);
        // 3. 存在且非空，返回
        if (StrUtil.isNotBlank(shopJson)) {
             return JSONUtil.toBean(shopJson, Shop.class);
        }
        // 4. 判断是否为空值（已缓存的空值）
        if (shopJson != null) {
            return null;
        }
        // 5. 不存在，根据id查询数据库
        Shop shop = getById(id);
        // 6. 数据库不存在，保存空值到缓存
        if (shop == null) {
            stringRedisTemplate.opsForValue().set(key, "", CACHE_NULL_TTL, TimeUnit.MINUTES);
            return null;

        }
        // 7. 存在，写入redis缓存
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(shop), CACHE_SHOP_TTL, TimeUnit.MINUTES);
        // 8. 返回
        return shop;
    }
*/

    @Override
    @Transactional
    public Result update(Shop shop) {
        Long id = shop.getId();
        if (id == null) {
            return Result.fail("店铺id不能为空");
        }
        // 1. 更新数据库
        updateById(shop);
        // 2. 删除redis缓存
        stringRedisTemplate.delete(CACHE_SHOP_KEY + id);
        // 3. 发送广播消息 (通知所有节点删除一级缓存)
        // 参数：交换机名称, RoutingKey(广播模式忽略), 消息内容(店铺ID)
        rabbitTemplate.convertAndSend(RabbitConfig.SHOP_UPDATE_EXCHANGE, "", shop.getId().toString());
        return Result.ok();
    }

    @Override
    public Result queryShopByType(Integer typeId, Integer current, Double x, Double y) {
        // 1.判断是否需要根据坐标查询
        if (x == null || y == null) {
            // 不需要坐标查询，按数据库查询
            Page<Shop> page = query()
                    .eq("type_id", typeId)
                    .page(new Page<>(current, SystemConstants.DEFAULT_PAGE_SIZE));
            // 返回数据
            return Result.ok(page.getRecords());
        }
        // 2.计算分页参数
        int from = (current - 1) * SystemConstants.DEFAULT_PAGE_SIZE;
        int end = current * SystemConstants.DEFAULT_PAGE_SIZE;
        // 3.查询redis、按照距离排序、分页。结果：shopId、distance
        String key = SHOP_GEO_KEY + typeId;
        GeoResults<RedisGeoCommands.GeoLocation<String>> results = stringRedisTemplate.opsForGeo() // GEOSEARCH key BYLONLAT x y BYRADIUS 10 WITHDISTANCE
                .search(
                        key,
                        GeoReference.fromCoordinate(x, y),
                        new Distance(5000),
                        RedisGeoCommands.GeoSearchCommandArgs.newGeoSearchArgs().includeDistance().limit(end)
                );
        // 4.解析出id
        if (results == null) {
            return Result.ok(Collections.emptyList());
        }
        List<GeoResult<RedisGeoCommands.GeoLocation<String>>> list = results.getContent();
        if (list.size() <= from) {
            // 没有下一页了，结束
            return Result.ok(Collections.emptyList());
        }
        // 4.1.截取 from ~ end的部分
        List<Long> ids = new ArrayList<>(list.size());
        Map<String, Distance> distanceMap = new HashMap<>(list.size());
        list.stream().skip(from).forEach(result -> {
            // 4.2.获取店铺id
            String shopIdStr = result.getContent().getName();
            ids.add(Long.valueOf(shopIdStr));
            // 4.3.获取距离
            Distance distance = result.getDistance();
            distanceMap.put(shopIdStr, distance);
        });
        // 5.根据id查询Shop
        String idStr = StrUtil.join(",", ids);
        List<Shop> shops = query().in("id", ids).last("ORDER BY FIELD(id," + idStr + ")").list();
        for (Shop shop : shops) {
            shop.setDistance(distanceMap.get(shop.getId().toString()).getValue());
        }
        // 6.返回
        return Result.ok(shops);
    }

/*    private boolean tryLock(String key) {
        Boolean flag = stringRedisTemplate.opsForValue().setIfAbsent(key, "1", 10, TimeUnit.SECONDS);
        // 不能直接返回，拆箱有可能出现空指针异常
        return BooleanUtil.isTrue(flag);

    }

    private void unLock(String key) {
        stringRedisTemplate.delete(key);
    }*/
}
