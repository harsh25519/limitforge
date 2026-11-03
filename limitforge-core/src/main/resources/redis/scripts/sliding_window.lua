local key = KEYS[1]

local limit = tonumber(ARGV[1])
local window_ms = tonumber(ARGV[2])
local requested = tonumber(ARGV[3])
local request_id = ARGV[4]

-- Obtain Redis server time.
local redis_time = redis.call('TIME')
local now_ms = tonumber(redis_time[1]) * 1000
+ math.floor(tonumber(redis_time[2]) / 1000)

local cutoff = now_ms - window_ms

-- Remove expired requests.
redis.call(
	'ZREMRANGEBYSCORE',
	key,
	'-inf',
	cutoff
)

-- Retrieve active events and their timestamps.
local events = redis.call(
	'ZRANGE',
	key,
	0,
	-1,
	'WITHSCORES'
)

local used = 0

-- Calculate total token consumption.
for i = 1, #events, 2 do
	local cost = tonumber(
		string.match(events[i], '^(%d+):')
	)

	used = used + cost
end

local remaining = limit - used

if requested <= remaining then

-- Every request gets a unique member.
	local member = tostring(requested) .. ':' .. request_id

	redis.call(
		'ZADD',
		key,
		now_ms,
		member
	)

	remaining = remaining - requested

	redis.call('PEXPIRE', key, window_ms * 2)

	return {
		1,
		remaining,
		0
	}

else

	local required = requested - remaining
	local freed = 0
	local retry_after_ms = 0

	-- Find when enough capacity will become available.
	for i = 1, #events, 2 do

		local cost = tonumber(
			string.match(events[i], '^(%d+):')
		)

		local timestamp = tonumber(events[i + 1])

		freed = freed + cost

		if freed >= required then

			retry_after_ms = math.max(
				0,
				timestamp + window_ms - now_ms
			)

			break
		end
	end

	-- Do not extend TTL on rejected requests.
	return {
		0,
		math.max(0, remaining),
		retry_after_ms
	}
end