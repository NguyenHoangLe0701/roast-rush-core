-- KEYS[1]: flashsale stock key
-- KEYS[2]: per-user quota key
-- ARGV[1]: quantity to restore

local qty = tonumber(ARGV[1])
redis.call('INCRBY', KEYS[1], qty)

local currentQuota = tonumber(redis.call('GET', KEYS[2]) or '0')
if currentQuota >= qty then
    redis.call('DECRBY', KEYS[2], qty)
else
    redis.call('DEL', KEYS[2])
end
return 1

