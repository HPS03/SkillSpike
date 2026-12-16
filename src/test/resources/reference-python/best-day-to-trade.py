import sys
d = sys.stdin.read().split(); lo = 10**9; best = 0
for x in map(int, d[1:1 + int(d[0])]):
    if x < lo: lo = x
    elif x - lo > best: best = x - lo
print(best)
