import sys
d = sys.stdin.read().split(); n = int(d[0]); coins = list(map(int, d[1:1 + n])); amt = int(d[1 + n])
INF = amt + 1; dp = [0] + [INF] * amt
for x in range(1, amt + 1):
    best = INF
    for c in coins:
        if c <= x and dp[x - c] + 1 < best: best = dp[x - c] + 1
    dp[x] = best
print(dp[amt] if dp[amt] < INF else -1)
