package com.hmdp.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.hmdp.dto.Result;
import com.hmdp.entity.ShopType;
import com.hmdp.mapper.ShopTypeMapper;
import com.hmdp.service.IShopTypeService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.RedisConstants;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.List;

import static com.hmdp.utils.RedisConstants.CACHE_SHOP_TYPE_LIST_KEY;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class ShopTypeServiceImpl extends ServiceImpl<ShopTypeMapper, ShopType> implements IShopTypeService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Override
    public List<ShopType> queryList() {
        // 1. 查询缓存
        String shopListJson = stringRedisTemplate.opsForValue().get(CACHE_SHOP_TYPE_LIST_KEY);
        // 2. 判断是否存在缓存
        if (StrUtil.isNotBlank(shopListJson)) {
            // 3. 存在，返回
            List<ShopType> typeList = JSONUtil.toList(shopListJson, ShopType.class);
            log.warn("list查询缓存成功");
            return typeList;

        }
        // 4. 不存在，查询数据库
                List<ShopType> typeList = query().orderByAsc("sort").list();

        // 5.不存在，返回错误信息
            if(typeList == null)
            {
                return Collections.emptyList();
            }
        // 6. 存在，写入缓存
        stringRedisTemplate.opsForValue().set(CACHE_SHOP_TYPE_LIST_KEY, JSONUtil.toJsonStr(typeList));
        // 7.返回
        return typeList;
    }


}
