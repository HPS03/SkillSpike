import sys, bisect
d = sys.stdin.read().split(); n = int(d[0]); a = list(map(int, d[1:1 + n])); t = int(d[1 + n])
i = bisect.bisect_left(a, t)
print(i if i < n and a[i] == t else -1)
