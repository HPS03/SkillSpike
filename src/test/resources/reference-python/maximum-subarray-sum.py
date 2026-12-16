import sys
d = sys.stdin.read().split(); a = list(map(int, d[1:1 + int(d[0])]))
best = cur = a[0]
for x in a[1:]:
    cur = x if cur < 0 else cur + x
    if cur > best: best = cur
print(best)
