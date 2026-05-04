local voucherId = ARGV[1]
local userId = ARGV[2]
local orderId = ARGV[3]

local stockKey = 'seckill:stock:' .. voucherId
local orderKey = 'seckill:order:' .. voucherId

-- 获取库存值
local stock = redis.call('get', stockKey)

-- 如果库存为空或库存 ≤ 0，则库存不足
if stock == nil or tonumber(stock) <= 0 then
    return 1
end

-- 判断是否重复下单
if redis.call('sismember', orderKey, userId) == 1 then
    return 2
end

-- 扣减库存
redis.call('incrby', stockKey, -1)
-- 记录用户
redis.call('sadd', orderKey, userId)

return 0