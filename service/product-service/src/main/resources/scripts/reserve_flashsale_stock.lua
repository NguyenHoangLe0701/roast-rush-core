-- KEYS[1]: flashsale stock key (e.g., flashsale:stock:fs-item-01)
-- KEYS[2]: per-user quota key (e.g., flashsale:quota:fs-item-01:usr-01)
-- ARGV[1]: requested quantity
-- ARGV[2]: maxPerCustomer limit
-- Returns: 1 = reserved, -1 = sold out / insufficient stock, -2 = per-customer quota exceeded

local stock = tonumber(redis.call('GET', KEYS[1]) or '0')
local qty = tonumber(ARGV[1])
local maxQuota = tonumber(ARGV[2])
local currentUserQty = tonumber(redis.call('GET', KEYS[2]) or '0')

if stock < qty then
    return -1
end

if (currentUserQty + qty) > maxQuota then
    return -2
end

redis.call('DECRBY', KEYS[1], qty)
redis.call('INCRBY', KEYS[2], qty)
return 1

