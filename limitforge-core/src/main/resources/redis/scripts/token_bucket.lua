local key = KEYS[1]

local capacity = tonumber(ARGV[1])
local refill_rate = tonumber(ARGV[2])
local requested = tonumber(ARGV[3])
local window_millis = tonumber(ARGV[4])
local ttl_millis = tonumber(ARGV[5])

-- Obtain time from Redis to avoid application clock skew.
local redis_time = redis.call('TIME')
local now_ms = tonumber(redis_time[1]) * 1000
+ math.floor(tonumber(redis_time[2]) / 1000)

local bucket = redis.call('HMGET', key, 'tokens', 'last_refilled')

local tokens = tonumber(bucket[1])
local last_refilled = tonumber(bucket[2])

if not tokens then
	tokens = capacity
	last_refilled = now_ms
else
	local elapsed = math.max(0, now_ms - last_refilled)

	local max_elapsed = math.ceil(
		(capacity * window_millis) / refill_rate
	)

	elapsed = math.min(elapsed, max_elapsed)

	local tokens_to_add =
		(elapsed * refill_rate) / window_millis

	tokens = math.min(capacity, tokens + tokens_to_add)

	last_refilled = now_ms
end

local allowed = 0
local retry_after_ms = 0

if tokens >= requested then
	tokens = tokens - requested
	allowed = 1
else
	local deficit = requested - tokens

	retry_after_ms = math.ceil(
		(deficit * window_millis) / refill_rate
	)
end

-- Persist state for both accepted and rejected requests.
redis.call(
	'HSET',
	key,
	'tokens', tostring(tokens),
	'last_refilled', tostring(last_refilled)
)

-- Keep the bucket until it would naturally be full.
redis.call('PEXPIRE', key, ttl_millis)

return {
	allowed,
	math.floor(tokens),
	retry_after_ms
}